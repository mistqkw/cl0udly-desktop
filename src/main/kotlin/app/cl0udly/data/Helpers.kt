package app.cl0udly.data

import app.cl0udly.Graph
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonObject
import java.io.File

/**
 * Helpers: other models the agent may hand work to (OpenCode's task tool and subagents).
 * The user picks which models may help in Settings → Helpers; each one becomes a subagent
 * `helper-<model>` in the server's config. Calling one asks the user first (permission "task"),
 * unless they chose "Always allow" for that model.
 *
 * The working rules (brief replies, check every step, long output cut to a file, the loop guard)
 * live in an OpenCode plugin, [PLUGIN], with its settings in cl0udly-brain.json next to it.
 */
object Helpers {
    const val PLUGIN = "cl0udly-brain.js"

    private val prefs get() = Graph.prefs

    /** A helper just added: its cloud flies into the row above the field once. */
    var justAdded by androidx.compose.runtime.mutableStateOf<String?>(null)

    /** The subagent name: helper-<its own name, or the model id>, only letters, digits and dashes. */
    fun nameOf(p: Pick) = "helper-" + (meta(p.key).first.ifBlank { p.model.id }).lowercase().replace(Regex("[^\\p{L}\\p{N}]+"), "-").trim('-').take(40).ifBlank { "helper" }

    // ---------- the orchestra ----------

    /** A player that is there from the start, on the chat's own model; [edits] false means it reads and checks. */
    class Ready(val agent: String, val name: String, val role: String, val edits: Boolean)

    val READY = listOf(
        Ready("helper-scout", "Scout", "Reads the code and the web, finds what matters and reports it", false),
        Ready("helper-builder", "Builder", "Makes the change: writes and edits the files", true),
        Ready("helper-checker", "Checker", "Checks the work, runs it and the tests, lists what is wrong", false),
    )

    /** The ready players that are on: a helper the user named the same way takes the place of ours. */
    fun ready(): List<Ready> = if (!prefs.orchestra) emptyList() else chosen().map(::nameOf).toSet().let { own -> READY.filter { it.agent !in own } }

    /** How to conduct: what waits for what, who may touch which file, and a check at the end. The phone says the same (Team.CONDUCT). */
    private const val CONDUCT = "## How to conduct\nYou conduct an orchestra: you split the task, your helpers play their parts through the task tool, and you combine the results.\n" + // i18n-ignore
        "1. A small task you do yourself, without helpers.\n" + // i18n-ignore
        "2. Otherwise write your plan with todowrite first: the parts, who takes each one, and which part waits for which.\n" + // i18n-ignore
        "3. Start all parts that don't wait for anything together: several task calls in one message. Start the next ones when their results are in, and put those results into the brief.\n" + // i18n-ignore
        "4. Two helpers never change the same file at the same time.\n" + // i18n-ignore
        "5. When something was built, have it checked: by a helper whose role is checking, else by yourself. Send what is wrong back once with the exact problem, then finish it yourself.\n" + // i18n-ignore
        "6. You put it together and answer the user. Give each task call a short plain description: the user sees it on the screen." // i18n-ignore

    // ---------- names and roles: a helper can be "Reviewer: checks the change and runs the tests" ----------

    private fun metaJson(): JsonObject = runCatching { kotlinx.serialization.json.Json.parseToJsonElement(prefs.helperMeta) as JsonObject }.getOrDefault(JsonObject(emptyMap()))

    /** A helper's own name and role (both may be blank: then it's just the model). */
    fun meta(key: String): Pair<String, String> = (metaJson()[key] as? JsonObject).let { o ->
        (o?.get("name")?.jsonPrimitive?.contentOrNull ?: "") to (o?.get("role")?.jsonPrimitive?.contentOrNull ?: "")
    }

    fun setMeta(key: String, name: String, role: String) {
        prefs.helperMeta = JsonObject(metaJson() + (key to buildJsonObject { put("name", name); put("role", role) })).toString()
    }

    /** Models that are or were helpers: the on ones first, then the ones switched off but still named. */
    fun known(): List<Pick> = (prefs.helperModelList + metaJson().keys).distinct().mapNotNull { k -> Graph.hub.picks.firstOrNull { it.key == k } }

