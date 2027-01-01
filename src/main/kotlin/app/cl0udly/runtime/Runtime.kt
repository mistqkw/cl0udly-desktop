package app.cl0udly.runtime

import app.cl0udly.Graph
import app.cl0udly.data.Paths
import app.cl0udly.data.Prefs
import app.cl0udly.data.Vault
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.swing.Swing
import okhttp3.Request
import java.io.File
import java.security.MessageDigest
import java.security.SecureRandom

sealed interface RuntimeState {
    data object Idle : RuntimeState
    /** Downloading OpenCode: share 0..1, or -1 when the size is unknown. */
    data class Installing(val share: Float, val note: String) : RuntimeState
    data object Starting : RuntimeState
    data class Running(val version: String) : RuntimeState
    data class Failed(val reason: String) : RuntimeState
}

/**
 * Our own `opencode serve` on 127.0.0.1, like the phone app, only without proot: the official
 * Linux build is downloaded into ~/.local/share/cl0udly/opencode/bin and kept on the 1.x line the
 * client is written for (OpenCode 2 has a different API). [OcUpdater] brings newer 1.x builds in;
 * the one before stays in prev/ to go back to.
 */
class RuntimeController(private val prefs: Prefs, private val scope: CoroutineScope) {
    companion object {
        const val OC_VERSION = "1.19.4"
        const val OC_SHA = "849bd6b3d959a1d2ef200ed1634a51c79a45ca236aa26665d75debd694805cce"
        fun ocUrl(v: String) = "https://github.com/anomalyco/opencode/releases/download/v$v/${app.cl0udly.data.Os.ocAsset}"
    }

    val state = MutableStateFlow<RuntimeState>(RuntimeState.Idle)
    private val home = File(Paths.data, "opencode")
    private val bin = File(home, "bin/" + app.cl0udly.data.Os.ocExe)
    private val log = File(home, "serve.log")
    private var process: Process? = null
    private var watch: Job? = null
    @Volatile private var stopping = false

    val logFile: File get() = log
    val installed get() = bin.canExecute()
    /** The version in bin/, and the one kept in prev/ (null when there is none). */
    val version get() = runCatching { File(home, "bin/VERSION").readText().trim() }.getOrNull()?.ifBlank { null } ?: OC_VERSION // i18n-ignore
    val previous get() = File(home, "prev/" + app.cl0udly.data.Os.ocExe).takeIf { it.canExecute() }?.let { runCatching { File(home, "prev/VERSION").readText().trim() }.getOrNull() ?: OC_VERSION } // i18n-ignore
    val folder: File get() = home

    /** What the app repaired by itself, in the same log as the server's own lines. */
    private fun note(s: String) { runCatching { log.appendText(s + "\n") } }
    private val medic = Medic(Paths.opencodeConfig, File(home, "data/opencode"), File(home, "settings-that-work"), ::File, ::note)
    @Volatile private var healedAt = 0L
    /** The server goes down because the app wants it to (a repair): it starts again at once. */
    @Volatile private var planned = false
    private val healing = kotlinx.coroutines.sync.Mutex()

    fun settingsWork() = medic.works(now = true)

    private fun tell(cure: Medic.Cure) {
        Graph.hub.toasts.tryEmit(app.cl0udly.data.I18n.t(when (cure) {
            Medic.Cure.Settings -> "OpenCode's settings had a mistake. It's fixed, the server starts again"
            Medic.Cure.Helper -> "A helper's file was broken. It's set aside, the server starts again"
            Medic.Cure.Database -> "The chat database was damaged. The server starts with a new one, the old one is kept"
            Medic.Cure.Space -> "The disk is full. Download caches are cleared, the server starts again"
            Medic.Cure.None -> return
        }))
    }

