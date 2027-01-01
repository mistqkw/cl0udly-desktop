package app.cl0udly.data

import app.cl0udly.Graph
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.util.zip.ZipInputStream

/**
 * Skills are folders with SKILL.md in OpenCode's skills folder, the same format as Claude, ChatGPT and Codex:
 * YAML with name and description at the top, instructions below. The agent loads a skill itself when the
 * description fits, or when the user types "/name".
 */
object Skills {
    val DIR: File get() = File(Paths.opencodeConfig, "skills")

    data class Skill(val name: String, val description: String, val body: String, val files: Int, val dir: File)

    fun dir(): File = DIR.also { it.mkdirs() }

    fun local(): List<Skill> = localIn(dir())

    internal fun localIn(dir: File): List<Skill> = dir.listFiles { f -> f.isDirectory }?.mapNotNull { d ->
        val md = File(d, "SKILL.md").takeIf { it.isFile } ?: return@mapNotNull null
        val (name, desc, body) = parse(runCatching { md.readText() }.getOrDefault(""))
        Skill(name ?: d.name, desc.orEmpty(), body, d.walkTopDown().count { it.isFile }, d)
    }?.sortedBy { it.name }.orEmpty()

    /** name, description and body from SKILL.md. Without a header, everything is the body. */
    fun parse(text: String): Triple<String?, String?, String> {
        val t = text.replace("\r\n", "\n").trimStart('\uFEFF')
        if (!t.startsWith("---\n")) return Triple(null, null, t.trim())
        val end = t.indexOf("\n---", 4).takeIf { it > 0 } ?: return Triple(null, null, t.trim())
        val head = t.substring(4, end)
        val body = t.substring(end + 4).trimStart('-').trim()
        fun field(k: String): String? {
            val lines = head.lines()
            val i = lines.indexOfFirst { it.startsWith("$k:") }.takeIf { it >= 0 } ?: return null
            var v = lines[i].substringAfter(':').trim()
            if (v == ">" || v == "|" || v == ">-" || v == "|-") v = lines.drop(i + 1).takeWhile { it.startsWith(" ") }.joinToString(" ") { it.trim() }
            return v.removeSurrounding("\"").removeSurrounding("'").replace("\\\"", "\"").takeIf { it.isNotBlank() }
        }
        return Triple(field("name"), field("description"), body)
    }

    /**
     * Claude tolerates "description: text: with a colon" in the header, but OpenCode silently skips such a skill.
     * Rewrite name and description in quotes, leave the other header fields and the text alone.
     */
    fun normalize(md: File) {
        val t = runCatching { md.readText() }.getOrNull()?.replace("\r\n", "\n")?.trimStart('\uFEFF') ?: return
        if (!t.startsWith("---\n")) return
        val end = t.indexOf("\n---", 4).takeIf { it > 0 } ?: return
        val lines = t.substring(4, end).lines()
        val (name, desc, _) = parse(t)
        val keep = mutableListOf<String>()
        var skip = false
        for (l in lines) {
            val key = Regex("^([A-Za-z_-]+):").find(l)?.groupValues?.get(1) // i18n-ignore
            if (key != null) skip = key == "name" || key == "description"
            else if (l.isNotBlank() && !l.startsWith(" ") && !l.startsWith("\t")) skip = false
            if (!skip && l.isNotBlank()) keep += l
        }
        val head = buildString {
            append("name: ").append(slug(name ?: md.parentFile?.name ?: "skill")).append('\n')
            append("description: \"").append(desc.orEmpty().replace("\"", "\\\"")).append("\"\n")
            keep.forEach { append(it).append('\n') }
        }
        val fixed = "---\n" + head + t.substring(end + 1)
        if (fixed != t) md.writeText(fixed)
    }

    fun repairAll(): Boolean {
        var any = false
        dir().listFiles { f -> f.isDirectory }?.forEach { d ->
            val md = File(d, "SKILL.md").takeIf { it.isFile } ?: return@forEach
            val before = md.readText(); normalize(md); if (md.readText() != before) any = true
        }
        if (any) changed()
        return any
    }

    fun slug(s: String): String =
        s.lowercase().replace(Regex("[^a-z0-9а-яё]+"), "-").trim('-').take(64).ifBlank { "skill" }

    fun render(name: String, description: String, body: String): String =
        "---\nname: $name\ndescription: \"" + description.replace("\n", " ").replace("\"", "\\\"").trim() + "\"\n---\n\n" + body.trim() + "\n" // i18n-ignore

    /** Save a skill; on rename the folder moves along with the other files. */
    fun save(name: String, description: String, body: String, oldName: String? = null): String {
        val n = slug(name)
        val target = File(dir(), n)
        if (oldName != null && oldName != n) {
            val old = File(dir(), oldName)
            require(!target.exists()) { "A skill named $n already exists" }
            if (old.exists()) old.renameTo(target)
        }
        target.mkdirs()
        File(target, "SKILL.md").writeText(render(n, description, body))
        changed()
        return n
    }

    fun delete(name: String) { File(dir(), name).takeIf { it.parentFile == dir() }?.deleteRecursively(); changed() }