    // ---------- the team file: the agent changes its helpers itself ----------

    val teamFile get() = File(Paths.opencodeConfig, "cl0udly-team.json")

    private fun teamText(): String = kotlinx.serialization.json.Json { prettyPrint = true }.encodeToString(JsonObject.serializer(), buildJsonObject {
        put("max", prefs.helperParallel.toIntOrNull() ?: 3)
        put("thinking", prefs.teamThinking)
        put("members", buildJsonArray {
            known().forEach { p ->
                val (n, r) = meta(p.key)
                add(buildJsonObject { put("name", n.ifBlank { p.label }); put("role", r); put("model", p.key); put("on", p.key in prefs.helperModelList) })
            }
        })
    })

    /** The agent edited the file since cl0udly wrote it: take its lineup. True when something changed. */
    fun readTeam(): Boolean {
        val text = runCatching { teamFile.readText() }.getOrNull() ?: return false
        if (text == prefs.teamFileLast) return false
        return runCatching {
            val o = kotlinx.serialization.json.Json.parseToJsonElement(text) as JsonObject
            o["max"]?.jsonPrimitive?.contentOrNull?.toIntOrNull()?.let { prefs.helperParallel = it.coerceIn(1, 5).toString() }
            o["thinking"]?.jsonPrimitive?.contentOrNull?.let { v -> if (Levels.FOR_PLAYERS.any { it.first == v }) prefs.teamThinking = v }
            val on = ArrayList<String>()
            (o["members"] as? kotlinx.serialization.json.JsonArray)?.forEach { e ->
                val m = e as? JsonObject ?: return@forEach
                val key = m["model"]?.jsonPrimitive?.contentOrNull ?: return@forEach
                if (Graph.hub.picks.none { it.key == key }) return@forEach
                setMeta(key, m["name"]?.jsonPrimitive?.contentOrNull.orEmpty().trim(), m["role"]?.jsonPrimitive?.contentOrNull.orEmpty().trim())
                if (m["on"]?.jsonPrimitive?.contentOrNull != "false") on += key
            }
            prefs.helperModels = on.joinToString("\n")
            prefs.teamFileLast = text
            true
        }.getOrDefault(false)
    }

    private fun writeTeam() {
        val text = teamText()
        if (text == prefs.teamFileLast && teamFile.exists()) return
        runCatching { teamFile.parentFile.mkdirs(); teamFile.writeText(text); prefs.teamFileLast = text }
    }

    /** Before a message: if the agent changed its team, apply it. */
    suspend fun pull() { if (readTeam()) sync() }

    /** Picks the user allowed as helpers, in their order. */
    fun chosen(): List<Pick> = prefs.helperModelList.mapNotNull { k -> Graph.hub.picks.firstOrNull { it.key == k } }

    /** Helper name → its model, for the clouds and the permission card. */
    fun pickFor(agent: String?): Pick? = agent?.let { a -> Graph.hub.picks.firstOrNull { nameOf(it) == a } }

    fun label(agent: String?): String = when (agent) {
        null, "" -> "Helper"
        "general" -> "General helper"
        "explore" -> "Explorer"
        else -> READY.firstOrNull { prefs.orchestra && it.agent == agent }?.takeIf { pickFor(agent) == null }?.let { I18n.t(it.name) } ?: pickFor(agent)?.let { p -> meta(p.key).first.ifBlank { p.label } } ?: agent.removePrefix("helper-")
    }

    /** Who a helper is, in one line: people saw "Explorer" over a cloud and asked who that was. */
    fun role(agent: String?): String = when (agent) {
        "explore" -> "OpenCode's own helper: the main agent sends it to search the code and read files, then it reports back"
        "general" -> "OpenCode's own helper: the main agent hands it a part of the task"
        else -> READY.firstOrNull { it.agent == agent }?.takeIf { pickFor(agent) == null }?.role ?: if (pickFor(agent) != null) "A helper you chose in Settings" else "A helper the main agent started for part of the task"
    }

