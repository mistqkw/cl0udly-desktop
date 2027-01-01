package app.cl0udly.data

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import app.cl0udly.api.EventHub
import app.cl0udly.api.ModelInfo
import app.cl0udly.api.OcJson
import app.cl0udly.api.OpenCodeApi
import app.cl0udly.api.PermissionReq
import app.cl0udly.api.ProviderInfo
import app.cl0udly.api.QuestionReq
import app.cl0udly.api.Session
import app.cl0udly.api.obj
import app.cl0udly.api.parsePermission
import app.cl0udly.api.parseQuestion
import app.cl0udly.api.str
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.launch
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.JsonObject

/** A model the user can pick: provider, model and its name for the picker. */
data class Pick(val provider: ProviderInfo, val model: ModelInfo) {
    val key get() = "${provider.id}/${model.id}"
    val label get() = model.name.ifBlank { model.id }
}

/** How long a free model may stay silent before the next one is asked. */
private val SILENCE = System.getProperty("cl0udly.silence")?.toLongOrNull() ?: 45_000L

/**
 * Everything the screens read: sessions, what each one is doing, open chats, requests from the agent
 * and models. All of it is Compose state changed on the UI thread (events are collected there).
 */
class Hub(private val api: OpenCodeApi, private val events: EventHub, private val prefs: Prefs, private val scope: CoroutineScope) {
    private val all = mutableStateMapOf<String, Session>()
    /** busy | retry per session; absent means idle. */
    val statuses = mutableStateMapOf<String, String>()
    val retryNote = mutableStateMapOf<String, String>()

    /** A sent message the agent never started on: no work, no reply. What was typed comes back for "Send again". */
    class Stall(val text: String, val files: List<String>, val error: String?, val keep: List<JsonObject> = emptyList())
    val stalled = mutableStateMapOf<String, Stall>()
    private val lastError = HashMap<String, String>()
    private val cutForSend = java.util.concurrent.ConcurrentHashMap<String, Long>()

    /** OpenCode's word for a turn that was cut off, not failed. */
    /** Replies sent on again after the provider cut them off, per chat, since the user's last message. */
    private val continued = java.util.concurrent.ConcurrentHashMap<String, Int>()

    /** The provider dropped the reply midway (a reseller's "stream interrupted"), not a failure of the request. */
    fun isCutOff(msg: String) = msg.lowercase().let { it.contains("stream_interrupted") || it.contains("stream interrupted") || it.contains("поток прерван") || it.contains("ending with a model turn") } // i18n-ignore

    /**
     * Picks the task up where the cut-off reply stopped, by sending "continue" the way a person would: the steps
     * already done stay (sending the message again would undo them). Three times at most per message, so a
     * provider that keeps cutting off doesn't burn the balance in a loop. Off in Settings.
     */
    private fun autoContinue(id: String): Boolean {
        val n = continued[id] ?: 0
        if (!prefs.autoContinue || n >= 3) return false
        continued[id] = n + 1
        val stop = stoppedAt[id]
        scope.launch {
            for (i in 0 until 60) { if (statuses[id] == null) break; kotlinx.coroutines.delay(250) }
            kotlinx.coroutines.delay(2000)
            if (stoppedAt[id] != stop) return@launch // Stop pressed meanwhile: it means the whole task
            runCatching { send(id, I18n.t("Continue from where you stopped."), internal = true) }
                .onFailure { toasts.tryEmit(it.message ?: "Couldn't send again") }
        }
        return true
    }

    /**
     * The provider refused the request itself: too big, or cut on the way so its JSON no longer parses (a task that
     * looks at many pictures ends like that). OpenCode compacts by itself only when it knows the provider's words.
     */
    fun isTooBig(msg: String): Boolean {
        val m = msg.lowercase()
        if (m.contains("tool") || m.contains("function")) return false // i18n-ignore
        return m.contains("некорректный json") || m.contains("invalid json") || m.contains("json parse") || m.contains("unexpected end of json") || // i18n-ignore
            m.contains("too large") || m.contains("слишком больш") || m.contains("слишком длин") || m.contains("prompt is too long") || // i18n-ignore
            (m.contains("context") || m.contains("контекст")) && (m.contains("length") || m.contains("too long") || m.contains("maximum") || m.contains("window") || m.contains("exceed") || m.contains("превыш")) // i18n-ignore
    }

    /** Chats the app is compacting right now: the errors of that step are handled here, not shown one by one. */
    private val compacting = java.util.Collections.synchronizedSet(HashSet<String>())
    private val shrunk = java.util.concurrent.ConcurrentHashMap<String, Int>()

    /** The request got too big: compact the chat and go on, twice at most per message of yours. */
    private fun shrinkAndGoOn(id: String): Boolean {
        val n = shrunk[id] ?: 0
        if (!prefs.autoContinue || n >= 2 || id in compacting) return false
        shrunk[id] = n + 1
        scope.launch {
            for (i in 0 until 60) { if (statuses[id] == null) break; kotlinx.coroutines.delay(250) }
            kotlinx.coroutines.delay(500)
            compactNow(id, goOn = true)
        }
        return true
    }

    /**
     * Compacts a chat and says honestly whether it worked. A summary of a chat that no longer fits fails the same way
     * the chat did, so it is tried again (the server's plugin makes each next request smaller), and what a failed try
     * left behind is removed: OpenCode took it for an unfinished job and answered the next message with a summary.
     * [goOn]: then the task continues.
     */
    private suspend fun compactNow(id: String, goOn: Boolean = false) {
        if (!compacting.add(id)) return
        var done = false
        try {
            val dir = all[id]?.directory
            var why: String? = null
            for (attempt in 1..3) {
                val r = runCatching { api.summarize(id, dir, prefs.providerId, prefs.modelId) }
                if (r.isFailure) kotlinx.coroutines.withTimeoutOrNull(600_000) { do kotlinx.coroutines.delay(1500) while (statuses[id] != null) }
                if (stoppedByHand(id)) { dropFailedSummary(id); return }
                val last = runCatching { api.messages(id, dir, 4) }.getOrNull()?.lastOrNull { !it.info.isUser }?.info
                if (last?.isSummary == true && last.error == null) { done = true; break }
                why = last?.errorMessage ?: r.exceptionOrNull()?.message
                dropFailedSummary(id)
                if (why == null || !isTooBig(why)) break
            }
            runCatching { chat(id).load() }
            if (!done) toasts.tryEmit(why?.let(::readable) ?: "Couldn't compact the chat")
        } finally { compacting.remove(id) }
        if (done && goOn) runCatching { send(id, I18n.t("Continue from where you stopped."), internal = true) }
            .onFailure { toasts.tryEmit(it.message ?: "Couldn't send again") }
    }