    /**
     * The server runs but answers every request with "the settings are wrong" ([body]). Takes the mistake out and
     * restarts it, since it remembers the bad settings until then. [asked]: when the failed request went out; one
     * from before the last repair complains about what is already fixed. True when it is worth asking again.
     */
    suspend fun heal(body: String, asked: Long): Boolean = withContext(Dispatchers.IO + kotlinx.coroutines.NonCancellable) {
        healing.lock()
        try {
            if (asked < healedAt) return@withContext true
            val p = process ?: return@withContext false
            // a reply that still runs is not cut off for this
            if (Graph.hub.statuses.isNotEmpty()) return@withContext false
            val cure = medic.answer(body)
            if (cure == Medic.Cure.None) return@withContext false
            tell(cure)
            planned = true
            state.value = RuntimeState.Starting
            p.destroy(); if (!p.waitFor(4, java.util.concurrent.TimeUnit.SECONDS)) p.destroyForcibly()
            healedAt = System.currentTimeMillis()
            withTimeoutOrNull(120_000) { state.first { it is RuntimeState.Running } } != null
        } finally { healing.unlock() }
    }

    /** An empty file here asks the app to have the server reread its settings (the fix-and-extend skill). */
    private val reload = File(Paths.data, "reload")

    /** What the server wrote to its log since [from] bytes (the start; a log that grew too big begins anew). */
    private fun said(from: Long): String = runCatching {
        java.io.RandomAccessFile(log, "r").use { f ->
            f.seek(if (f.length() >= from) from else 0)
            ByteArray(minOf(f.length() - f.filePointer, 64_000).toInt()).also { f.readFully(it) }.decodeToString()
        }
    }.getOrDefault("")

    /** While the server is on its way up a request can only get lost: waits for it, two minutes at most. */
    suspend fun whenUp() {
        // the app has just opened and the server is about to be started
        if (state.value is RuntimeState.Idle && !stopping) withTimeoutOrNull(3_000) { state.first { it !is RuntimeState.Idle } }
        if (state.value is RuntimeState.Starting) withTimeoutOrNull(120_000) { state.first { it !is RuntimeState.Starting } }
    }

    private suspend fun listen() {
        while (true) {
            delay(3_000)
            if (!reload.isFile || Graph.api.busy) continue
            reload.delete()
            note("Reading the settings again") // i18n-ignore
            runCatching { Graph.api.disposeAll() }
            runCatching { Graph.api.config() }
            runCatching { Graph.hub.loadModels() }
        }
    }

    fun start() {
        if (watch?.isActive == true) return
        stopping = false
        watch = scope.launch(Dispatchers.IO) {
            if (prefs.serverPassword.isBlank()) prefs.serverPassword = newPassword()
            if (!installed) try { install() } catch (e: Exception) {
                state.value = RuntimeState.Failed("Could not download OpenCode: ${e.message}"); return@launch
            }
            // sign-in, config, rules and memory come back into a fresh OpenCode folder before it starts
            Vault.restore()
            Vault.reconcileAccount()
            // one server per data folder: two OpenCodes updating one database at once broke it (desktop issue #1).
            // Another cl0udly window already runs ours: use that one instead of starting a second.
            if (!lockServer()) {
                state.value = RuntimeState.Starting
                var v: String? = null
                withTimeoutOrNull(60_000) { while (v == null) { v = runCatching { Graph.api.healthVersionOrThrow() }.getOrNull(); if (v == null) delay(500) } }
                state.value = if (v != null) RuntimeState.Running(v!!) else RuntimeState.Failed("Another cl0udly runs the server, but it doesn't answer. Close the other window and restart.")
                return@launch
            }
            var pause = 1000L
            var fails = 0
            while (isActive && !stopping) {
                state.value = RuntimeState.Starting
                medic.starting()
                val from = log.length()
                val p = try { spawn() } catch (e: Exception) { state.value = RuntimeState.Failed(e.message ?: "Could not start"); return@launch }
                process = p
                val version = waitReady(p, from)
                if (version != null) { 
                    state.value = RuntimeState.Running(version); pause = 1000L; fails = 0
                    // asked once: when it can read its settings they are kept, when it can't, the request itself heals them
                    scope.launch(Dispatchers.IO) { runCatching { Graph.api.config() }.onSuccess { medic.works() } }
                    // the server is up: keep a fresh copy of the sign-in, config, rules and memory
                    Vault.save()
                } else fails++
                val ears = scope.launch(Dispatchers.IO) { listen() }
                runCatching { p.waitFor() }
                ears.cancel()
                process = null
                if (stopping) break
                if (planned) { planned = false; continue }
                // it said what's wrong: that is repaired, and it starts again without a pause
                if (version == null) {
                    val cure = medic.treat(said(from).lines().take(400))
                    if (cure == Medic.Cure.Space) File(home, "cache").listFiles()?.forEach { it.deleteRecursively() }
                    if (cure != Medic.Cure.None) { tell(cure); fails = 0; continue }
                    // it doesn't say why: what it downloaded for itself goes (it comes back), then the program itself is checked
                    if (fails == 1) File(home, "cache/opencode").deleteRecursively()
                    if (fails == 2 && runCatching { cli("--version") }.getOrNull()?.let { it.first == 0 && Regex("\\d+\\.\\d+").containsMatchIn(it.second) } != true) {
                        note("OpenCode itself is damaged, downloading it again") // i18n-ignore
                        runCatching { install() }.onFailure { note("Medic: ${it.message}") } // i18n-ignore
                    }
                }
                // it never came up three times in a row: restarting forever only hides the reason, so stop and say it
                if (fails >= 3) { state.value = RuntimeState.Failed(failureReason()); return@launch }
                state.value = RuntimeState.Failed("The server stopped, restarting…")
                delay(pause); pause = (pause * 2).coerceAtMost(30_000)
            }
            state.value = RuntimeState.Idle
        }
    }