    /** What a model costs the user: free, part of a subscription, or the price per million tokens. */
    fun cost(p: Pick): String {
        val c = p.model.cost
        val inp = c?.get("input")?.jsonPrimitive?.doubleOrNull ?: 0.0
        val out = c?.get("output")?.jsonPrimitive?.doubleOrNull ?: 0.0
        val subs = prefs.limitProviders.split(',').map { it.trim() }.filter { it.isNotBlank() }
        return when {
            // without a key Pollinations now refuses anything over 16,000 characters, less than OpenCode's own prompt
            p.provider.id == FreeModels.POLLINATIONS_ID -> "needs a Pollinations key"
            p.model.id.endsWith("-free") -> "free"
            p.provider.id in subs -> "subscription: ${p.provider.name}"
            p.provider.id == "github-copilot" || p.provider.id == "copilot-chat" -> "subscription: GitHub Copilot"
            inp == 0.0 && out == 0.0 -> "free"
            else -> "paid: \$${fmt(inp)} in, \$${fmt(out)} out per 1M tokens"
        }
    }

    private fun fmt(d: Double) = if (d >= 10) String.format(java.util.Locale.US, "%.0f", d) else String.format(java.util.Locale.US, "%.2f", d).trimEnd('0').trimEnd('.')

    /** How much of the subscription is left, as the agent sees it. */
    private fun budget(): String? {
        val s = Graph.usage.snapshot.value
        val w = listOf(s.fiveHour, s.week, s.month).filter { it.limit > 0 }
        if (w.isEmpty()) return null
        return "Subscription spent so far (${if (w.all { it.official }) "from opencode.ai" else "counted by cl0udly"}): " + w.joinToString("; ") { // i18n-ignore
            if (it.official) "${it.label} ${it.percent.toInt()}%"
            else "${it.label} \$${String.format(java.util.Locale.US, "%.2f", it.used)} of \$${String.format(java.util.Locale.US, "%.0f", it.limit)}"
        } +
            ". When a window is nearly used up, prefer free helpers."
    }

    /**
     * Where the agent is: on the phone it knows from the phone tools; here it is told it runs on the
     * user's own computer, with what that allows, so it doesn't act like it's in a sandbox.
     */
    private fun place(): String {
        val home = System.getProperty("user.home")
        val de = System.getenv("XDG_CURRENT_DESKTOP").orEmpty().ifBlank { System.getenv("DESKTOP_SESSION").orEmpty() }
        val os = when {
            Os.isWindows -> System.getProperty("os.name")
            Os.isMac -> "macOS " + System.getProperty("os.version")
            else -> runCatching { File("/etc/os-release").readLines().firstOrNull { it.startsWith("PRETTY_NAME=") }?.substringAfter('=')?.trim('"') }.getOrNull() ?: "Linux" // i18n-ignore
        }
        val tools = when {
            Os.isWindows -> "Use normal Windows tools in PowerShell (Start-Process opens a file or link for the user). " // i18n-ignore
            Os.isMac -> "Use normal macOS tools (open opens a file or link for the user, osascript -e 'display notification \"…\"' shows a notification). " // i18n-ignore
            else -> "Use normal Linux tools (xdg-open opens a file or link for the user, notify-send shows a notification). " // i18n-ignore
        }
        return "## Where you are\nYou run in cl0udly for desktop, on the user's own computer: $os" + (if (de.isNotBlank()) ", desktop $de" else "") + // i18n-ignore
            ", user ${System.getProperty("user.name")}, home $home. It is not a sandbox and not a phone: commands run for real on this machine, " + // i18n-ignore
            "files you write stay on it, the user sees your work in the app's panels (files, terminal, browser). " +
            tools +
            "Ask before anything that touches the system itself (sudo, packages, services, deleting outside the project).\n" +
            "You can manage your helper subagents yourself: edit ${teamFile.absolutePath} (members: name, role, model \"provider/model\", on true|false; max; thinking \"\"|low|medium|high|max: how deep the helpers think, empty lets each model decide). " +
            "Add, rename, switch off or change a helper's model there; it applies from the next message. Tell the user what you changed."
    }