    /** Removes a compaction that failed or was stopped (the request for it and its empty answer). */
    private suspend fun dropFailedSummary(id: String) {
        val dir = all[id]?.directory
        val l = runCatching { api.messages(id, dir, 6) }.getOrNull() ?: return
        val i = l.indexOfLast { !it.info.isUser }
        if (i < 0 || !l[i].info.isSummary || l[i].info.error == null) return
        runCatching { api.deleteMessage(id, dir, l[i].info.id) }
        l.getOrNull(i - 1)?.takeIf { m -> m.info.isUser && m.parts.any { it.type == "compaction" } }?.let { runCatching { api.deleteMessage(id, dir, it.info.id) } }
        runCatching { chat(id).load() }
    }

    private fun isInterrupt(msg: String) = msg.contains("interrupted", ignoreCase = true) || msg.contains("aborted", ignoreCase = true)

    /** A server error as one line a person can read: no stack trace, and the cut-off case in plain words. */
    private fun readable(msg: String): String =
        if (msg.contains("All fibers interrupted")) "The server cut the reply off. Send the message again." // i18n-ignore
        else msg.removePrefix("Error: ").lineSequence().first().trim().take(240) // i18n-ignore
    val permissions = mutableStateListOf<PermissionReq>()
    val questions = mutableStateListOf<QuestionReq>()
    private val chats = HashMap<String, Chat>()
    val toasts = MutableSharedFlow<String>(extraBufferCapacity = 8)
    /** A reply finished while the window was not focused or another chat was open: the mascot cheers. */
    val finished = MutableSharedFlow<String>(extraBufferCapacity = 8)
    /** Chats whose task finished while you weren't looking at them: a bright blue dot until you open them. */
    val doneUnseen = androidx.compose.runtime.mutableStateListOf<String>()

    var picks by mutableStateOf<List<Pick>>(emptyList())
        private set
    var agents by mutableStateOf<List<String>>(listOf("build", "plan"))
        private set
    var loaded by mutableStateOf(false)
        private set
    var commands by mutableStateOf<List<app.cl0udly.api.NamedItem>>(emptyList())
        private set
    var skills by mutableStateOf<List<app.cl0udly.api.NamedItem>>(emptyList())
        private set

    val sessions: List<Session>
        get() = all.values.filter { it.parentID == null && it.time.archived == null && !HiddenSessions.has(it.id) }.sortedByDescending { it.time.updated }

    val archived: List<Session>
        get() = all.values.filter { it.parentID == null && it.time.archived != null && !HiddenSessions.has(it.id) }.sortedByDescending { it.time.updated }

    fun session(id: String) = all[id]

    /** Helper sessions the agent started from [id] (OpenCode's task tool), oldest first. */
    fun children(id: String): List<Session> = all.values.filter { it.parentID == id }.sortedBy { it.time.created }

    /** The top session a helper belongs to (itself when it is one). */
    fun rootOf(id: String): String { var cur = id; repeat(8) { cur = all[cur]?.parentID ?: return cur }; return cur }
    fun isChat(s: Session) = s.directory == CHAT_DIR

    fun start() {
        scope.launch { events.events.collect(::handle) }
        scope.launch { runQueue() }
        // a reply finished while you were elsewhere: a desktop notification
        scope.launch {
            finished.collect { id ->
                val open = (app.cl0udly.ui.Nav.screen as? app.cl0udly.ui.Screen.Chat)?.id == id
                if (!(open && Desktop.focused) && id !in doneUnseen) doneUnseen.add(id)
                // a Mega search pauses between steps (a hint, the report): only its end is worth a notification
                val megaQuiet = MegaSearch.isMega(id) && (MegaSearch.quiet(id) || !prefs.megaNotify)
                if (prefs.notifyDone && !Desktop.focused && !megaQuiet) Desktop.notify(all[id]?.displayTitle ?: "cl0udly", app.cl0udly.data.I18n.t(if (MegaSearch.isMega(id)) "Mega search is done" else "The reply is ready"))
            }
        }
        // keep the computer awake while the agent works
        scope.launch {
            androidx.compose.runtime.snapshotFlow { statuses.isNotEmpty() && prefs.keepAwake }.collect { Desktop.inhibit(it) }
        }
        scope.launch { events.generation.collect { if (it > 0) reload() } }
    }

    private var routed = false

    /** The server the lists came from: "" for this computer's own, null before the first load. */
    private var loadedFrom: String? = null

    private var thinkingMarked = false
    private var toolsGiven = false

    suspend fun reload() {
        runCatching {
            // OpenCode answers per project: without a folder it only knows the plain chats (and folders
            // that aren't git repos). A git repo is a project of its own, so each one is asked by its folder.
            val dirs = listOf<String?>(null) + (prefs.projectList + runCatching { api.projects() }.getOrNull().orEmpty()
                .mapNotNull { (it as? JsonObject)?.str("worktree") }.filter { it != "/" }).distinct()
            // the chats by themselves: asked together with the helpers, a busy agent's helpers filled the 500 and
            // older chats dropped off the list as if deleted. The recent ones with helpers are for showing those.
            // A folder that didn't answer keeps what was known about it: one slow answer emptied the list of chats
            val server = prefs.remoteUrl
            // another computer's chats are no fallback for this one's
            if (loadedFrom != server) { all.clear(); statuses.clear(); permissions.clear(); questions.clear(); loadedFrom = server }
            val asked = System.currentTimeMillis()
            fun mine(sid: String, d: String?) = all[sid]?.directory.let { if (d == null) it !in dirs else it == d }
            val list = dirs.flatMap { d ->
                runCatching { api.listSessions(directory = d, limit = 500, roots = true) + api.listSessions(directory = d, limit = 200) }
                    .getOrElse { e -> if (d == null && all.isEmpty()) throw e; all.values.filter { s -> mine(s.id, d) } }
            }.distinctBy { it.id }
            if (prefs.remoteUrl != server) return@runCatching // switched to another computer meanwhile
            val ids = list.mapTo(HashSet()) { it.id }
            all.values.filter { it.id !in ids && it.time.created < asked }.map { it.id }.forEach(all::remove)
            list.forEach { all[it.id] = it }
            val stBefore = statuses.toMap(); val permsBefore = permissions.associateBy { it.id }; val qsBefore = questions.associateBy { it.id }
            val st = HashMap<String, String>(); val perms = ArrayList<PermissionReq>(); val qs = ArrayList<QuestionReq>()
            dirs.forEach { d ->
                runCatching { api.statuses(d) }.onSuccess { r -> r.forEach { (id, o) -> o.str("type")?.takeIf { it != "idle" }?.let { st[id] = it } } }.onFailure { st += stBefore.filterKeys { mine(it, d) } }
                runCatching { api.permissions(d) }.onSuccess { perms += it }.onFailure { perms += permsBefore.values.filter { p -> mine(p.sessionID, d) } }
                runCatching { api.questions(d) }.onSuccess { qs += it }.onFailure { qs += qsBefore.values.filter { q -> mine(q.sessionID, d) } }
            }
            if (prefs.remoteUrl != server) return@runCatching
            val stNow = settled(stBefore, statuses.toMap(), st)
            statuses.keys.filter { it !in stNow }.forEach(statuses::remove); statuses.putAll(stNow)
            val permsNow = settled(permsBefore, permissions.associateBy { it.id }, perms.associateBy { it.id }).values.toList()
            permissions.clear(); permissions.addAll(permsNow)
            val qsNow = settled(qsBefore, questions.associateBy { it.id }, qs.associateBy { it.id }).values.toList()
            questions.clear(); questions.addAll(qsNow)
            chats.values.forEach { it.load() }
        }.onFailure { toasts.tryEmit(it.message ?: "Could not load sessions") }
        if (!routed) routed = runCatching { FreeModels.routeThroughFix(); FreeModels.retire() }.isSuccess
        if (!toolsGiven) toolsGiven = kotlinx.coroutines.withTimeoutOrNull(10_000) { runCatching { AppBridge.register(); AppBridge.on() }.getOrDefault(false) } == true
        if (!thinkingMarked) thinkingMarked = runCatching { CustomProviders.markThinking() }.isSuccess
        // the agent learns the integration format before anyone asks it for a bot
        Integrations.installSkill()
        scope.launch(kotlinx.coroutines.Dispatchers.IO) { Integrations.watch() }
        loadModels()
        // a fresh server may not have its model list yet (the first start downloads it): ask again for a minute
        // instead of leaving the picker empty until a restart
        if (picks.isEmpty()) scope.launch { repeat(12) { if (picks.isNotEmpty()) return@launch; kotlinx.coroutines.delay(5000); loadModels() } }
        loaded = true
    }