    fun stop() {
        stopping = true
        process?.let { p -> p.destroy(); if (!p.waitFor(3, java.util.concurrent.TimeUnit.SECONDS)) p.destroyForcibly() }
        process = null
        watch?.cancel(); watch = null
        state.value = RuntimeState.Idle
    }

    fun restart() { scope.launch { withContext(Dispatchers.IO) { stop() }; start() } }

    private var lock: java.nio.channels.FileLock? = null

    /** Holds a lock file while this app runs the server; false when another cl0udly holds it. */
    private fun lockServer(): Boolean {
        if (lock?.isValid == true) return true
        home.mkdirs()
        lock = runCatching { java.io.RandomAccessFile(File(home, "serve.lock"), "rw").channel.tryLock() }.getOrNull()
        return lock != null
    }

    private val snapshots get() = File(home, "data/opencode/snapshot")

    /** Size of OpenCode's undo history (project snapshots). */
    fun snapshotsSize(): Long = runCatching { snapshots.walkTopDown().filter { it.isFile }.sumOf { it.length() } }.getOrDefault(0L)

    /** Stops the server, deletes the undo history, starts it again. Chats stay. */
    fun clearSnapshots() {
        scope.launch {
            withContext(Dispatchers.IO) { stop(); snapshots.deleteRecursively() }
            start()
            Graph.hub.toasts.tryEmit(app.cl0udly.data.I18n.t("Undo history cleared"))
        }
    }

    private fun size(f: File): Long = runCatching { f.walkTopDown().filter { it.isFile }.sumOf { it.length() } }.getOrDefault(0L)

    /** What the server's folder holds that can go without touching chats, projects or settings. */
    data class Use(val total: Long, val snapshots: Long, val caches: Long, val previous: Long) {
        val freeable get() = caches + previous
    }

    fun measure(): Use = Use(size(home), snapshotsSize(), size(File(home, "cache")), size(File(home, "prev")))

    /** Deletes download caches and the previous OpenCode, and the undo history when [undo]; the server restarts for it. */
    suspend fun free(undo: Boolean) {
        withContext(Dispatchers.IO) {
            Vault.save()
            if (undo) stop()
            File(home, "cache").listFiles()?.forEach { it.deleteRecursively() }
            File(home, "prev").deleteRecursively()
            if (undo) snapshots.deleteRecursively()
        }
        if (undo) start()
    }