    /** cl0udly-brain.json for the plugin: rules on or off, the cut length, helpers with their prices. */
    fun writeSettings(configDir: File = Paths.opencodeConfig) {
        runCatching {
            configDir.mkdirs()
            val json = buildJsonObject {
                put("style", prefs.brainStyle)
                put("pruneChars", prefs.brainPrune.toIntOrNull() ?: 8000)
                put("commandMinutes", prefs.commandMinutes.toIntOrNull() ?: 10)
                put("pictures", prefs.pictures)
                put("parallel", prefs.helperParallel.toIntOrNull() ?: 3)
                budget()?.let { put("budget", it) }
                put("extra", place() + if (prefs.orchestra) "\n\n$CONDUCT" else "")
                put("freely", prefs.helperFreely)
                put("helpers", buildJsonArray {
                    ready().forEach { r -> add(buildJsonObject { put("name", r.agent); put("label", "${r.name}: ${r.role}" + if (r.edits) "" else " (doesn't edit files)"); put("cost", "the chat's own model") }) } // i18n-ignore
                    chosen().forEach { p ->
                        val (n, r) = meta(p.key)
                        add(buildJsonObject { put("name", nameOf(p)); put("label", (if (n.isNotBlank()) "$n${if (r.isNotBlank()) " ($r)" else ""}, on " else "") + "${p.label} by ${p.provider.name}"); put("cost", cost(p)) })
                    }
                })
            }
            File(configDir, "cl0udly-brain.json").writeText(json.toString())
        }
    }

    /** Puts the plugin into our server's config; it is read when the server starts. */
    fun installPlugin(configDir: File = Paths.opencodeConfig) {
        runCatching {
            val dir = File(configDir, "plugin").apply { mkdirs() }
            val text = Helpers::class.java.getResourceAsStream("/brain/$PLUGIN")!!.use { it.readBytes() }
            val f = File(dir, PLUGIN)
            if (!f.exists() || !f.readBytes().contentEquals(text)) f.writeBytes(text)
        }
        writeSettings(configDir)
    }

    /**
     * What the server would otherwise fetch from npm before it loads any plugin: OpenCode puts "@opencode-ai/plugin"
     * (30 MB) into its config folder and every first request waits for it, for good where npm is closed. Our plugin
     * doesn't use that package, so the folder is marked as already set up. A plugin or tool of the user's own that
     * does import it gets the real one. Runs before each start of the server; the same as on the phone (Brain.kt).
     */
    fun skipNpm(dir: File = Paths.opencodeConfig) {
        runCatching {
            val real = File(dir, "node_modules/$NPM/package.json").isFile
            val lock = File(dir, "package-lock.json")
            val needed = listOf("plugin", "plugins", "tool", "tools").flatMap { File(dir, it).listFiles().orEmpty().toList() }
                .any { it.isFile && it.name != PLUGIN && it.length() < 2_000_000 && it.readText().contains(NPM) }
            if (needed) {
                // our mark goes, so the server installs the package
                if (!real && lock.isFile && lock.readText().contains(MARK)) { lock.delete(); File(dir, "node_modules/$NPM").delete() }
                return
            }
            fun JsonObject.o(k: String) = this[k] as? JsonObject
            fun deps(f: File, at: (JsonObject) -> JsonObject?) = runCatching { (app.cl0udly.api.OcJson.parseToJsonElement(f.readText()) as? JsonObject)?.let(at)?.o("dependencies")?.keys }.getOrNull().orEmpty()
            // packages of the user's own: that is npm's job
            if ((deps(File(dir, "package.json")) { it } - NPM).isNotEmpty()) return
            // the package itself, fetched by an earlier version for nothing: 30 MB in two thousand files
            if (real) File(dir, "node_modules").deleteRecursively()
            else if (NPM in deps(lock) { it.o("packages")?.o("") } && File(dir, "node_modules").isDirectory) return
            File(dir, "node_modules/$NPM").mkdirs()
            File(dir, "package.json").let { if (!it.isFile) it.writeText("""{"dependencies":{"$NPM":"*"}}""") }
            lock.writeText("""{"name":"$MARK","lockfileVersion":3,"requires":true,"packages":{"":{"dependencies":{"$NPM":"*"}}}}""")
        }
    }

    private const val NPM = "@opencode-ai/plugin"
    private const val MARK = "cl0udly-no-npm"