    suspend fun loadModels() {
        runCatching {
            val r = api.connectedProviders()
            // only what can really answer: providers you gave a key (or whose key is in the environment),
            // and free models; not the whole catalog of every provider OpenCode knows
            val keyed = runCatching {
                (kotlinx.serialization.json.Json.parseToJsonElement(java.io.File(Paths.data, "opencode/data/opencode/auth.json").readText()) as kotlinx.serialization.json.JsonObject).keys
            }.getOrDefault(emptySet())
            ZenLive.refresh { loadModels() }
            picks = ZenLive.prune(r.providers).flatMap { p -> p.models.values.filter { it.status != "deprecated" }.map { Pick(p, it) } }
                .filter { it.provider.id in keyed || it.provider.env.any { e -> !System.getenv(e).isNullOrBlank() } || Helpers.cost(it) == "free" }
                .sortedWith(compareBy({ it.provider.name }, { it.label }))
            if (picks.none { it.provider.id == prefs.providerId && it.model.id == prefs.modelId }) {
                val def = r.default.entries.firstOrNull()
                val fallback = picks.firstOrNull { it.provider.id == def?.key && it.model.id == def.value }
                    ?: picks.firstOrNull { it.model.id.endsWith("-free") } ?: picks.firstOrNull()
                fallback?.let { prefs.providerId = it.provider.id; prefs.modelId = it.model.id }
            }
        }
        runCatching { agents = api.agents().filter { it.mode != "subagent" && !it.hidden }.map { it.name } }
        runCatching { commands = api.commands() }
        runCatching { skills = api.skills() }
        if (picks.isNotEmpty()) scope.launch { Helpers.sync() }
    }

    val pick: Pick? get() = picks.firstOrNull { it.provider.id == prefs.providerId && it.model.id == prefs.modelId }

    fun chat(id: String): Chat = chats.getOrPut(id) {
        Chat(id, api).also { c ->
            c.directory = all[id]?.directory
            scope.launch { c.load() }
        }
    }

    private fun handle(e: EventHub.Event) {
        val p = e.props
        // the app's own sessions (a chess move, a level test) stay out of the chats and the notification
        if ((e.type == "session.created" || e.type == "session.updated") && HiddenSessions.claim(p.obj("info"), System.getProperty("java.io.tmpdir"))) return
        if (HiddenSessions.has(p.str("sessionID") ?: p.obj("info")?.str("sessionID") ?: p.obj("part")?.str("sessionID") ?: p.obj("info")?.str("id"))) return
        when (e.type) {
            "session.created", "session.updated" -> p.obj("info")?.let {
                runCatching { OcJson.decodeFromJsonElement(Session.serializer(), it) }.getOrNull()?.let { s ->
                    all[s.id] = s; chats[s.id]?.directory = s.directory
                }
            }
            "session.deleted" -> p.obj("info")?.str("id")?.let { id -> all.remove(id); changeQueue { it.drop(id) } }
            "session.status" -> {
                val id = p.str("sessionID") ?: return
                val st = p.obj("status") ?: return
                val t = st.str("type") ?: return
                val was = statuses[id]
                if (t == "idle") statuses.remove(id) else statuses[id] = t
                if (t == "retry") retryNote[id] = st.str("message") ?: "Retrying…" else retryNote.remove(id)
                if (t == "retry" && Limits.leave(st.str("message").orEmpty(), st.str("attempt")?.toIntOrNull() ?: 1)) { if (Limits.final(st.str("message").orEmpty())) Limits.refused += prefs.providerId + "/" + prefs.modelId; hop(id, st.str("message").orEmpty()) }
                if (t == "idle" && was != null && !stoppedByHand(id)) { reacted(id); finished.tryEmit(id) }
            }
            "session.idle" -> p.str("sessionID")?.let { id -> if (statuses.remove(id) != null && !stoppedByHand(id)) { reacted(id); finished.tryEmit(id); Sounds.play(Sounds.S.Done); Limits.checkSpending() } }
            "permission.asked" -> parsePermission(p).let { r ->
                // Auto mode: the agent goes on by itself, like Claude's Auto
                // a helper model is the user's call even in Auto (always-allowed ones never ask)
                // the plan (the Progress card) changes nothing on the computer: never worth a question; the app's own
                // settings ask by themselves where it matters (AppControl.careful)
                if ((prefs.permMode == "auto" && r.permission != "task") || r.permission == "todowrite" || r.permission == "todoread" || r.permission == "question" || r.permission in AppBridge.TOOLS) { scope.launch { runCatching { api.replyPermission(r.id, e.directory ?: all[r.sessionID]?.directory, "once") }.onFailure { permissions.add(r) } }; return }
                permissions.removeAll { it.id == r.id }; permissions.add(r)
                if (prefs.notifyPermission) Desktop.notify(app.cl0udly.data.I18n.t("cl0udly needs your OK"), "${all[rootOf(r.sessionID)]?.displayTitle ?: app.cl0udly.data.I18n.t("A session")} " +
                    app.cl0udly.data.I18n.t(if (r.permission == "task") "wants help from ${Helpers.label(r.patterns.firstOrNull())}" else "wants to use ${r.permission}"))
            }
            "permission.replied" -> p.str("requestID")?.let { rid -> permissions.removeAll { it.id == rid } }
            "question.asked" -> parseQuestion(p).let { q ->
                questions.removeAll { it.id == q.id }; questions.add(q)
                if (prefs.notifyPermission) Desktop.notify(app.cl0udly.data.I18n.t("cl0udly has a question"), all[rootOf(q.sessionID)]?.displayTitle ?: app.cl0udly.data.I18n.t("A session"))
                autoAnswer(q, e.directory)
            }
            "question.replied", "question.rejected" -> p.str("requestID")?.let { rid -> questions.removeAll { it.id == rid } }
            "session.error" -> {
                val msg = p.obj("error")?.obj("data")?.str("message") ?: p.obj("error")?.str("name")
                // the app itself cut the old turn to send a new message: the interruption is ours, not a failure
                val ours = p.str("sessionID")?.let { cutForSend[it]?.let { t -> System.currentTimeMillis() - t < 10_000 } } == true && msg?.let(::isInterrupt) != false
                val aborted = p.obj("error")?.str("name") == "MessageAbortedError" || p.str("sessionID")?.let(::stoppedByHand) == true || ours
                if (msg != null && !aborted) p.str("sessionID")?.let { lastError[it] = msg; errorAt[it] = System.currentTimeMillis() }
                val sid = p.str("sessionID")
                if (sid != null && sid in compacting) return
                if (msg != null && !aborted && sid != null && all[sid]?.parentID.isNullOrBlank() && isTooBig(msg) && shrinkAndGoOn(sid)) { toasts.tryEmit(I18n.t("The request got too big. Shortening the chat and going on")); return }
                if (msg != null && !aborted && sid != null && isCutOff(msg) && autoContinue(sid)) { toasts.tryEmit(I18n.t("The provider cut the reply off, continuing")); return }
                if (msg != null && !aborted && sid != null && moveOn(sid, msg)) return
                if (msg != null && msg != "MessageAbortedError" && !aborted) {
                    toasts.tryEmit(readable(msg))
                    Sounds.play(Sounds.S.Error)
                    if (prefs.notifyErrors) Desktop.notify(app.cl0udly.data.I18n.t("cl0udly ran into an error"), msg)
                    app.cl0udly.ui.cloud.MascotSignals.outcome = app.cl0udly.ui.cloud.Outcome(ok = false, sessionId = p.str("sessionID"))
                }
            }
            else -> {
                val sid = p.str("sessionID") ?: p.obj("info")?.str("sessionID") ?: p.obj("part")?.str("sessionID")
                if (sid != null) chats[sid]?.onEvent(e.type, p)
            }
        }
    }

