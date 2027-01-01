package app.cl0udly.data

import app.cl0udly.Graph
import app.cl0udly.api.OcJson
import kotlinx.serialization.json.JsonObject
import java.io.File
import java.nio.file.Files
import java.nio.file.StandardCopyOption

/**
 * A backup of what must not be lost when the runtime is reset, reinstalled or updated: the OpenCode
 * sign-in (auth.json), its config, the rules (AGENTS.md) and cl0udly's memory. It lives in data/vault,
 * outside the OpenCode folder it copies from. The GitHub token sits beside it (vault/github-token, see [GitHub]).
 *
 * [VaultStore] takes the folders as arguments so tests can use temp folders; [Vault] wires it to [Paths].
 */
class VaultStore(val vault: File, val auth: File, val config: File, val memory: File) {
    /** The copies themselves: files/auth.json, files/opencode.jsonc, files/AGENTS.md, files/memory/… */
    val files: File get() = File(vault, "files")

    private val singles: List<Pair<String, File>> get() = listOf(
        AUTH to auth,
        "opencode.jsonc" to File(config, "opencode.jsonc"),
        "opencode.json" to File(config, "opencode.json"),
        "AGENTS.md" to File(config, "AGENTS.md"),
    )

    /** From the app's folders to the vault. Only changed files are copied; a broken auth.json never replaces a good copy. */
    @Synchronized
    fun save() {
        runCatching {
            for ((key, src) in singles) {
                if (!src.isFile) continue
                if (key == AUTH && !validAuth(src)) continue
                copyIfChanged(src, File(files, key))
            }
            saveTree(memory, File(files, MEMORY))
        }
    }

    /**
     * From the vault back to the app's folders: only what is missing there (or a broken auth.json).
     * With [overwrite] (after restoring a backup) the copies replace what is there. Returns the copies put back.
     */
    @Synchronized
    fun restore(overwrite: Boolean = false): List<String> {
        val done = ArrayList<String>()
        runCatching {
            for ((key, dst) in singles) {
                val copy = File(files, key)
                if (!copy.isFile) continue
                if (key == AUTH) {
                    if (!validAuth(copy)) continue
                    if (!overwrite && validAuth(dst)) continue
                } else if (!overwrite && dst.exists()) continue
                if (sameFile(copy, dst)) continue
                runCatching { copyTo(copy, dst) }.onSuccess { done.add(key) }
            }
            restoreTree(File(files, MEMORY), memory, overwrite, done)
        }
        return done
    }

    /** Explicit sign-out: wipe the copy too, otherwise the sign-in would come back after a runtime reset. */
    @Synchronized
    fun forgetAccount() {
        runCatching { File(files, AUTH).delete() }
    }

    /**
     * The "signed in" flag in settings comes from what is in auth.json: "github" for a Copilot sign-in,
     * "key" for a provider key, "" when there is none. The live file wins over the vault copy.
     */
    @Synchronized
    fun account(): String {
        for (f in listOf(auth, File(files, AUTH))) {
            if (!validAuth(f)) continue
            val keys = runCatching { (OcJson.parseToJsonElement(f.readText()) as JsonObject).keys }.getOrNull() ?: continue
            val mode = when {
                "github-copilot" in keys -> "github"
                keys.any { it == "opencode" || it == "opencode-go" || it == "google" || it == "groq" || it == "openrouter" } -> "key"
                else -> ""
            }
            if (mode.isNotEmpty()) return mode
        }
        return ""
    }

    private fun validAuth(f: File): Boolean =
        f.isFile && f.length() > 2 && runCatching { (OcJson.parseToJsonElement(f.readText()) as? JsonObject)?.isNotEmpty() == true }.getOrDefault(false)

    private fun copyIfChanged(from: File, to: File) {
        if (to.isFile && sameBytes(from, to)) return
        copyTo(from, to)
    }

    private fun copyTo(from: File, to: File) {
        to.parentFile?.mkdirs()
        val tmp = File(to.parentFile, to.name + ".tmp")
        from.copyTo(tmp, overwrite = true)
        Files.move(tmp.toPath(), to.toPath(), StandardCopyOption.REPLACE_EXISTING)
    }

    private fun saveTree(from: File, to: File) {
        if (!from.isDirectory) return
        val base = from.toPath()
        from.walkTopDown().filter { it.isFile }.forEach { f ->
            val rel = base.relativize(f.toPath()).toString()
            runCatching { copyIfChanged(f, File(to, rel)) }
        }
    }

    private fun restoreTree(from: File, to: File, overwrite: Boolean, done: MutableList<String>) {
        if (!from.isDirectory) return
        val base = from.toPath()
        from.walkTopDown().filter { it.isFile }.forEach { f ->
            val rel = base.relativize(f.toPath()).toString().replace(File.separatorChar, '/')
            val dst = File(to, rel)
            if (!overwrite && dst.exists()) return@forEach
            if (sameFile(f, dst)) return@forEach
            runCatching { copyTo(f, dst); done.add("$MEMORY/$rel") }
        }
    }

    private fun sameFile(a: File, b: File): Boolean = b.isFile && a.length() == b.length() && sameBytes(a, b)

    private fun sameBytes(a: File, b: File): Boolean {
        if (!b.isFile || a.length() != b.length()) return false
        return runCatching {
            a.inputStream().buffered().use { ia ->
                b.inputStream().buffered().use { ib ->
                    val x = ByteArray(16_384); val y = ByteArray(16_384)
                    while (true) {
                        val n = ia.readNBytes(x, 0, x.size)
                        if (n <= 0) break
                        if (ib.readNBytes(y, 0, n) != n) return@runCatching false
                        if (!x.copyOfRange(0, n).contentEquals(y.copyOfRange(0, n))) return@runCatching false
                    }
                    ib.read() < 0
                }
            }
        }.getOrDefault(false)
    }

    private companion object {
        const val AUTH = "auth.json"
        const val MEMORY = "memory"
    }
}

/**
 * The app's vault: sign-in, config, rules and memory kept in data/vault (see [VaultStore]).
 * Saved on changes and every half minute, restored before the OpenCode server starts.
 */
object Vault {
    internal val store: VaultStore = VaultStore(
        vault = File(Paths.data, "vault"),
        auth = File(Paths.data, "opencode/data/opencode/auth.json"),
        config = Paths.opencodeConfig,
        memory = Paths.memory,
    )

    fun save() = store.save()

    fun restore() = store.restore()

    fun forgetAccount() = store.forgetAccount()

    /** Sets "signed in" in settings from auth.json when the flag was lost with the settings. */
    fun reconcileAccount() {
        runCatching {
            if (Graph.prefs.signedIn.isBlank()) store.account().takeIf { it.isNotEmpty() }?.let { Graph.prefs.signedIn = it }
        }
    }
}