    /** What the log says about why the server wouldn't come up, in plain words. */
    private fun failureReason(): String {
        val tail = runCatching { log.readLines().takeLast(60) }.getOrDefault(emptyList())
        val text = tail.joinToString("\n")
        return when {
            text.contains("Failed query") || text.contains("database is locked") || text.contains("SQLITE") -> // i18n-ignore
                "OpenCode's database couldn't update. Settings, Server: Repair the database (a copy of the old one is kept)."
            else -> {
                val err = tail.lastOrNull { it.contains("Error", true) }?.replace(Regex("\u001B\\[[0-9;]*m"), "")?.trim()?.take(200) // i18n-ignore
                app.cl0udly.data.I18n.t("The server keeps stopping.") + " " + (err ?: app.cl0udly.data.I18n.t("See the log in Settings, Server."))
            }
        }
    }

    /**
     * The database OpenCode couldn't open or update goes aside (into broken-<time>/, nothing deleted) and the
     * server starts with a fresh one. Projects and files stay; the old chat history stays in the moved copy.
     */
    fun repairDatabase() {
        scope.launch {
            withContext(Dispatchers.IO) {
                Vault.save()
                stop()
                val dir = File(home, "data/opencode")
                val aside = File(dir, "broken-" + System.currentTimeMillis()).apply { mkdirs() }
                dir.listFiles()?.filter { it.isFile && it.name.startsWith("opencode.db") }?.forEach { it.renameTo(File(aside, it.name)) }
            }
            start()
        }
    }

    /** Runs `opencode <args>` against our server's data (import, export): exit code and output. */
    fun cli(vararg args: String): Pair<Int, String> {
        val pb = ProcessBuilder(listOf(bin.absolutePath) + args).directory(Paths.chats.also { it.mkdirs() }).redirectErrorStream(true)
        env(pb)
        val p = pb.start()
        val out = p.inputStream.bufferedReader().readText()
        if (!p.waitFor(120, java.util.concurrent.TimeUnit.SECONDS)) { p.destroyForcibly(); return -1 to "timed out" }
        return p.exitValue() to out
    }

    private fun env(pb: ProcessBuilder) {
        pb.environment()["OPENCODE_SERVER_PASSWORD"] = prefs.serverPassword
        pb.environment()["OPENCODE_DISABLE_AUTOUPDATE"] = "true"
        // no language servers fetched behind the user's back: hundreds of megabytes of storage and memory
        pb.environment()["OPENCODE_DISABLE_LSP_DOWNLOAD"] = "true"
        // two minutes by default: a long build or unpacking was cut off midway
        pb.environment()["OPENCODE_EXPERIMENTAL_BASH_DEFAULT_TIMEOUT_MS"] = "900000"
        // the past-chats skill reads old chats through the server's own API
        pb.environment()["CL0UDLY_RELOAD"] = reload.absolutePath
        pb.environment()["OPENCODE_URL"] = "http://127.0.0.1:${prefs.serverPort}"
        // its own config, keys and history: the OpenCode 2 installed on this PC keeps its files apart
        listOf("XDG_CONFIG_HOME" to "config", "XDG_DATA_HOME" to "data", "XDG_STATE_HOME" to "state", "XDG_CACHE_HOME" to "cache").forEach { (k, d) ->
            pb.environment()[k] = File(home, d).also { it.mkdirs() }.absolutePath
        }
    }

    private fun spawn(): Process {
        Paths.chats.mkdirs()
        runCatching { app.cl0udly.data.BuiltinSkills.seed(Paths.opencodeConfig) }
        app.cl0udly.data.Helpers.installPlugin()
        app.cl0udly.data.Helpers.skipNpm()
        app.cl0udly.data.Memory.ensure()
        val pb = // Remote control: the phone on the same network joins this server (the password still guards it)
        ProcessBuilder(bin.absolutePath, "serve", "--hostname", if (prefs.remoteControl) "0.0.0.0" else "127.0.0.1", "--port", prefs.serverPort)
            .directory(Paths.chats)
            .redirectErrorStream(true)
            .redirectOutput(ProcessBuilder.Redirect.appendTo(log.also { it.parentFile.mkdirs(); if (it.length() > 2_000_000) it.delete() }))
        env(pb)
        return pb.start()
    }