    /**
     * The model and how deep it thinks. OpenCode takes an agent's level only together with its own model, so a player on
     * the chat's model gets that model by name. Auto writes an empty level: the config is merged, an old one would stay.
     */
    private fun kotlinx.serialization.json.JsonObjectBuilder.mind(key: String?) {
        val want = prefs.teamThinking
        if (want.isNotBlank()) prefs.teamPinned = true
        val model = key ?: "${prefs.providerId}/${prefs.modelId}".takeIf { prefs.teamPinned && prefs.modelId.isNotBlank() }
        if (model != null) put("model", model)
        if (!prefs.teamPinned || model == null) return
        put("variant", if (want.isBlank()) "" else Levels.nearest(Levels.ordered(Graph.hub.picks.firstOrNull { it.key == model }?.model), want))
    }

    /**
     * Brings the server's subagents in line with the chosen helpers: one `helper-…` per model,
     * the ones no longer chosen turned off, and "task" asking first except for always-allowed ones.
     * Applied with PATCH /global/config, which takes effect at once.
     */
    suspend fun sync() {
        val picks = chosen()
        val ready = ready()
        val names = picks.map(::nameOf).toSet() + ready.map { it.agent }
        val old = prefs.helperAppliedList.toSet()
        val patch = buildJsonObject {
            putJsonObject("agent") {
                picks.forEach { p ->
                    putJsonObject(nameOf(p)) {
                        put("mode", "subagent")
                        mind(p.key)
                        put("disable", false)
                        val (n, r) = meta(p.key)
                        put("description", (if (n.isNotBlank()) "$n${if (r.isNotBlank()) ": $r" else ""}. " else "") + "${p.label} by ${p.provider.name} (${cost(p)}). Give it a complete, self-contained task.") // i18n-ignore
                        if (r.isNotBlank()) put("prompt", "You are ${n.ifBlank { "a helper" }}, a member of a small team led by the main agent. Your role: $r. Do only the part you were given and finish with a short report of what you did and found.") // i18n-ignore
                    }
                }
                ready.forEach { r ->
                    putJsonObject(r.agent) {
                        put("mode", "subagent")
                        mind(null)
                        put("disable", false)
                        put("description", "${r.name}: ${r.role}. Give it a complete, self-contained task.") // i18n-ignore
                        put("prompt", "You are ${r.name}, a member of a small team led by the main agent. Your role: ${r.role}. Do only the part you were given and finish with a short report of what you did and found." + // i18n-ignore
                            if (r.edits) "" else " You read and check; you don't change files, not through commands either. Say what should change and where.") // i18n-ignore
                        if (!r.edits) putJsonObject("permission") { put("edit", "deny") }
                    }
                }
                (old - names).forEach { n -> putJsonObject(n) { put("disable", true) } }
            }
            putJsonObject("permission") {
                // memory and the plugin's full-output files live outside the projects: reading them needs no OK
                putJsonObject("external_directory") {
                    put(Paths.memory.absolutePath + "/**", "allow")
                    put("/tmp/cl0udly-spill/**", "allow")
                    put(File(System.getProperty("java.io.tmpdir"), "cl0udly-spill").absolutePath + "/**", "allow")
                }
                putJsonObject("task") {
                    put("*", if (prefs.helperFreely) "allow" else "ask")
                    ready.forEach { put(it.agent, "allow") }
                    picks.forEach { p -> put(nameOf(p), if (prefs.helperFreely || p.key in prefs.helperAlwaysSet) "allow" else "ask") }
                }
            }
        }
        // a reload ends the replies running in the other chats: it waits for them
        if (Graph.api.patchWhenQuiet(patch)) prefs.helperApplied = names.joinToString("\n") else Graph.hub.toasts.tryEmit("Could not update helpers")
        writeTeam()
        writeSettings()
    }

    /** "Always allow" from the permission card: this model helps without asking from now on. */
    suspend fun alwaysAllow(agent: String) {
        val p = pickFor(agent) ?: return
        prefs.helperAlways = (prefs.helperAlwaysSet + p.key).joinToString("\n")
        sync()
    }

    /** The model's own name in a part's metadata, for helpers started before the list loaded. */
    fun modelOf(meta: JsonObject?): String? = (meta?.get("model") as? JsonObject)?.get("modelID")?.jsonPrimitive?.contentOrNull
}
