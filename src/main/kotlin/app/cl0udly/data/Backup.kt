package app.cl0udly.data

import app.cl0udly.api.OcJson
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.JsonObject
import java.io.BufferedOutputStream
import java.io.File
import java.io.FileOutputStream
import java.nio.file.Files
import java.nio.file.StandardCopyOption
import java.util.zip.ZipEntry
import java.util.zip.ZipFile
import java.util.zip.ZipOutputStream

/**
 * A manual backup in one zip file the user picks, and restoring from it: settings (prefs.json, including
 * instruction sets, persona and custom providers), the whole vault (sign-in, OpenCode config, AGENTS.md,
 * memory, GitHub token), custom languages and local skills. Chats and projects are left out: they are
 * large and stay in the server's own folders.
 *
 * [BackupFiles] takes the folders as arguments so tests can use temp folders; [Backup] wires it to [Paths].
 */
class BackupFiles(val data: File, val config: File, val opencodeConfig: File, val vault: VaultStore) {
    val prefs: File get() = File(config, "prefs.json")
    val i18n: File get() = File(config, "i18n")
    val skills: File get() = File(opencodeConfig, "skills")

    /** Top-level folders in the zip and where each one lives on disk. */
    private val roots: List<Pair<String, File>> get() = listOf("vault" to vault.vault, "i18n" to i18n, "skills" to skills)

    /** Packs everything there is into [out]. */
    @Synchronized
    fun exportTo(out: File): File {
        out.absoluteFile.parentFile?.mkdirs()
        val tmp = File(out.absoluteFile.parentFile, out.name + ".tmp")
        try {
            ZipOutputStream(BufferedOutputStream(FileOutputStream(tmp))).use { z ->
                if (prefs.isFile) addFile(z, "prefs.json", prefs)
                for ((prefix, dir) in roots) addTree(z, prefix, dir)
            }
            Files.move(tmp.toPath(), out.toPath(), StandardCopyOption.REPLACE_EXISTING)
        } finally {
            tmp.delete()
        }
        return out
    }

    /**
     * Restores from [zip]. Every entry is checked before anything is written: only known names, nothing
     * outside the folders they belong to. The vault is put back in place and copied over the live files so
     * the restored sign-in, config, rules and memory take effect; the old settings are kept as prefs.json.bak.
     * The caller restarts the app to load the restored settings. Returns the entry names restored.
     */
    @Synchronized
    fun importFrom(zip: File): List<String> {
        val plan = ArrayList<Pair<ZipEntry, File>>()
        ZipFile(zip).use { z ->
            val entries = z.entries()
            while (entries.hasMoreElements()) {
                val e = entries.nextElement()
                val name = e.name
                if (name.endsWith("/")) {
                    require(dirKnown(name.dropLast(1))) { "The backup has an unexpected folder: $name" }
                    continue
                }
                require(safeName(name)) { "The backup has an unsafe file name: $name" }
                val (root, rel) = destination(name) ?: error("The backup has an unexpected file: $name")
                val dest = File(root, rel)
                require(inside(root, dest)) { "The backup has an unsafe file name: $name" }
                plan.add(e to dest)
            }
            require(plan.isNotEmpty()) { "The file is not a cl0udly backup" }
            // settings are read before anything changes: a broken prefs.json fails the whole restore untouched
            plan.firstOrNull { it.second == prefs }?.let { (e, _) ->
                val text = z.getInputStream(e).use { it.readBytes().toString(Charsets.UTF_8) }
                require(runCatching { OcJson.parseToJsonElement(text) as? JsonObject }.getOrNull() != null) { "prefs.json in the backup is not valid" }
            }
            for ((e, dest) in plan) {
                if (dest == prefs && prefs.isFile) prefs.copyTo(File(prefs.parentFile, prefs.name + ".bak"), overwrite = true)
                extract(z, e, dest)
            }
        }
        // a fresh start fills the vault; here the live files must follow the restored copies
        vault.restore(overwrite = true)
        return plan.map { it.first.name }
    }