    private var switching = false

    /** A reply ended: the mascot is glad, unless that same reply just failed (an error also ends with "idle"). */
    private fun reacted(id: String) {
        val was = app.cl0udly.ui.cloud.MascotSignals.outcome
        if (!(was != null && !was.ok && was.sessionId == id && System.currentTimeMillis() - was.at < 3000))
            app.cl0udly.ui.cloud.MascotSignals.outcome = app.cl0udly.ui.cloud.Outcome(ok = true, sessionId = id)
    }

    /** Free models already tried for the last message of a chat ("provider/model"). */
    private val hopped = HashMap<String, Set<String>>()

    /**
     * The model took the message and says nothing at all: no error, no retry, only the dots. A minute and a half
     * without a single word, thought or step from a free one, and the next gets its turn (like the phone).
     */
    private suspend fun watchSilence(id: String, repliesBefore: Int) {
        val sent = chat(id).messages.lastOrNull { it.info.isUser }?.info?.time?.created
        kotlinx.coroutines.delay(SILENCE)
        val c = chat(id)
        if (statuses[id] != "busy" || permissions.any { it.sessionID == id } || questions.any { it.sessionID == id }) return
        // another message went out since: that one has a watch of its own
        if (sent != null && (c.messages.lastOrNull { it.info.isUser }?.info?.time?.created ?: 0) > sent + 5_000) return
        val said = c.messages.filter { !it.info.isUser }.drop(repliesBefore).any { m -> m.parts.any { it.type == "tool" || it.text.isNotBlank() } }
        if (!said) hop(id)
    }

    /** What the hop says: the reason, when the model gave one. */
    private fun hopText(from: String, why: String, to: String) = when {
        Refusal.of(why, true) == Refusal.Kind.Region -> "$from isn't available in your country, switched to $to"
        Limits.isLimit(null, why) -> "$from's free limit is used up, switched to $to"
        else -> "The model isn't answering, switched to $to"
    }

    /**
     * A free model refused for good (switched off, or closed for this country). That comes as an error rather than a
     * retry, so nothing else would move on. True when another one takes over and the error needs no words.
     */
    private fun moveOn(id: String, msg: String): Boolean {
        if (!Limits.final(msg)) return false
        val cur = prefs.providerId + "/" + prefs.modelId
        // the chat was on another model when it asked: the refusal isn't about the chosen one
        chats[id]?.messages?.lastOrNull { it.info.isUser }?.info?.modelName?.let { if (it != prefs.modelId) return false }
        Limits.refused += cur
        if (!canHop(id) || Limits.nextFree(tried = hopped[id].orEmpty() + cur) == null) return false
        scope.launch {
            // the hop that led to this model may still be finishing
            kotlinx.coroutines.withTimeoutOrNull(10_000) { while (switching) kotlinx.coroutines.delay(50) }
            if (prefs.providerId + "/" + prefs.modelId == cur) hop(id, msg)
        }
        return true
    }

    private fun canHop(id: String): Boolean {
        val cur = prefs.providerId + "/" + prefs.modelId
        val pick = picks.firstOrNull { it.provider.id == prefs.providerId && it.model.id == prefs.modelId } ?: return false
        return prefs.providerId == "opencode" && Helpers.cost(pick) == "free" && all[id]?.parentID?.isNotBlank() != true && !MegaSearch.isMega(id) && (hopped[id].orEmpty() + cur).size <= 4
    }

    /**
     * A free OpenCode model hit its limit or doesn't answer: the task goes on with another free one, four at most
     * per message of yours (like the phone). What the agent has already done stays: then it is told to continue, and
     * only a message nothing was done for is sent again. A model you pay for is never swapped.
     */
    private fun hop(id: String, why: String = "") {
        val cur = prefs.providerId + "/" + prefs.modelId
        if (switching || !canHop(id)) return
        val from = picks.firstOrNull { it.provider.id == prefs.providerId && it.model.id == prefs.modelId }?.label ?: prefs.modelId
        val tried = hopped[id].orEmpty() + cur
        switching = true
        scope.launch {
            try {
                val c = chat(id)
                val at = c.messages.indexOfLast { it.info.isUser }
                val last = c.messages.getOrNull(at) ?: return@launch
                // the chat still runs on a model you have already switched away from: your choice wins
                last.info.modelName?.let { if (it != prefs.modelId) return@launch }
                val text = last.parts.filter { it.type == "text" && it.raw.str("synthetic") != "true" }.joinToString("\n") { it.text }
                val worked = c.messages.drop(at + 1).any { m -> m.parts.any { it.type == "tool" || it.type == "text" && it.text.isNotBlank() } }
                // with no other free model the retry card stays and offers the ways out
                val next = Limits.nextFree(tried = tried) ?: return@launch
                abortAndWait(id)
                prefs.providerId = next.provider.id; prefs.modelId = next.model.id; prefs.variant = ""
                toasts.tryEmit(I18n.t(hopText(from, why, next.label)))
                hopped[id] = tried
                if (worked || text.isBlank()) send(id, I18n.t("Continue from where you stopped."), internal = true)
                else {
                    val files = filesOf(last)
                    runCatching { api.revert(id, all[id]?.directory, last.id) }
                    c.truncateFrom(last.id)
                    send(id, text, internal = true, keep = files)
                }
            } catch (e: Exception) {
                toasts.tryEmit(e.message ?: "Could not switch the model")
            } finally { switching = false }
        }
    }