    /**
     * Import a skill from a file or a folder: a .zip / .skill archive with one or more folders with SKILL.md,
     * a single .md file, or a folder with SKILL.md (also a folder of such folders). Returns the added names.
     */
    suspend fun importPath(path: File): List<String> = withContext(Dispatchers.IO) {
        require(path.exists()) { "The file was not found" }
        val added = if (path.isDirectory) importFolder(path, dir()) else {
            require(path.length() <= 64L * 1024 * 1024) { "The file is too big" }
            val bytes = path.readBytes()
            val isZip = bytes.size > 4 && bytes[0] == 'P'.code.toByte() && bytes[1] == 'K'.code.toByte()
            if (isZip) importZip(bytes, path.name, dir()) else listOf(importMarkdown(String(bytes), path.name.substringBeforeLast('.'), dir()))
        }
        changed()
        added
    }

    private fun importMarkdown(text: String, fallback: String, into: File): String {
        val (name, desc, body) = parse(text)
        require(body.isNotBlank()) { "The file is empty" }
        val n = slug(name ?: fallback.takeUnless { it.equals("SKILL", true) } ?: "imported-skill")
        val target = File(into, n).apply { mkdirs() }
        File(target, "SKILL.md").writeText(render(n, desc ?: body.lineSequence().firstOrNull { it.isNotBlank() }?.trim('#', ' ').orEmpty(), body))
        return n
    }

    private fun importFolder(folder: File, into: File): List<String> {
        val roots = folder.walkTopDown().maxDepth(4)
            .filter { it.isDirectory && File(it, "SKILL.md").isFile && it != folder.parentFile }
            .toList()
        // a folder holding a skill itself is one skill, not the folders inside it
        val single = File(folder, "SKILL.md").isFile
        val picked = if (single) listOf(folder) else roots.filter { r -> roots.none { o -> o != r && r.startsWith(o) } }
        require(picked.isNotEmpty()) { "No SKILL.md in the folder" }
        return picked.map { src ->
            val (name, _, _) = parse(File(src, "SKILL.md").readText())
            val n = slug(name ?: src.name)
            val target = File(into, n)
            target.deleteRecursively(); target.mkdirs()
            src.walkTopDown().filter { it.isFile }.forEach { f ->
                val rel = f.relativeTo(src).path
                val out = File(target, rel)
                if (out.canonicalPath.startsWith(target.canonicalPath + File.separator)) { out.parentFile?.mkdirs(); out.writeBytes(f.readBytes()) }
            }
            normalize(File(target, "SKILL.md"))
            n
        }
    }

    internal fun importZip(bytes: ByteArray, fileName: String, into: File = dir()): List<String> {
        val entries = LinkedHashMap<String, ByteArray>()
        ZipInputStream(bytes.inputStream()).use { z ->
            while (true) {
                val e = z.nextEntry ?: break
                val p = e.name.replace('\\', '/').trimStart('/')
                if (!e.isDirectory && !p.split('/').any { it == ".." } && !p.startsWith("__MACOSX/") && !p.contains(':')) entries[p] = z.readBytes() // i18n-ignore
                if (entries.size > 2000) error("The archive is too big")
            }
        }
        val roots = entries.keys.filter { it.substringAfterLast('/').equals("SKILL.md", true) }.map { it.substringBeforeLast('/', "") }
        if (roots.isEmpty()) {
            val md = entries.entries.firstOrNull { it.key.endsWith(".md", true) } ?: error("No SKILL.md in the archive")
            return listOf(importMarkdown(String(md.value), md.key.substringAfterLast('/').substringBeforeLast('.'), into))
        }
        return roots.map { root ->
            val prefix = if (root.isEmpty()) "" else "$root/"
            val md = entries.entries.first { it.key.startsWith(prefix) && it.key.removePrefix(prefix).equals("SKILL.md", true) }
            val (name, _, _) = parse(String(md.value))
            val n = slug(name ?: root.substringAfterLast('/').ifEmpty { fileName.substringBeforeLast('.') })
            val target = File(into, n)
            target.deleteRecursively()
            entries.filterKeys { it.startsWith(prefix) }.forEach { (p, data) ->
                val rel = p.removePrefix(prefix)
                // nested skills land in their own folders by themselves
                if (roots.any { r -> r != root && r.startsWith(prefix) && p.startsWith("$r/") }) return@forEach
                val out = File(target, if (rel.equals("SKILL.md", true)) "SKILL.md" else rel)
                if (!out.canonicalPath.startsWith(target.canonicalPath + File.separator)) return@forEach
                out.parentFile?.mkdirs(); out.writeBytes(data)
            }
            normalize(File(target, "SKILL.md"))
            n
        }
    }

    /**
     * Instructions from ChatGPT (a custom GPT, "Custom instructions", a project) or from a Claude project, as a skill.
     */
    fun fromInstructions(name: String, description: String, instructions: String): String =
        save(name, description.ifBlank { "Use when the user asks for ${name.replace('-', ' ')}." }, instructions) // i18n-ignore

    /** The server reads skills when an instance starts: reload the list and the "/" menu. */
    private fun changed() {
        Graph.scope.launch {
            // leave a busy agent alone: skills are picked up on the next server start
            if (Graph.hub.statuses.values.none { it == "busy" }) runCatching { Graph.api.disposeAll() }
            runCatching { Graph.hub.loadModels() }
        }
    }
}
