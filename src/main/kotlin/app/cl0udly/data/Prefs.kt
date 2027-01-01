package app.cl0udly.data

import androidx.compose.runtime.mutableStateMapOf
import app.cl0udly.api.OcJson
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonPrimitive
import java.io.File
import kotlin.properties.ReadWriteProperty
import kotlin.reflect.KProperty

/** Where the app keeps its files: XDG folders, like every Linux program. */
val SIDEBAR_ROWS = listOf("search", "projects", "memory", "customize", "mascot")

object Paths {
    private val home = System.getProperty("user.home")
    // XDG folders on Linux, AppData on Windows, Application Support on macOS
    val data = File(Os.dataHome, "cl0udly")
    val config = File(Os.configHome, "cl0udly")
    /** Plain chats live in their own folder, everything else is a project (Code). */
    val chats = File(data, "chats")
    /** Our OpenCode's config folder (its XDG_CONFIG_HOME is data/opencode/config). */
    val opencodeConfig = File(data, "opencode/config/opencode")
    /** Memory: notes the agent keeps about the user, the same layout as on the phone. */
    val memory = File(data, "memory")
}

/** Folder of plain chats, as the server sees it. */
val CHAT_DIR: String get() = Paths.chats.absolutePath

/**
 * Settings in ~/.config/cl0udly/prefs.json. Every value is a string in a state map, so a change
 * recomposes the screens that read it, and the file is written right away.
 */
class Prefs(private val file: File = File(Paths.config, "prefs.json")) {
    private val values = mutableStateMapOf<String, String>()

    init {
        runCatching {
            (OcJson.parseToJsonElement(file.readText()) as? JsonObject)?.forEach { (k, v) ->
                (v as? JsonPrimitive)?.contentOrNull?.let { values[k] = it }
            }
        }
        // someone who used cl0udly before the welcome existed doesn't get it now
        if ("introSeen" in values && "welcomeSeen" !in values) values["welcomeSeen"] = "true" // i18n-ignore
        // only cl0udly's own looks stay: one borrowed from another app reads as cl0udly
        values["edition"]?.let { if (it != "cloud" && it != "graphite") values["edition"] = "cloud" }
        // quick replies are gone: drop what they kept, once
        listOf("quickPhrases", "quickOn", "reflectPeriod").filter { it in values }.takeIf { it.isNotEmpty() }?.let { gone -> // i18n-ignore
            gone.forEach { values.remove(it) }; save()
        }
    }

    private fun save() {
        runCatching {
            file.parentFile.mkdirs()
            val tmp = File(file.parentFile, file.name + ".tmp")
            tmp.writeText(OcJson.encodeToString(JsonObject.serializer(), JsonObject(values.toMap().mapValues { JsonPrimitive(it.value) })))
            tmp.renameTo(file)
        }
    }

    private fun str(default: String, key: String? = null) = object : ReadWriteProperty<Any?, String> {
        override fun getValue(thisRef: Any?, property: KProperty<*>) = values[key ?: property.name] ?: default
        override fun setValue(thisRef: Any?, property: KProperty<*>, value: String) {
            val k = key ?: property.name
            if (values[k] == value) return
            values[k] = value; save()
        }
    }

    private fun flag(default: Boolean) = object : ReadWriteProperty<Any?, Boolean> {
        override fun getValue(thisRef: Any?, property: KProperty<*>) = values[property.name]?.toBooleanStrictOrNull() ?: default
        override fun setValue(thisRef: Any?, property: KProperty<*>, value: Boolean) {
            if (values[property.name] == value.toString()) return
            values[property.name] = value.toString(); save()
        }
    }