    // ---------- messages that wait their turn (cl0udly-mobile #58, as on the phone) ----------

    internal var queue by androidx.compose.runtime.mutableStateOf(Queue.load(prefs.queuedTexts))
        private set
    private val errorAt = HashMap<String, Long>()

    private fun changeQueue(f: (Queue) -> Queue) {
        val next = f(queue)
        if (next != queue) { queue = next; if (prefs.remoteUrl.isBlank()) prefs.queuedTexts = next.save { false } }
    }

    fun enqueue(id: String, text: String, files: List<String>) = changeQueue { it.add(id, Queued(text, files)) }
    fun unqueue(id: String, m: Queued) = changeQueue { it.remove(id, m.id) }
    /** "Send now" on a queue that stands still. */
    fun releaseQueue(id: String) { lastError.remove(id); changeQueue { it.release(id) } }

    /** Nothing runs in the chat and nothing is about to: no question open, no retry, no compacting, no rewinding. */
    private fun quiet(id: String): Boolean = statuses[id] == null && !stoppedByHand(id) && id !in compacting && !switching && stalled[id] == null &&
        permissions.none { it.sessionID == id } && questions.none { it.sessionID == id } && System.currentTimeMillis() - (cutForSend[id] ?: 0) > 10_000

    /** Sends what waits, one message per finished task. A task that failed keeps its queue: the next step may need it. */
    private suspend fun runQueue() {
        while (true) {
            kotlinx.coroutines.delay(700)
            val before = queue.ready(::quiet)
            if (before.isEmpty()) continue
            // still quiet a moment later: a task that goes on by itself is idle for a second in between
            kotlinx.coroutines.delay(1_300)
            for (id in queue.ready(::quiet).filter { it in before }) {
                // the app often goes on after an error by itself (a cut-off reply, a request too big): give it time to
                if (lastError.containsKey(id)) { if (System.currentTimeMillis() - (errorAt[id] ?: 0) > 20_000) changeQueue { it.hold(id) }; continue }
                // the app's list may have missed the start of a turn: the server knows
                val running = runCatching { api.statuses(all[id]?.directory)[id]?.str("type")?.let { it != "idle" } == true }.getOrDefault(true)
                if (running) continue
                val next = queue.waiting[id]?.firstOrNull() ?: continue
                changeQueue { it.remove(id, next.id) }
                // a message that couldn't go comes back on the chat's own card with "Send again"
                send(id, next.text, next.files)
            }
        }
    }

    /** Stops what runs now and sends this instead; the work done so far stays. */
    fun sendInstead(id: String, text: String, files: List<String>) = scope.launch {
        if (statuses[id] != null) runCatching { abortAndWait(id) }.onFailure {
            stalled[id] = Stall(text, files, it.message) // the words come back with "Send again"
            return@launch
        }
        send(id, text, files)
    }

    // ---------- actions ----------

    /** Starts a session in [directory] (chats folder or a project) and sends the first message. */
    suspend fun startAndSend(directory: String, text: String, files: List<String> = emptyList()): String? = try {
        java.io.File(directory).mkdirs()
        if (!MegaSearch.ready(null)) throw MegaSearch.Cancelled()
        val s = api.createSession(directory)
        all[s.id] = s
        send(s.id, text, files)
        s.id
    } catch (e: MegaSearch.Cancelled) { null } catch (e: Exception) { toasts.tryEmit(e.message ?: "Could not start a chat"); null }

    /** Starts an empty session in [directory] and keeps it out of the chat lists, for a chat the app opens itself (LangMaker). */
    suspend fun newChat(directory: String): String {
        java.io.File(directory).mkdirs()
        val s = api.createSession(directory)
        HiddenSessions.add(s.id)
        all[s.id] = s
        chats.getOrPut(s.id) { Chat(s.id, api).also { it.directory = s.directory } }
        return s.id
    }

    /** Ids whose Mega search rules are already on the server, by what they were made from. */
    private val megaRuled = HashMap<String, String>()