    private fun addFile(z: ZipOutputStream, name: String, f: File) {
        z.putNextEntry(ZipEntry(name))
        f.inputStream().buffered().use { it.copyTo(z) }
        z.closeEntry()
    }

    private fun addTree(z: ZipOutputStream, prefix: String, dir: File) {
        if (!dir.isDirectory) return
        val base = dir.toPath()
        dir.walkTopDown().filter { it.isFile && !it.name.endsWith(".tmp") }.forEach { f ->
            val rel = base.relativize(f.toPath()).joinToString("/") { it.toString() }
            addFile(z, "$prefix/$rel", f)
        }
    }

    private fun extract(z: ZipFile, e: ZipEntry, dest: File) {
        dest.parentFile?.mkdirs()
        val tmp = File(dest.parentFile, dest.name + ".tmp")
        try {
            z.getInputStream(e).use { i -> tmp.outputStream().use { o -> i.copyTo(o) } }
            Files.move(tmp.toPath(), dest.toPath(), StandardCopyOption.REPLACE_EXISTING)
        } finally {
            tmp.delete()
        }
    }

    /** The folder a zip entry belongs to and the name inside it, or null for a name this backup doesn't know. */
    private fun destination(name: String): Pair<File, String>? {
        if (name == "prefs.json") return prefs.parentFile to prefs.name
        val (prefix, root) = roots.firstOrNull { (p, _) -> name.startsWith("$p/") } ?: return null
        val rel = name.substring(prefix.length + 1)
        if (rel.isEmpty()) return null
        return root to rel
    }

    /** No absolute paths, drive letters, backslashes or ".." parts. */
    private fun safeName(name: String): Boolean =
        name.isNotEmpty() && !name.startsWith("/") && '\\' !in name && ':' !in name &&
            name.split('/').none { it.isEmpty() || it == "." || it == ".." }

    private fun dirKnown(name: String): Boolean =
        name.isNotEmpty() && safeName(name) && roots.any { (p, _) -> name == p || name.startsWith("$p/") }

    private fun inside(root: File, dest: File): Boolean {
        val r = root.canonicalFile.toPath()
        val d = dest.canonicalFile.toPath()
        return d.startsWith(r) && d != r
    }
}

/** Manual backup and restore, with the progress the settings screen shows. */
object Backup {
    sealed interface State {
        data object Idle : State
        data class Working(val step: String) : State
        data class Saved(val file: File, val bytes: Long) : State
        data object Restored : State
        data class Failed(val message: String) : State
    }

    val state = MutableStateFlow<State>(State.Idle)

    internal val files: BackupFiles by lazy { BackupFiles(Paths.data, Paths.config, Paths.opencodeConfig, Vault.store) }

    /** Saves the vault, then packs settings, vault, custom languages and local skills into [out]. */
    suspend fun exportZip(out: File): Result<File> = withContext(Dispatchers.IO) {
        try {
            state.value = State.Working("Packing settings, vault and memory")
            Vault.save()
            val f = files.exportTo(out)
            state.value = State.Saved(f, f.length())
            Result.success(f)
        } catch (e: CancellationException) {
            state.value = State.Idle
            throw e
        } catch (e: Exception) {
            state.value = State.Failed(e.message ?: "Backup failed")
            Result.failure(e)
        }
    }

    /** Restores a backup made by [exportZip]; the app restarts afterwards to load the settings. */
    suspend fun importZip(zip: File): Result<Unit> = withContext(Dispatchers.IO) {
        try {
            state.value = State.Working("Restoring settings and vault")
            files.importFrom(zip)
            state.value = State.Restored
            Result.success(Unit)
        } catch (e: CancellationException) {
            state.value = State.Idle
            throw e
        } catch (e: Exception) {
            state.value = State.Failed(e.message ?: "Restore failed")
            Result.failure(e)
        }
    }
}