    // server
    var serverPort by str("4196")
    var serverPassword by str("")
    /** Another computer's `opencode serve` (address and password); empty means our own server. */
    /** Dictation language for Whisper: "ru" (with English words), "en" or "auto". */
    /** A language code of the speech; "auto" is the system's. */
    var voiceLang by str("auto")
    /** "whisper" keeps whisper.cpp where it is installed. */
    var voiceEngine by str("")
    /** The dictionary of names, "heard = written" a line; "" is the one that comes with the app. */
    var voiceWords by str("")
    /** Closing the window hides it to the tray (when the panel has one) instead of quitting. */
    var closeToTray by flag(true)
    var sounds by flag(true)
    /** The limit window already warned about, "5-hour@<reset>". */
    var limitWarned by str("")
    /** system | en | ru: the app's own words. */
    var language by str("system")
    var trayHintShown by flag(false)
    var seenVersion by str("")
    /** The chess game in progress with its settings, as JSON. */
    var chessGame by str("")
    /** What the server on this computer shows to use the app's own tools (AppBridge). */
    var appToken by str("")
    var remoteUrl by str("")
    var remotePassword by str("")

    // you
    var name by str(System.getProperty("user.name").replaceFirstChar { it.uppercase() })

    // look
    var edition by str("cloud")
    /** cl0udly's design: "new" (paper, almost) or "classic" (night sky with pixel clouds). */
    var cloudStyle by str("new")
    var replyCards by flag(true)   // a reply split into cards at its headings, like in Claude
    var colorMode by str("system")
    /** Dark theme on pure black, for OLED screens. */
    var amoled by flag(false)
    /** "" keeps the look's own accent, else #RRGGBB. */
    var accentColor by str("")
    /** Replies: "" the look's font, or sans | serif | mono. */
    var replyFont by str("")
    /** Line spacing of replies: "" normal, tight or loose. */
    var lineSpacing by str("")
    /** Space between messages: "" normal, compact or roomy. */
    var chatDensity by str("")
    /** The user's picture behind the chat: a file of ours in the data folder, see ChatPicture. */
    var chatBackground by str("")
    /** How much the page colour covers it, percent. */
    var chatBgDim by str("70")
    var textSize by str("default")
    /** Snow, frost and the New Year countdown, 1 December to 15 January. */
    var winter by flag(true)
    // each part of it on its own (Settings → Look → Winter)
    var winterIcons by flag(true)
    var winterFrost by flag(true)
    var winterSnowfall by flag(true)
    var winterCountdown by flag(true)
    var sidebarOpen by flag(true)

    // Layout (Settings → Layout): the pieces taken from the new Claude app, each one on, off or changed, as on the phone
    var tabBar by flag(false)                       // icon tabs at the bottom of the sidebar
    var tabs by str("chats,projects,code,search")
    var listGroup by str("none")                    // day | status | folder | none
    var plusStyle by str("popover")                 // popover (short, the rest under More) | full
    var nextSteps by flag(true)                     // the cloud offers what to do next after finished work
    var replyFiles by flag(true)                    // "Files · 3" under a reply that changed files
    var busySend by str("steer")                   // a message sent while it works: steer | queue | stop (BusySend)
    var queuedTexts by str("")                     // messages waiting for their turn, kept over a restart
    var planPlace by str("chat")                    // chat: the whole plan in the chat | line: one line above the input
    var composerChips by flag(true)                 // folder · branch above the input in Code
    var micHold by flag(true)                       // hold the mic to dictate, let go to insert
    var searchProjects by flag(true)
    var wrapLines by flag(false)
    var diffSigns by flag(true)
    var codeSize by str("12")
    /** Reflect shows the year only, out of the way until it can make a picture to share. */
    val reflectPeriod: String get() = "year"