    /** [internal]: a message the app sends itself during a Mega search (a hint from a card, "write the report"). */
    /** [keep]: files of an earlier message, as the server has them, that go again with the new text. */
    suspend fun send(id: String, text: String, files: List<String> = emptyList(), internal: Boolean = false, keep: List<JsonObject> = emptyList()) {
        // a new message makes an undo final (OpenCode drops the reverted messages then)
        Rewind.undone.remove(id)
        if (!internal) { resent.remove(id); ChatModels.sent(id); continued.remove(id); shrunk.remove(id); hopped.remove(id) }
        if (chat(id).messages.lastOrNull { !it.info.isUser }?.info?.let { it.isSummary && it.error != null } == true) dropFailedSummary(id)
        val typed = text
        val asked = System.currentTimeMillis()
        stalled.remove(id)
        lastError.remove(id)
        // a Mega search: the risk notice on the first one, its instructions and web rules on every message
        val mega = try { MegaSearch.prepare(id, text, internal) } catch (e: MegaSearch.Cancelled) { return }
        if (mega != null && megaRuled[id] != MegaSearch.ruleKey(id)) runCatching {
            api.setSessionPermission(id, all[id]?.directory, kotlinx.serialization.json.JsonArray(mega.rules))
            megaRuled[id] = MegaSearch.ruleKey(id)
        }
        val text = mega?.text ?: text
        Sounds.play(Sounds.S.Send)
        // a limit or an overloaded provider keeps OpenCode retrying the old model for hours, and a new message
        // would wait behind it: stop the retries so the message goes out now, with the model picked for it
        if (statuses[id] == "retry") {
            cutForSend[id] = System.currentTimeMillis()
            runCatching { api.abort(id, all[id]?.directory) }
            retryNote.remove(id)
            // the new message must not go in before the old turn is really gone, or the abort takes it too
            kotlinx.coroutines.withTimeoutOrNull(8000) { while (statuses[id] != null) kotlinx.coroutines.delay(100) }
        }
        val c = chat(id)
        // "/name args": a slash command the server knows runs as a command, not as plain text
        if (text.startsWith("/") && files.isEmpty() && keep.isEmpty()) {
            val name = text.drop(1).substringBefore(' ')
            if (commands.any { it.name == name }) {
                c.addLocalUser(text); statuses[id] = "busy"
                Helpers.pull()
                runCatching { api.command(id, all[id]?.directory, name, text.drop(1).substringAfter(' ', ""), prefs.providerId, prefs.modelId, prefs.agent) }
                    .onFailure { statuses.remove(id); toasts.tryEmit(it.message ?: "Could not run /$name") }
                return
            }
            if (name == "compact") { compact(id); return }
        }
        // the bubble first, with the files as they are on disk: shrinking a picture for the model takes a moment,
        // and the input is already empty. The server's copy takes the bubble's place without a jump (Chat.upsertPart).
        val local = c.addLocalUser(text, files.mapNotNull { path ->
            java.io.File(path).takeIf { it.exists() }?.let { f ->
                buildJsonObject {
                    put("type", JsonPrimitive("file")); put("mime", JsonPrimitive(Attachments.mime(f)))
                    put("url", JsonPrimitive(f.toURI().toString())); put("filename", JsonPrimitive(f.name))
                }
            }
        } + keep)
        Helpers.pull()
        // pictures for a model that can't see them: say so instead of failing quietly
        if (files.any { Attachments.isImage(it) } && pick?.model?.supportsImages == false) toasts.tryEmit("${pick?.label} can't see pictures: it gets the file name only")
        val fileParts = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) { files.mapNotNull { Attachments.part(it) } }
        statuses[id] = "busy"
        try {
            val parts = buildJsonArray {
                if (text.isNotBlank()) add(buildJsonObject { put("type", JsonPrimitive("text")); put("text", JsonPrimitive(text)) })
                fileParts.forEach { add(it) }
                keep.forEach { add(it) }
                // the date and time, as a hidden part of the message (in the system text it would break the prompt cache every minute)
                add(buildJsonObject { put("type", JsonPrimitive("text")); put("text", JsonPrimitive(nowLine())); put("synthetic", JsonPrimitive(true)) })
            }
            val system = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                Helpers.writeSettings()
                listOfNotNull(
                    Instructions.block(),
                    prefs.userAbout.takeIf { it.isNotBlank() }?.let { "About the user (from their settings):\n$it" }, // i18n-ignore
                    Memory.systemBlock(id),
                    AppControl.INSTRUCTION.takeIf { AppBridge.on() },
                    workspace(id)?.let(::workspaceInstruction),
                    mega?.system,
                    PLAN_INSTRUCTION,
                    NARRATE_INSTRUCTION,
                    SECTIONS_INSTRUCTION.takeIf { prefs.replyCards },
                    app.cl0udly.ui.NextSteps.INSTRUCTION.takeIf { prefs.nextSteps && !internal },
                    ASK_INSTRUCTION,
                    Plot.INSTRUCTION,
                    app.cl0udly.ui.Charts.INSTRUCTION,
                ).joinToString("\n\n").ifBlank { null }
            }
            api.promptAsync(
                id, all[id]?.directory, parts, mega?.provider ?: prefs.providerId, mega?.model ?: prefs.modelId, prefs.agent,
                if (mega?.model != null) null else prefs.variant.ifBlank { null }, system,
            )
            pick?.let { prefs.useModel(it.key) }
            if (!internal || id in resent || id in hopped) {
                val replies = c.messages.count { !it.info.isUser }
                scope.launch { watchStart(id, replies, typed, files, keep) }
                scope.launch { watchSilence(id, replies) }
            }
        } catch (e: Exception) {
            // no answer, yet the server took it: sending it again by hand would double it
            if (e is java.io.IOException && e !is app.cl0udly.api.ApiException && arrived(id, all[id]?.directory, text, asked)) {
                val replies = c.messages.count { !it.info.isUser }
                runCatching { c.load() }
                scope.launch { watchStart(id, replies, typed, files, keep) }
                return
            }
            c.dropLocal(local); statuses.remove(id)
            // the words come back on a card with "Send again" instead of being lost with the bubble
            if (internal) toasts.tryEmit(e.message ?: "Could not send") else stalled[id] = Stall(typed, files, e.message ?: "Could not send", keep)
        }
    }

    /**
     * The server takes the message at once and works on it after, so a reply that never starts (a lost event,
     * a model that fails before it answers) used to leave the chat empty. Twice it asks the server itself,
     * and if there is still nothing, the chat says so and offers to send the message again.
     */
    private suspend fun watchStart(id: String, repliesBefore: Int, typed: String, files: List<String>, keep: List<JsonObject>) {
        fun replies() = chat(id).messages.count { !it.info.isUser }
        fun started() = statuses.containsKey(id) || replies() > repliesBefore
        for (wait in listOf(8_000L, 17_000L)) {
            // an error before any reply ends the wait at once: the card instead of an empty chat
            kotlinx.coroutines.withTimeoutOrNull(wait) { while (!(lastError.containsKey(id) && !statuses.containsKey(id))) kotlinx.coroutines.delay(500) }
            if (stoppedByHand(id)) return
            if (lastError.containsKey(id) && replies() <= repliesBefore) break
            if (started()) return
            runCatching { api.statuses(all[id]?.directory)[id]?.str("type")?.takeIf { it != "idle" }?.let { statuses[id] = it } }
            runCatching { chat(id).load() }
            if (started()) return
        }
        if (resend(id, typed, files, keep)) return
        stalled[id] = Stall(typed, files, lastError[id], keep)
    }

    /**
     * The same text goes out once more: the copy the server already has goes first, or the chat shows it twice and the
     * model answers it twice. False when the server is working on that copy right now, and nothing needs to be sent.
     */
    private suspend fun clearUnanswered(id: String, dir: String?, text: String): Boolean {
        val ids = unanswered(api.messages(id, dir, 8), text)
        if (ids.isEmpty()) return true
        api.statuses(dir)[id]?.str("type")?.takeIf { it != "idle" }?.let { t -> statuses[id] = t; chat(id).load(); return false }
        ids.forEach { api.deleteMessage(id, dir, it) }
        chat(id).takeBack(ids)
        return true
    }

    /** The connection broke while the message was being handed over, but the server has it. */
    private suspend fun arrived(id: String, dir: String?, text: String, since: Long): Boolean = kotlinx.coroutines.withTimeoutOrNull(6_000) {
        runCatching { api.messages(id, dir, 4).lastOrNull { it.info.isUser }?.let { it.info.time.created >= since && it.parts.say(text) } }.getOrNull()
    } == true

    /** "Send again" on the card of a message that never started. */
    suspend fun sendAgain(id: String, s: Stall) {
        stalled.remove(id)
        val go = runCatching { clearUnanswered(id, all[id]?.directory, s.text) }.getOrElse { stalled[id] = Stall(s.text, s.files, it.message, s.keep); return }
        if (go) send(id, s.text, s.files, keep = s.keep)
    }

    /** Chats whose last message was already sent a second time by the app. */
    private val resent = HashSet<String>()

    /**
     * The server was reloading or its first load was cut off, and the message died in it: that is nobody's fault but
     * ours, so it is loaded again and the message goes out once more by itself. Only a second failure is shown.
     */
    private suspend fun resend(id: String, typed: String, files: List<String>, keep: List<JsonObject>): Boolean {
        if (lastError[id]?.contains("fibers interrupted", ignoreCase = true) != true || prefs.remoteUrl.isNotBlank() || !resent.add(id)) return false // i18n-ignore
        return runCatching {
            val dir = all[id]?.directory
            // a reload ends the replies of the other chats in this folder: with one running, only ask again
            if (statuses.keys.none { it != id && all[it]?.directory == dir }) api.disposeInstance(dir)
            if (clearUnanswered(id, dir, typed)) send(id, typed, files, internal = true, keep = keep)
        }.isSuccess
    }

    /** A copy of the chat; with [before], only the messages before that one. */
    fun fork(id: String, before: String? = null) = scope.launch {
        runCatching { val s = api.forkSession(id, all[id]?.directory, before); all[s.id] = s; app.cl0udly.ui.Nav.go(app.cl0udly.ui.Screen.Chat(s.id)) }
            .onFailure { toasts.tryEmit(it.message ?: "Could not fork") }
    }

    fun archive(id: String) = scope.launch {
        runCatching { api.archiveSession(id, all[id]?.directory); all[id]?.let { all[id] = it.copy(time = it.time.copy(archived = System.currentTimeMillis())) } }
            .onFailure { toasts.tryEmit(it.message ?: "Could not archive") }
    }

    /** Claude's "Compact session": OpenCode summarizes the conversation so far and keeps going from the summary. */
    fun compact(id: String) = scope.launch { compactNow(id) }

    /** The whole transcript as Markdown, for Export: all of it, not only the part the screen holds. */
    suspend fun exportMarkdown(id: String): String {
        val s = all[id]
        return ChatExport.markdown(s?.displayTitle ?: id, api.messages(id, s?.directory, 5000), I18n.t("You"), "cl0udly", I18n.t("Attached"), I18n.t("Edited").trim())
    }

    /** Chats the user stopped by hand, and when: the stop is neither a failure nor a finished task. */
    private val stoppedAt = HashMap<String, Long>()
    private fun stoppedByHand(id: String) = stoppedAt[id]?.let { System.currentTimeMillis() - it < 8000 } == true

    fun stop(id: String) = scope.launch {
        changeQueue { it.hold(id) } // stop means stop: what waited for the end of this task doesn't start on its own
        stoppedAt[id] = System.currentTimeMillis()
        statuses.remove(id); retryNote.remove(id) // stops on the screen at once, a busy server gets to it a little later
        runCatching { api.abort(id, all[id]?.directory) }.onFailure { toasts.tryEmit("The server didn't answer, the reply may still be running") }
    }

    fun rename(id: String, title: String) = scope.launch {
        runCatching { api.renameSession(id, all[id]?.directory, title) }.onFailure { toasts.tryEmit(it.message ?: "Could not rename") }
    }

    /** Something that can be taken back for a few seconds: the bar at the bottom shows [text] and "Undo". */
    class Undo(val text: String, val undo: () -> Unit)
    var undo by androidx.compose.runtime.mutableStateOf<Undo?>(null)

    /**
     * The chat disappears at once and "Undo" brings it back for four seconds; only then is it removed on
     * the server, so a slip of the mouse loses nothing (as on the phone).
     */
    /**
     * A regular chat's own folder next to the chats: the files the agent makes for it, so chats no longer mix
     * their files (issue #30, as on the phone). Null for code sessions and for a server on another computer.
     */
    fun workspace(id: String): String? {
        if (prefs.remoteUrl.isNotBlank()) return null
        val s = session(id) ?: return null
        if (!isChat(s)) return null
        return java.io.File(CHAT_DIR, id).also { java.io.File(it, "outbox").mkdirs() }.absolutePath
    }

    /** The chat's folder goes with the chat, without following links out of it. */
    private fun dropWorkspace(id: String, dir: String?) {
        if (prefs.remoteUrl.isNotBlank() || dir != CHAT_DIR || id.isBlank() || '/' in id || '\\' in id) return
        val root = java.io.File(CHAT_DIR, id).toPath()
        runCatching {
            if (!java.nio.file.Files.isDirectory(root, java.nio.file.LinkOption.NOFOLLOW_LINKS)) return
            java.nio.file.Files.walkFileTree(root, object : java.nio.file.SimpleFileVisitor<java.nio.file.Path>() {
                override fun visitFile(f: java.nio.file.Path, a: java.nio.file.attribute.BasicFileAttributes) = java.nio.file.FileVisitResult.CONTINUE.also { runCatching { java.nio.file.Files.delete(f) } }
                override fun postVisitDirectory(d: java.nio.file.Path, e: java.io.IOException?) = java.nio.file.FileVisitResult.CONTINUE.also { runCatching { java.nio.file.Files.delete(d) } }
            })
        }
    }

    fun delete(id: String) {
        val s = all.remove(id) ?: return
        var undone = false
        val u = Undo("Chat deleted") { undone = true; all[id] = s }
        undo = u
        scope.launch {
            kotlinx.coroutines.delay(4200)
            if (undo === u) undo = null
            if (undone) return@launch
            runCatching { api.deleteSession(id, s.directory); chats.remove(id); dropWorkspace(id, s.directory) }
                .onFailure { all[id] = s; toasts.tryEmit(it.message ?: "Could not delete") }
        }
    }

    /** Your earlier message with new text: the chat goes back to it (files too) and the agent answers again. */
    fun edit(id: String, m: ChatMessage, text: String) = scope.launch {
        runCatching {
            val dir = all[id]?.directory
            val keep = filesOf(m)
            abortAndWait(id)
            api.revert(id, dir, m.id)
            chat(id).truncateFrom(m.id)
            send(id, text, keep = keep)
        }.onFailure { toasts.tryEmit(it.message ?: "Could not edit") }
    }

    /** The server refuses to go back while the turn still runs, and it ends a moment after the stop. */
    private suspend fun abortAndWait(id: String) {
        val dir = all[id]?.directory
        // our own stop: neither a failure nor a finished task
        val now = System.currentTimeMillis()
        cutForSend[id] = now; stoppedAt[id] = now
        // the server is asked, not the app's own list: going back while the turn runs deletes the message it is
        // writing to, and it dies on a database error (cl0udly-mobile #48)
        val quiet = try { stopTurn({ api.abort(id, dir) }, { api.statuses(dir)[id]?.str("type")?.let { it != "idle" } == true }) }
            finally { if (stoppedAt[id] == now) stoppedAt.remove(id) }
        if (!quiet) error(I18n.t("The last reply is still stopping. Try again in a moment."))
        cutForSend[id] = System.currentTimeMillis() // what comes next is on its way: the queue waits for it
        kotlinx.coroutines.withTimeoutOrNull(3000) { while (statuses[id] != null) kotlinx.coroutines.delay(100) }
    }

    /** The files of a message as the server has them, to go again with it: editing or retrying used to drop them. */
    private fun filesOf(m: ChatMessage): List<JsonObject> = m.parts.filter { it.type == "file" && it.raw.str("url")?.startsWith("data:") == true }.map { p ->
        JsonObject(p.raw.filterKeys { it in setOf("type", "mime", "url", "filename") })
    }

    /** Undoes the agent's work from [m] on: those messages go and the files it changed come back as they were. */
    fun undoFrom(id: String, m: ChatMessage) = scope.launch {
        runCatching {
            val dir = all[id]?.directory
            changeQueue { it.hold(id) }
            abortAndWait(id)
            api.revert(id, dir, m.id)
            chat(id).truncateFrom(m.id)
            Rewind.undone[id] = true
        }.onFailure { toasts.tryEmit(it.message ?: "Could not undo") }
    }

    /** Brings back what undoFrom took away; possible until the next message is sent. */
    fun restoreUndone(id: String) = scope.launch {
        runCatching { api.unrevert(id, all[id]?.directory); Rewind.undone.remove(id); chat(id).bringBack(); chat(id).load() }
            .onFailure { toasts.tryEmit(it.message ?: "Could not restore") }
    }

    /**
     * Sends your last message again in place of the reply. [effort]: this one answer at that thinking level
     * ("with deeper thinking"), the chosen level stays.
     */
    fun retryLast(id: String, effort: String? = null) = scope.launch {
        val c = chat(id)
        val last = c.messages.lastOrNull { it.info.isUser } ?: return@launch
        val text = last.parts.filter { it.type == "text" && it.raw.str("synthetic") != "true" }.joinToString("\n") { it.text }
        val keep = filesOf(last)
        if (text.isBlank() && keep.isEmpty()) return@launch
        runCatching { abortAndWait(id) }.onFailure { toasts.tryEmit(it.message ?: "Could not edit"); return@launch }
        runCatching { api.revert(id, all[id]?.directory, last.id) }
        c.truncateFrom(last.id)
        val was = prefs.variant
        if (effort != null) prefs.variant = effort
        try { send(id, text, keep = keep) } finally { if (effort != null) prefs.variant = was }
    }

    /** The model's deepest thinking level when it has one above the level in use, as in ChatGPT's "Use Thinking". */
    fun deeperEffort(): String? {
        val have = pick?.model?.variantNames.orEmpty()
        return listOf("max", "xhigh", "high").firstOrNull { it in have }?.takeIf { it != prefs.variant }
    }

    fun replyPermission(r: PermissionReq, reply: String) = scope.launch {
        runCatching { api.replyPermission(r.id, all[r.sessionID]?.directory, reply); permissions.removeAll { it.id == r.id } }
            .onFailure { toasts.tryEmit(it.message ?: "Could not answer") }
    }

    /**
     * As on the phone: a question left unanswered for 10 minutes (you walked away) is answered with "pick what you
     * think best", so a long task doesn't stand still. Off in Settings, Notifications.
     */
    private fun autoAnswer(q: QuestionReq, dir: String?) {
        if (!prefs.questionAuto) return
        scope.launch {
            kotlinx.coroutines.delay(10 * 60_000L)
            if (questions.none { it.id == q.id } || !prefs.questionAuto) return@launch
            val answers = q.questions.map { item ->
                if (item.custom) listOf("No answer from me for 10 minutes. Pick the option you think is best and carry on.") // i18n-ignore
                else listOfNotNull(item.options.firstOrNull()?.label)
            }
            runCatching { api.replyQuestion(q.id, dir ?: all[q.sessionID]?.directory, answers) }.onSuccess { questions.removeAll { it.id == q.id } }
        }
    }

    fun replyQuestion(q: QuestionReq, answers: List<List<String>>?) = scope.launch {
        runCatching {
            val dir = all[q.sessionID]?.directory
            if (answers == null) api.rejectQuestion(q.id, dir) else api.replyQuestion(q.id, dir, answers)
            questions.removeAll { it.id == q.id }
        }.onFailure { toasts.tryEmit(it.message ?: "Could not answer") }
    }
}