    /**
     * Waits as long as the server is alive. The first start on Windows can take well over half a minute (the
     * binary unpacks, the antivirus scans it); giving up after 30 s left the app on "Starting…" with the server
     * up behind it.
     */
    private suspend fun waitReady(p: Process, from: Long): String? {
        var n = 0
        // OpenCode opens its port a moment before it listens there, and a request sent into that gap is never answered:
        // nothing is asked until its log says it is ready
        while (p.isAlive && n++ < 1200 && !said(from).contains("server listening on")) delay(25)
        n = 0
        while (p.isAlive) {
            runCatching { Graph.api.healthVersionOrThrow() }.getOrNull()?.let { return it }
            delay(if (n++ < 150) 200 else 1000)
        }
        return null
    }

    private fun install() {
        // the pinned sum is for the Linux x64 build; other systems take the sum GitHub lists for their archive
        val sha = if (app.cl0udly.data.Os.ocAsset == "opencode-linux-x64.tar.gz") OC_SHA else releaseDigest(OC_VERSION, app.cl0udly.data.Os.ocAsset)
        try { download(ocUrl(OC_VERSION), sha, File(home, "bin"), "Downloading OpenCode $OC_VERSION") } catch (e: Exception) {
            // GitHub is closed or crawls in some countries: the same version from npm, checked against npm's own sum
            if (!fromNpm()) throw e
        }
        if (!bin.canExecute()) error("no opencode binary in the archive")
    }

    private fun fromNpm(): Boolean {
        val pkg = app.cl0udly.data.Os.ocAsset.substringBefore('.')
        return listOf("https://registry.npmjs.org", "https://registry.npmmirror.com").any { reg ->
            runCatching {
                // the sum always comes from npm itself, so a mirror can't hand over something else
                val sum = Graph.api.http.newCall(Request.Builder().url("https://registry.npmjs.org/$pkg/$OC_VERSION").build()).execute().use { r ->
                    if (!r.isSuccessful) error("npm: HTTP ${r.code}") // i18n-ignore
                    val o = app.cl0udly.api.OcJson.parseToJsonElement(r.body.string()) as kotlinx.serialization.json.JsonObject
                    ((o["dist"] as kotlinx.serialization.json.JsonObject)["integrity"] as kotlinx.serialization.json.JsonPrimitive).content
                }
                val into = File(home, "bin"); val tmp = File(home, "npm").apply { deleteRecursively() }
                download("$reg/$pkg/-/$pkg-$OC_VERSION.tgz", sum, tmp, "Downloading OpenCode $OC_VERSION")
                into.mkdirs()
                (tmp.walkTopDown().firstOrNull { it.isFile && it.name == app.cl0udly.data.Os.ocExe } ?: error("no opencode in the package")).copyTo(bin, overwrite = true) // i18n-ignore
                bin.setExecutable(true); tmp.deleteRecursively()
            }.isSuccess && bin.canExecute()
        }
    }

    /** Fetches a release archive, checks its sha256 and unpacks it into [into]. */
    fun download(url: String, sha256: String, into: File, note: String) {
        home.mkdirs()
        val zip = url.endsWith(".zip")
        val tgz = File(home, if (zip) "opencode.zip.part" else "opencode.tar.gz.part")
        state.value = RuntimeState.Installing(0f, note).takeIf { into.name in setOf("bin", "npm") } ?: state.value
        Graph.api.http.newCall(Request.Builder().url(url).build()).execute().use { r ->
            if (!r.isSuccessful) error("HTTP ${r.code}")
            val total = r.body.contentLength()
            val npm = sha256.startsWith("sha512-")
            val md = MessageDigest.getInstance(if (npm) "SHA-512" else "SHA-256")
            r.body.byteStream().use { input ->
                tgz.outputStream().use { out ->
                    val buf = ByteArray(64 * 1024)
                    var got = 0L
                    var last = 0L
                    while (true) {
                        val n = input.read(buf); if (n < 0) break
                        out.write(buf, 0, n); md.update(buf, 0, n); got += n
                        if (got - last > 512 * 1024 && into.name in setOf("bin", "npm")) {
                            last = got
                            state.value = RuntimeState.Installing(if (total > 0) got.toFloat() / total else -1f, note)
                        }
                    }
                }
            }
            val sha = md.digest().let { d -> if (npm) "sha512-" + java.util.Base64.getEncoder().encodeToString(d) else d.joinToString("") { "%02x".format(it) } }
            if (!sha256.startsWith("@") && sha != sha256) { tgz.delete(); error("checksum does not match") }
        }
        if (into.name in setOf("bin", "npm")) state.value = RuntimeState.Installing(1f, "Unpacking")
        into.mkdirs()
        if (zip) unzip(tgz, into) else {
            val tar = ProcessBuilder("tar", "-xzf", tgz.absolutePath, "-C", into.absolutePath).redirectErrorStream(true).start()
            val out = tar.inputStream.bufferedReader().readText()
            if (tar.waitFor() != 0) error("tar: $out")
        }
        tgz.delete()
        File(into, app.cl0udly.data.Os.ocExe).setExecutable(true)
    }