    // chat
    /** chat | code: the switch in the title bar, like Claude desktop. */
    var mode by str("chat")
    // kept under its old key "providerId"
    private var providerIdStored by str("", key = "providerId")
    /** Called when the model's provider changes: the limits follow the provider in use (UsageTracker). */
    @Volatile var onProviderChanged: (() -> Unit)? = null
    var providerId: String
        get() = providerIdStored
        set(v) { val changed = v != providerIdStored; providerIdStored = v; if (changed) onProviderChanged?.invoke() }
    var modelId by str("")
    var variant by str("")
    /** Each chat remembers its model (ChatModels); off: one model for all chats. */
    var modelPerChat by flag(true)
    var autoContinue by flag(true)
    /** The model picked last, provider<tab>model<tab>variant: what a new chat starts with. */
    var defaultModel by str("")
    /** Models of single chats, chat id to provider<tab>model<tab>variant, one per line. */
    private var chatModels by str("")
    fun chatModel(id: String): String = chatModels.lineSequence().firstOrNull { it.startsWith("$id\t") }?.substringAfter('\t').orEmpty()
    fun setChatModel(id: String, k: String) {
        // the newest 500 chats are plenty
        chatModels = (listOf("$id\t$k") + chatModels.lines().filter { it.isNotBlank() && !it.startsWith("$id\t") }).take(500).joinToString("\n")
    }
    var agent by str("build")
    /** Saved setups (Profiles): name, provider, model, variant, agent, permission mode; tab-separated, one per line. */
    var profiles by str("")
    /** Scheduled tasks (Scheduler), as JSON. */
    var scheduledJson by str("[]")
    /** Recent project folders for Code, newest first, separated by a line break. */
    var projects by str("")

    // Mega search (beta), see MegaSearch
    var megaEnabled by flag(false)       // shows it in the model menu
    var megaArmed by flag(false)         // picked in the menu: the next message starts one
    var megaModel by str("")             // provider/model; "" = the chat's model
    var megaTime by str("30")            // minutes, 0 = no limit
    var megaSites by str("40")
    var megaTokens by str("400")         // thousands, 0 = no limit
    var megaParallel by str("3")
    var megaActions by str("read")       // read | download | code
    var megaAskLinks by flag(true)
    var megaBlock by str("pinterest.com\nquora.com")
    var megaPrefer by str("")
    var megaReport by str("detailed")    // short | detailed | table
    var megaSaveFile by flag(false)
    var megaSaveMemory by flag(false)
    var megaAnim by str("full")          // full | reduced | off
    var megaNotify by flag(true)
    var megaConsent by flag(false)       // the risk notice was accepted
    var megaIds by str("")               // chats that ran one: id@start,…

    // the mascot
    var mascotSleepy by flag(true)
    var mascotMorning by flag(true)
    var mascotSeasonal by flag(true)
    var mascotBattery by flag(true)
    var mascotFollow by flag(true)
    var mascotOutfit by str("auto")
    var lastMorning by str("")
    var petCount by str("0")
    var introSeen by flag(false)
    /** The first-launch welcome (name, memory, account) was shown or skipped. */
    var welcomeSeen by flag(false)

    /** Pinned session ids, newest first. */
    var pinned by str("")
    /** Sidebar rows turned off in Appearance → Sidebar, one key per line. */
    var sidebarHidden by str("")
    val sidebarHiddenSet get() = sidebarHidden.split('\n').filter { it.isNotBlank() }.toSet()
    fun sidebarShows(key: String) = key !in sidebarHiddenSet
    fun toggleSidebar(key: String) { sidebarHidden = (if (key in sidebarHiddenSet) sidebarHiddenSet - key else sidebarHiddenSet + key).joinToString("\n") }
    /** The order of the sidebar's top rows (as the phone's side menu); keys it doesn't know yet go at the end. */
    var sidebarOrder by str("search,projects,memory,customize")
    val sidebarRows get() = (sidebarOrder.split(',').filter { it in SIDEBAR_ROWS } + SIDEBAR_ROWS).distinct()
    fun moveSidebar(key: String, by: Int) {
        val o = sidebarRows.toMutableList()
        val i = o.indexOf(key); val j = i + by
        if (i < 0 || j !in o.indices) return
        o.removeAt(i); o.add(j, key)
        sidebarOrder = o.joinToString(",")
    }
    /** Recently picked models ("provider/model"), the top four get number keys in the picker. */
    var recentModels by str("")
    /** Models hidden from the picker (OpenCode desktop: Settings → Models toggles). */
    var hiddenModels by str("")
    /** Custom instruction sets (JSON), the one in use, and the switch for them all. */
    var instructionSets by str("")
    var activeInstructions by str("")
    var instructionsOn by flag(true)
    /** OpenCode's undo history (project snapshots before each edit); off saves gigabytes. */
    var undoHistory by flag(true)
    /** The app version whose disk use was last looked at, and when (ms). */
    var storageChecked by str("")
    var storageCheckedAt by str("0")
    /** manual: ask before tools; auto: allow everything, like Claude's Auto. */
    var permMode by str("manual")
    /** normal | thinking | verbose: how much of the agent's work the transcript shows. */
    var transcriptView by str("normal")
    var transcriptWidth by str("narrow")
    var motion by str("system")
    var userAbout by str("")