/**
 * The server's list, asked for a while ago, together with what the events changed since: what came or went after
 * [before] was taken wins over [server], which may not know of it yet.
 */
internal fun <V> settled(before: Map<String, V>, now: Map<String, V>, server: Map<String, V>): Map<String, V> =
    server.filterKeys { it in now || it !in before } + now.filter { (k, v) -> before[k] != v }

/** "Now: Sunday, 15 November 2026, 15:42 (Europe/Warsaw)", for the agent. */
internal fun nowLine(): String {
    val z = java.time.ZonedDateTime.now()
    return "Now: " + z.format(java.time.format.DateTimeFormatter.ofPattern("EEEE, d MMMM yyyy, HH:mm", java.util.Locale.ENGLISH)) + " (" + z.zone.id + ")" // i18n-ignore
}

/** Choices the agent would otherwise make quietly come to the user as a question card: up to three options or their own answer. */
internal const val ASK_INSTRUCTION = "When the request leaves a real choice open (which approach, what it should look like, how much to do) " +
    "or something is unclear, don't pick silently: ask with the question tool before doing that part. Give two or three short " +
    "options in the user's language, the one you'd pick first with \"(Recommended)\" after its label; the user can also type " +
    "their own answer. Ask everything you need in one go, then carry on. Don't ask about what you can find out yourself, " +
    "about small details, or for permission to continue."

