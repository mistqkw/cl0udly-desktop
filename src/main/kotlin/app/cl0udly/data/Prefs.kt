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
val SIDEBAR_ROWS = listOf("search", "projects", "memory", "customize")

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
    }

    private fun save() {
        runCatching {
            file.parentFile.mkdirs()
            val tmp = File(file.parentFile, file.name + ".tmp")
            tmp.writeText(OcJson.encodeToString(JsonObject.serializer(), JsonObject(values.toMap().mapValues { JsonPrimitive(it.value) })))
            tmp.renameTo(file)
        }
    }

    private fun str(default: String) = object : ReadWriteProperty<Any?, String> {
        override fun getValue(thisRef: Any?, property: KProperty<*>) = values[property.name] ?: default
        override fun setValue(thisRef: Any?, property: KProperty<*>, value: String) {
            if (values[property.name] == value) return
            values[property.name] = value; save()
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
    var voiceLang by str("ru")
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
    var remoteUrl by str("")
    var remotePassword by str("")

    // you
    var name by str(System.getProperty("user.name").replaceFirstChar { it.uppercase() })

    // look
    /** Chosen for everyone: the switch is gone and an old stored value is no longer read. */
    val edition: String get() = "cloud"
    /** cl0udly's design: "new" (paper, almost) or "classic" (night sky with pixel clouds). */
    /** Chosen for everyone: the switch is gone and an old stored value is no longer read. */
    val cloudStyle: String get() = "new"
    var replyCards by flag(true)   // a reply split into cards at its headings, like in Claude
    var colorMode by str("system")
    /** Dark theme on pure black, for OLED screens. */
    /** Chosen for everyone: the switch is gone and an old stored value is no longer read. */
    val amoled: Boolean get() = false
    /** "" keeps the look's own accent, else #RRGGBB. */
    /** Chosen for everyone: the switch is gone and an old stored value is no longer read. */
    val accentColor: String get() = ""
    /** Replies: "" the look's font, or sans | serif | mono. */
    /** Chosen for everyone: the switch is gone and an old stored value is no longer read. */
    val replyFont: String get() = ""
    /** Line spacing of replies: "" normal, tight or loose. */
    /** Chosen for everyone: the switch is gone and an old stored value is no longer read. */
    val lineSpacing: String get() = ""
    /** Space between messages: "" normal, compact or roomy. */
    /** Chosen for everyone: the switch is gone and an old stored value is no longer read. */
    val chatDensity: String get() = ""
    /** A picture behind the chat (a copy in cl0udly's folder), and how much the background color covers it, 0–90. */
    /** Chosen for everyone: the switch is gone and an old stored value is no longer read. */
    val chatBackground: String get() = ""
    /** Chosen for everyone: the switch is gone and an old stored value is no longer read. */
    val chatBgDim: String get() = "70"
    /** Quick replies above the input, one per line. */
    var quickPhrases by str("Continue\nExplain simpler\nFix it") // i18n-ignore
    /** Chosen for everyone: the switch is gone and an old stored value is no longer read. */
    val quickOn: Boolean get() = false
    /** Chosen for everyone: the switch is gone and an old stored value is no longer read. */
    val textSize: String get() = "default"
    /** Snow, frost and the New Year countdown, 1 December to 15 January. */
    /** Chosen for everyone: the switch is gone and an old stored value is no longer read. */
    val winter: Boolean get() = true
    // each part of it on its own (Settings → Look → Winter)
    /** Chosen for everyone: the switch is gone and an old stored value is no longer read. */
    val winterIcons: Boolean get() = true
    /** Chosen for everyone: the switch is gone and an old stored value is no longer read. */
    val winterFrost: Boolean get() = true
    /** Chosen for everyone: the switch is gone and an old stored value is no longer read. */
    val winterSnowfall: Boolean get() = true
    /** Chosen for everyone: the switch is gone and an old stored value is no longer read. */
    val winterCountdown: Boolean get() = true
    var sidebarOpen by flag(true)

    // Layout (Settings → Layout): the pieces taken from the new Claude app, each one on, off or changed, as on the phone
    /** Chosen for everyone: the switch is gone and an old stored value is no longer read. */
    val tabBar: Boolean get() = false
    /** Chosen for everyone: the switch is gone and an old stored value is no longer read. */
    val tabs: String get() = "chats,projects,code,search"
    /** Chosen for everyone: the switch is gone and an old stored value is no longer read. */
    val listGroup: String get() = "day"
    /** Chosen for everyone: the switch is gone and an old stored value is no longer read. */
    val plusStyle: String get() = "popover"
    /** Chosen for everyone: the switch is gone and an old stored value is no longer read. */
    val replyFiles: Boolean get() = true
    /** Chosen for everyone: the switch is gone and an old stored value is no longer read. */
    val composerChips: Boolean get() = true
    /** Chosen for everyone: the switch is gone and an old stored value is no longer read. */
    val micHold: Boolean get() = true
    /** Chosen for everyone: the switch is gone and an old stored value is no longer read. */
    val searchProjects: Boolean get() = true
    /** Chosen for everyone: the switch is gone and an old stored value is no longer read. */
    val wrapLines: Boolean get() = false
    /** Chosen for everyone: the switch is gone and an old stored value is no longer read. */
    val diffSigns: Boolean get() = true
    /** Chosen for everyone: the switch is gone and an old stored value is no longer read. */
    val codeSize: String get() = "12"

    // chat
    /** chat | code: the switch in the title bar, like Claude desktop. */
    var mode by str("chat")
    var providerId by str("")
    var modelId by str("")
    var variant by str("")
    /** Each chat remembers its model (ChatModels); off: one model for all chats. */
    /** Chosen for everyone: the switch is gone and an old stored value is no longer read. */
    val modelPerChat: Boolean get() = true
    /** Chosen for everyone: the switch is gone and an old stored value is no longer read. */
    val autoContinue: Boolean get() = true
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
    /** Chosen for everyone: the switch is gone and an old stored value is no longer read. */
    val megaTime: String get() = "30"
    /** Chosen for everyone: the switch is gone and an old stored value is no longer read. */
    val megaSites: String get() = "40"
    /** Chosen for everyone: the switch is gone and an old stored value is no longer read. */
    val megaTokens: String get() = "400"
    /** Chosen for everyone: the switch is gone and an old stored value is no longer read. */
    val megaParallel: String get() = "3"
    var megaActions by str("read")       // read | download | code
    var megaAskLinks by flag(true)
    /** Chosen for everyone: the switch is gone and an old stored value is no longer read. */
    val megaBlock: String get() = ""
    /** Chosen for everyone: the switch is gone and an old stored value is no longer read. */
    val megaPrefer: String get() = ""
    /** Chosen for everyone: the switch is gone and an old stored value is no longer read. */
    val megaReport: String get() = "detailed"
    /** Chosen for everyone: the switch is gone and an old stored value is no longer read. */
    val megaSaveFile: Boolean get() = false
    /** Chosen for everyone: the switch is gone and an old stored value is no longer read. */
    val megaSaveMemory: Boolean get() = false
    /** Chosen for everyone: the switch is gone and an old stored value is no longer read. */
    val megaAnim: String get() = "full"
    /** Chosen for everyone: the switch is gone and an old stored value is no longer read. */
    val megaNotify: Boolean get() = true
    var megaConsent by flag(false)       // the risk notice was accepted
    var megaIds by str("")               // chats that ran one: id@start,…

    // the mascot
    /** Chosen for everyone: the switch is gone and an old stored value is no longer read. */
    val mascotSleepy: Boolean get() = true
    /** Chosen for everyone: the switch is gone and an old stored value is no longer read. */
    val mascotMorning: Boolean get() = true
    /** Chosen for everyone: the switch is gone and an old stored value is no longer read. */
    val mascotSeasonal: Boolean get() = true
    /** Chosen for everyone: the switch is gone and an old stored value is no longer read. */
    val mascotBattery: Boolean get() = true
    /** Chosen for everyone: the switch is gone and an old stored value is no longer read. */
    val mascotFollow: Boolean get() = true
    /** Chosen for everyone: the switch is gone and an old stored value is no longer read. */
    val mascotOutfit: String get() = "auto"
    var lastMorning by str("")
    var petCount by str("0")
    var introSeen by flag(false)

    /** Pinned session ids, newest first. */
    var pinned by str("")
    /** Every sidebar row is shown: the switches are gone and an old stored value is no longer read. */
    @Suppress("UNUSED_PARAMETER") fun sidebarShows(key: String) = true
    /** The order of the sidebar's top rows (as the phone's side menu); keys it doesn't know yet go at the end. */
    /** Chosen for everyone: the switch is gone and an old stored value is no longer read. */
    val sidebarOrder: String get() = "search,projects,memory,customize"
    val sidebarRows get() = (sidebarOrder.split(',').filter { it in SIDEBAR_ROWS } + SIDEBAR_ROWS).distinct()
    /** Recently picked models ("provider/model"), the top four get number keys in the picker. */
    var recentModels by str("")
    /** Models hidden from the picker (OpenCode desktop: Settings → Models toggles). */
    var hiddenModels by str("")
    /** manual: ask before tools; auto: allow everything, like Claude's Auto. */
    var permMode by str("manual")
    /** normal | thinking | verbose: how much of the agent's work the transcript shows. */
    /** Chosen for everyone: the switch is gone and an old stored value is no longer read. */
    val transcriptView: String get() = "normal"
    /** Chosen for everyone: the switch is gone and an old stored value is no longer read. */
    val transcriptWidth: String get() = "narrow"
    var motion by str("system")
    var userAbout by str("")

    // notifications and the desktop
    var notifyDone by flag(true)
    /** Chosen for everyone: the switch is gone and an old stored value is no longer read. */
    val notifyPermission: Boolean get() = notifyDone
    /** Chosen for everyone: the switch is gone and an old stored value is no longer read. */
    val notifyErrors: Boolean get() = notifyDone
    /** Chosen for everyone: the switch is gone and an old stored value is no longer read. */
    val keepAwake: Boolean get() = true
    var runOnStartup by flag(false)
    /** Chosen for everyone: the switch is gone and an old stored value is no longer read. */
    val autoOpenFiles: Boolean get() = true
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

    // helpers and working rules (Settings → Helpers)
    /** Models allowed to help, "provider/model" per line. */
    var helperModels by str("")
    /** Of those, the ones that help without asking first. */
    var helperAlways by str("")
    /** Subagent names last written to the server's config, to turn off the ones dropped since. */
    var helperApplied by str("")
    var helperParallel by str("3")
    /** Helpers' own names and roles: {"provider/model": {"name", "role"}}. */
    var helperMeta by str("{}")
    /** The team file as cl0udly last wrote it: a different text means the agent changed it. */
    var teamFileLast by str("")
    /** Brief replies and a check of every step, from the cl0udly-brain plugin. */
    /** Chosen for everyone: the switch is gone and an old stored value is no longer read. */
    val brainStyle: Boolean get() = true
    /** Tool output longer than this many characters is cut to its head and tail; 0 keeps it whole. */
    /** Chosen for everyone: the switch is gone and an old stored value is no longer read. */
    val brainPrune: String get() = "8000"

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