    // notifications and the desktop
    var notifyDone by flag(true)
    var notifyPermission by flag(true)
    /** A question nobody answers for 10 minutes: the agent picks the best option itself. */
    var questionAuto by flag(true)
    var notifyErrors by flag(false)
    var keepAwake by flag(true)
    var runOnStartup by flag(false)
    var autoOpenFiles by flag(true)
    var linksInBrowser by flag(true)
    var terminalShell by str("")

    // Remote control: the phone joins this computer's server over the local network
    var remoteControl by flag(false)
    /** OpenCode updates: when GitHub was last asked, a version that failed its test, why, and a note for the user. */
    var ocChecked by str("0")
    var ocSkip by str("")
    var ocUpdateError by str("")
    var ocNotice by str("")

    // usage limits (OpenCode Go: $12 per 5 hours, $30 a week, $60 a month), counted locally
    var limit5h by str("12")
    var limitWeek by str("30")
    var limitMonth by str("60")
    var limitProviders by str("opencode-go")
    /** Limits follow the provider of the model in use; off: the dollar limits and providers above, set by hand. */
    var limitAuto by flag(true)

    // helpers and working rules (Settings → Helpers)
    /** Models allowed to help, "provider/model" per line. */
    var helperModels by str("")
    /** Of those, the ones that help without asking first. */
    var helperAlways by str("")
    /** The orchestra: cl0udly conducts, with three players ready on the chat's own model (Helpers.READY). */
    var orchestra by flag(false)
    /** Every helper starts without asking. */
    var helperFreely by flag(false)
    /** How deep the players think: "" lets each model decide. */
    var teamThinking by str("")
    /** A level was set once: the config is merged, so it has to be taken back in words. */
    var teamPinned by flag(false)
    /** Subagent names last written to the server's config, to turn off the ones dropped since. */
    var helperApplied by str("")
    var helperParallel by str("3")
    /** Helpers' own names and roles: {"provider/model": {"name", "role"}}. */
    var helperMeta by str("{}")
    /** The team file as cl0udly last wrote it: a different text means the agent changed it. */
    var teamFileLast by str("")
    /** Brief replies and a check of every step, from the cl0udly-brain plugin. */
    var brainStyle by flag(true)
    /** Tool output longer than this many characters is cut to its head and tail; 0 keeps it whole. */
    var commandMinutes by str("10")
    var pictures by str("free") // who draws for generate_image: free, google, openai, openrouter or off
    var brainPrune by str("8000")