private fun workspaceInstruction(dir: String) = "This chat has its own folder, $dir. " + // i18n-ignore
    "Work there and save files you make for the user in $dir/outbox, then put their absolute paths in your reply." // i18n-ignore

// the tool steps stay folded until the user opens them, so the agent says in a line what it is about to do,
// the way Claude Code and Codex narrate their work, and the chat reads as a story instead of a closed box
private const val NARRATE_INSTRUCTION = "Before each group of tool calls, write one short sentence in the user's language saying what you are about to do and why, for example \"Let me check how the tests run.\" or \"The error comes from the parser, fixing it now.\" Keep it to one line and don't repeat it after the tools." // i18n-ignore

// "Replies with sections" on: the app frames each part that starts with a heading as a card of its own, so
// the agent has to write those headings; without them the reply stayed one plain block (reported in the chat)
private const val SECTIONS_INSTRUCTION = "Replies are shown with sections: every part that starts with a Markdown heading (## Heading) becomes its own card. When a reply has more than one part (steps, options, a summary and details), start each part with a short ## heading in the user's language. A short answer of a few sentences needs no heading." // i18n-ignore

/** The user sees the todo list as a "Progress" card over their input, so the agent keeps one for real work. */
internal const val PLAN_INSTRUCTION = "For a task with three or more steps, keep a plan with the todowrite tool: write the steps " + // i18n-ignore
    "(short, in the user's language), then start on the first one right away in the same reply and work through all of them " +
    "without stopping to ask for permission, unless you truly need something from the user. Keep exactly one step in_progress " +
    "and mark each completed with todowrite as soon as it is done, before moving to the next. Don't talk about the list or " +
    "where it is shown. Skip the plan for questions, chat and one-step work."

/**
 * Stops a turn and waits until the server itself says it is over; false when it still runs after [limit] ms.
 * Asked for once more midway: a stop that comes before the turn got going can pass it by.
 */
internal suspend fun stopTurn(abort: suspend () -> Unit, running: suspend () -> Boolean, limit: Long = 20_000, step: Long = 300): Boolean {
    runCatching { abort() }
    var waited = 0L
    while (true) {
        // no answer is not "over"
        if (runCatching { running() }.getOrDefault(true).not()) return true
        if (waited >= limit) return false
        kotlinx.coroutines.delay(step); waited += step
        if (waited % (step * 10) == 0L) runCatching { abort() }
    }
}