    /** Windows and macOS builds come as zip: the program is at the top of it. */
    private fun unzip(zip: File, into: File) {
        java.util.zip.ZipInputStream(zip.inputStream().buffered()).use { z ->
            var e = z.nextEntry
            while (e != null) {
                val f = File(into, e.name)
                if (!e.isDirectory && f.canonicalPath.startsWith(into.canonicalPath)) { f.parentFile.mkdirs(); f.outputStream().use { z.copyTo(it) } }
                e = z.nextEntry
            }
        }
    }

    /** The sha256 GitHub lists for an OpenCode release archive. */
    fun releaseDigest(v: String, asset: String): String {
        val req = Request.Builder().url("https://api.github.com/repos/anomalyco/opencode/releases/tags/v$v")
            .header("Accept", "application/vnd.github+json").header("User-Agent", "cl0udly").build()
        val body = Graph.api.http.newCall(req).execute().use { if (!it.isSuccessful) error("GitHub: HTTP ${it.code}"); it.body.string() }
        val o = app.cl0udly.api.OcJson.parseToJsonElement(body) as kotlinx.serialization.json.JsonObject
        val a = (o["assets"] as kotlinx.serialization.json.JsonArray).map { it as kotlinx.serialization.json.JsonObject }
            .firstOrNull { (it["name"] as? kotlinx.serialization.json.JsonPrimitive)?.content == asset } ?: error("no $asset in OpenCode $v")
        return (a["digest"] as? kotlinx.serialization.json.JsonPrimitive)?.content?.removePrefix("sha256:") ?: error("no checksum for $asset")
    }

    /**
     * Puts the build in [dir] (version [v]) in place of the running one, which moves to prev/, and
     * starts it. When it doesn't come up within a minute the old one goes back: returns why, or null.
     */
    suspend fun switchTo(dir: File, v: String): String? = withContext(Dispatchers.IO) {
        Vault.save()
        stop()
        val prev = File(home, "prev"); val cur = File(home, "bin"); val tmp = File(home, "swap")
        tmp.deleteRecursively()
        if (dir == prev) { if (!prev.renameTo(tmp)) return@withContext "could not move files" } else prev.deleteRecursively()
        if (!File(cur, "VERSION").exists()) File(cur, "VERSION").writeText(OC_VERSION)
        cur.renameTo(prev)
        (if (dir == prev) tmp else dir).renameTo(cur)
        File(cur, "VERSION").writeText(v)
        withContext(Dispatchers.Swing) { start() }
        val ok = withTimeoutOrNull(60_000) { state.first { it is RuntimeState.Running } } != null
        if (ok) return@withContext null
        val why = (state.value as? RuntimeState.Failed)?.reason ?: "it did not start"
        // back to the one that worked
        stop()
        cur.renameTo(tmp); prev.renameTo(cur); tmp.renameTo(prev)
        withContext(Dispatchers.Swing) { start() }
        why
    }

    private fun newPassword(): String {
        val b = ByteArray(18); SecureRandom().nextBytes(b)
        return java.util.Base64.getUrlEncoder().withoutPadding().encodeToString(b)
    }
}