    // memory (Settings → Memory)
    var memoryOn by flag(true)
    var memoryAutoSave by flag(true)
    /** ask | auto | off: offer facts as "Remember this?" cards, save them on its own, or only when asked. */
    var memorySave by str("")
    val memoryMode get() = memorySave.ifBlank { if (memoryAutoSave) "ask" else "off" }
    /** Answers to "Remember this?" cards: callID:y|n, newest last. */
    var memoryAnswers by str("")
    fun memoryAnswer(call: String) = memoryAnswers.split(',').firstOrNull { it.startsWith("$call:") }?.substringAfter(':')
    fun answerMemory(call: String, yes: Boolean) {
        memoryAnswers = (memoryAnswers.split(',').filter { it.isNotBlank() && !it.startsWith("$call:") } + "$call:${if (yes) "y" else "n"}").takeLast(300).joinToString(",")
    }
    /** Chats where memory is off, one session id per line. */
    var memoryOff by str("")

    // account
    var signedIn by str("")
    var avatarPath by str("")

    // GitHub sign-in: who is signed in; the token itself lives in the vault (data/vault/github-token)
    var githubLogin by str("")
    var githubName by str("")
    var githubAvatar by str("")

    val projectList: List<String> get() = projects.split('\n').filter { it.isNotBlank() }
    val pinnedList: List<String> get() = pinned.split('\n').filter { it.isNotBlank() }
    val helperModelList get() = helperModels.lines().filter { it.isNotBlank() }
    val helperAlwaysSet get() = helperAlways.lines().filter { it.isNotBlank() }.toSet()
    val helperAppliedList get() = helperApplied.lines().filter { it.isNotBlank() }
    val memoryOffSet get() = memoryOff.lines().filter { it.isNotBlank() }.toSet()
    fun memoryOn(sessionId: String?) = memoryOn && (sessionId == null || sessionId !in memoryOffSet)
    fun setChatMemory(sessionId: String, on: Boolean) { memoryOff = (if (on) memoryOffSet - sessionId else memoryOffSet + sessionId).joinToString("\n") }
    fun toggleHelper(key: String) { helperModels = (if (key in helperModelList) helperModelList - key else helperModelList + key).joinToString("\n") }
    fun setHelperAlways(key: String, on: Boolean) { helperAlways = (if (on) helperAlwaysSet + key else helperAlwaysSet - key).joinToString("\n") }

    /** What you were typing in a chat, kept until you send it or erase it. */
    fun draft(sessionId: String) = values["draft_$sessionId"].orEmpty()
    fun setDraft(sessionId: String, text: String) {
        if (values["draft_$sessionId"].orEmpty() == text) return
        if (text.isBlank()) values.remove("draft_$sessionId") else values["draft_$sessionId"] = text
        save()
    }
    /** Chapters pinned in a chat, "messageId<tab>title" per line. */
    fun chapters(sessionId: String) = values["chapters_$sessionId"].orEmpty()
    fun setChapters(sessionId: String, text: String) {
        if (text.isBlank()) values.remove("chapters_$sessionId") else values["chapters_$sessionId"] = text
        save()
    }
    fun togglePin(id: String) { pinned = (if (id in pinnedList) pinnedList - id else listOf(id) + pinnedList).joinToString("\n") }
    val recentModelList: List<String> get() = recentModels.split('\n').filter { it.isNotBlank() }
    /** A model already in the picker's short list keeps its place: picking the second one doesn't make it first. */
    fun useModel(key: String) { if (key in recentModelList.take(4)) return; recentModels = (listOf(key) + recentModelList.filter { it != key }).take(8).joinToString("\n") }
    val hiddenModelSet: Set<String> get() = hiddenModels.split('\n').filter { it.isNotBlank() }.toSet()
    fun toggleHidden(key: String) { hiddenModels = (if (key in hiddenModelSet) hiddenModelSet - key else hiddenModelSet + key).joinToString("\n") }
    fun addProject(dir: String) { projects = (listOf(dir) + projectList.filter { it != dir }).take(20).joinToString("\n") }
    fun removeProject(dir: String) { projects = projectList.filter { it != dir }.joinToString("\n") }

    companion object {
        fun parse(o: JsonObject, k: String) = o[k]?.jsonPrimitive?.contentOrNull
    }
}
