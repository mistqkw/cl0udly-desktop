package app.cl0udly

import app.cl0udly.data.BackupFiles
import app.cl0udly.data.VaultStore
import java.io.File
import java.nio.file.Files
import java.util.zip.ZipEntry
import java.util.zip.ZipFile
import java.util.zip.ZipOutputStream
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class BackupTest {
    private class Fixture {
        val root: File = Files.createTempDirectory("cl0udly-backup-test").toFile()
        val data = File(root, "data")
        val config = File(root, "config")
        val opencodeConfig = File(data, "opencode/config/opencode")
        val auth = File(data, "opencode/data/opencode/auth.json")
        val memory = File(data, "memory")
        val vault = VaultStore(File(data, "vault"), auth, opencodeConfig, memory)
        val files = BackupFiles(data, config, opencodeConfig, vault)
        val zip = File(root, "backup.zip")
        val prefs = File(config, "prefs.json")

        fun write(f: File, text: String) { f.parentFile?.mkdirs(); f.writeText(text) }
        fun close() { root.deleteRecursively() }
    }

    private fun withFixture(block: (Fixture) -> Unit) {
        val f = Fixture()
        try { block(f) } finally { f.close() }
    }

    private fun zipOf(f: Fixture, vararg entries: Pair<String, String>): File {
        val z = File(f.root, "made.zip")
        ZipOutputStream(z.outputStream()).use { o ->
            for ((name, text) in entries) {
                o.putNextEntry(ZipEntry(name))
                o.write(text.toByteArray(Charsets.UTF_8))
                o.closeEntry()
            }
        }
        return z
    }

    private fun zipNames(zip: File): Set<String> {
        val out = LinkedHashSet<String>()
        ZipFile(zip).use { z ->
            val en = z.entries()
            while (en.hasMoreElements()) out.add(en.nextElement().name)
        }
        return out
    }

    @Test
    fun exportAndImportRoundTrip() = withFixture { f ->
        val authJson = """{"opencode":{"type":"api","key":"sk-good"}}"""
        f.write(f.prefs, """{"name":"Before","language":"ru"}""")
        f.write(f.auth, authJson)
        f.write(File(f.opencodeConfig, "opencode.jsonc"), """{"model":"x"}""")
        f.write(File(f.opencodeConfig, "AGENTS.md"), "rules")
        f.write(File(f.memory, "about-me.md"), "tea")
        f.write(File(f.data, "vault/github-token"), "ghp_secret")
        f.write(File(f.config, "i18n/pirate.tsv"), "hello\tsalut")
        f.write(File(f.opencodeConfig, "skills/mine/SKILL.md"), "---\nname: mine\n---\n")
        f.vault.save()

        val out = f.files.exportTo(f.zip)
        assertEquals(f.zip.canonicalFile, out.canonicalFile)
        val names = zipNames(f.zip)
        for (n in listOf(
            "prefs.json", "vault/files/auth.json", "vault/files/opencode.jsonc", "vault/files/AGENTS.md",
            "vault/files/memory/about-me.md", "vault/github-token", "i18n/pirate.tsv", "skills/mine/SKILL.md",
        )) assertTrue(n in names, "zip is missing $n")
        assertFalse(names.any { it.startsWith("chats") })
        assertFalse(File(f.root, "backup.zip.tmp").exists())

        // everything changes or is lost
        f.write(f.prefs, """{"name":"Changed"}""")
        f.write(f.auth, """{"opencode":{"type":"api","key":"sk-new"}}""")
        File(f.config, "i18n").deleteRecursively()
        File(f.opencodeConfig, "skills").deleteRecursively()
        File(f.data, "vault/github-token").delete()

        val restored = f.files.importFrom(f.zip)
        assertTrue("prefs.json" in restored)
        assertEquals("""{"name":"Before","language":"ru"}""", f.prefs.readText())
        assertEquals("""{"name":"Changed"}""", File(f.config, "prefs.json.bak").readText())
        assertEquals(authJson, f.auth.readText())
        assertEquals("rules", File(f.opencodeConfig, "AGENTS.md").readText())
        assertEquals("tea", File(f.memory, "about-me.md").readText())
        assertEquals("ghp_secret", File(f.data, "vault/github-token").readText())
        assertEquals("hello\tsalut", File(f.config, "i18n/pirate.tsv").readText())
        assertEquals("---\nname: mine\n---\n", File(f.opencodeConfig, "skills/mine/SKILL.md").readText())
    }

    @Test
    fun zipSlipAndUnknownFilesAreRejectedBeforeAnythingIsWritten() = withFixture { f ->
        f.write(f.prefs, """{"name":"Keep"}""")
        f.write(File(f.data, "vault/files/AGENTS.md"), "old vault")
        val bad = listOf(
            "../evil.txt", "vault/../../evil.txt", "vault/files/../../../evil.txt", "/abs.txt", "C:/evil.txt",
            "vault\\..\\evil.txt", "chats/secret.json", "other/prefs.json", "prefs.json/../evil.txt",
        )
        for (name in bad) {
            val z = zipOf(f, "prefs.json" to """{"name":"Bad"}""", "vault/files/AGENTS.md" to "evil", name to "evil")
            assertFailsWith<Exception>("should reject $name") { f.files.importFrom(z) }
            assertEquals("""{"name":"Keep"}""", f.prefs.readText(), "prefs untouched after $name")
            assertEquals("old vault", File(f.data, "vault/files/AGENTS.md").readText(), "vault untouched after $name")
            assertFalse(File(f.root, "evil.txt").exists())
            assertFalse(File(f.root.parentFile, "evil.txt").exists())
            z.delete()
        }
    }

    @Test
    fun invalidPrefsFailsWithoutTouchingAnything() = withFixture { f ->
        f.write(f.prefs, """{"name":"Keep"}""")
        f.write(File(f.data, "vault/files/AGENTS.md"), "old vault")
        val z = zipOf(f, "prefs.json" to "not json", "vault/files/AGENTS.md" to "new vault")
        assertFailsWith<Exception> { f.files.importFrom(z) }
        assertEquals("""{"name":"Keep"}""", f.prefs.readText())
        assertFalse(File(f.config, "prefs.json.bak").exists())
        assertEquals("old vault", File(f.data, "vault/files/AGENTS.md").readText())
    }

    @Test
    fun brokenAuthInBackupIsNotPutBackOverTheLiveOne() = withFixture { f ->
        f.write(f.auth, """{"opencode":{"type":"api","key":"sk-live"}}""")
        val z = zipOf(f, "vault/files/auth.json" to "{}")
        f.files.importFrom(z)
        assertEquals("{}", File(f.data, "vault/files/auth.json").readText())
        assertEquals("""{"opencode":{"type":"api","key":"sk-live"}}""", f.auth.readText())
    }

    @Test
    fun emptyZipIsNotABackup() = withFixture { f ->
        ZipOutputStream(f.zip.outputStream()).use { }
        assertFailsWith<Exception> { f.files.importFrom(f.zip) }
    }

    @Test
    fun exportSkipsFoldersThatDoNotExist() = withFixture { f ->
        f.write(f.prefs, """{"a":"b"}""")
        f.files.exportTo(f.zip)
        assertEquals(listOf("prefs.json"), zipNames(f.zip).toList())
    }
}
