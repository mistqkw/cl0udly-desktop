package app.cl0udly

import app.cl0udly.data.VaultStore
import java.io.File
import java.nio.file.Files
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class VaultTest {
    private class Fixture {
        val root: File = Files.createTempDirectory("cl0udly-vault-test").toFile()
        val vault = File(root, "data/vault")
        val auth = File(root, "data/opencode/data/opencode/auth.json")
        val config = File(root, "data/opencode/config/opencode")
        val memory = File(root, "data/memory")
        val store = VaultStore(vault, auth, config, memory)
        val files = File(vault, "files")

        fun write(f: File, text: String) { f.parentFile?.mkdirs(); f.writeText(text) }
        fun copy(key: String): File = File(files, key)
        fun close() { root.deleteRecursively() }
    }

    private fun withFixture(block: (Fixture) -> Unit) {
        val f = Fixture()
        try { block(f) } finally { f.close() }
    }

    private val goodAuth = """{"opencode":{"type":"api","key":"sk-good"}}"""

    @Test
    fun brokenAuthNeverReplacesGoodCopy() = withFixture { f ->
        f.write(f.auth, goodAuth)
        f.store.save()
        assertEquals(goodAuth, f.copy("auth.json").readText())

        for (broken in listOf("", "{}", "   ", "{not json", "[1,2]")) {
            f.write(f.auth, broken)
            f.store.save()
            assertEquals(goodAuth, f.copy("auth.json").readText(), "broken auth must not overwrite: $broken")
        }

        // a new good sign-in does replace it
        val next = """{"github-copilot":{"type":"oauth","refresh":"r"}}"""
        f.write(f.auth, next)
        f.store.save()
        assertEquals(next, f.copy("auth.json").readText())
    }

    @Test
    fun restoreOnlyFillsWhatIsMissing() = withFixture { f ->
        f.write(f.auth, goodAuth)
        f.write(File(f.config, "opencode.jsonc"), "{// cfg\n}")
        f.write(File(f.config, "opencode.json"), """{"a":1}""")
        f.write(File(f.config, "AGENTS.md"), "be nice")
        f.write(File(f.memory, "about-me.md"), "likes tea")
        f.write(File(f.memory, "work/notes.md"), "nested")
        f.store.save()

        // the runtime folder was wiped, except one file the user changed in the meantime
        f.auth.delete()
        File(f.config, "opencode.jsonc").writeText("changed by hand")
        File(f.config, "AGENTS.md").delete()
        f.memory.deleteRecursively()

        val put = f.store.restore()
        assertTrue("auth.json" in put)
        assertEquals(goodAuth, f.auth.readText())
        assertEquals("changed by hand", File(f.config, "opencode.jsonc").readText())
        assertEquals("be nice", File(f.config, "AGENTS.md").readText())
        assertEquals("likes tea", File(f.memory, "about-me.md").readText())
        assertEquals("nested", File(f.memory, "work/notes.md").readText())
        assertEquals("""{"a":1}""", File(f.config, "opencode.json").readText())

        // a second restore has nothing to do
        assertTrue(f.store.restore().isEmpty())
    }

    @Test
    fun restoreReplacesBrokenAuthButKeepsValidOne() = withFixture { f ->
        f.write(f.auth, goodAuth)
        f.store.save()

        f.write(f.auth, "{}")
        assertEquals(listOf("auth.json"), f.store.restore())
        assertEquals(goodAuth, f.auth.readText())

        val other = """{"opencode":{"type":"api","key":"sk-other"}}"""
        f.write(f.auth, other)
        f.store.restore()
        assertEquals(other, f.auth.readText(), "a valid live sign-in is not replaced by the copy")
    }

    @Test
    fun overwriteRestoreReplacesLiveFiles() = withFixture { f ->
        f.write(f.auth, goodAuth)
        f.write(File(f.config, "AGENTS.md"), "from backup")
        f.write(File(f.memory, "about-me.md"), "from backup")
        f.store.save()

        f.write(f.auth, """{"opencode":{"type":"api","key":"sk-new"}}""")
        f.write(File(f.config, "AGENTS.md"), "live")
        f.write(File(f.memory, "about-me.md"), "live")

        f.store.restore(overwrite = true)
        assertEquals(goodAuth, f.auth.readText())
        assertEquals("from backup", File(f.config, "AGENTS.md").readText())
        assertEquals("from backup", File(f.memory, "about-me.md").readText())
    }

    @Test
    fun forgetAccountWipesTheCopyOnly() = withFixture { f ->
        f.write(f.auth, goodAuth)
        f.store.save()
        f.store.forgetAccount()
        assertFalse(f.copy("auth.json").exists())
        assertTrue(f.auth.isFile)

        f.auth.delete()
        f.store.restore()
        assertFalse(f.auth.exists(), "a forgotten sign-in must not come back after a reset")
    }

    @Test
    fun accountIsReadFromAuthJson() = withFixture { f ->
        assertEquals("", f.store.account())

        f.write(f.auth, """{"github-copilot":{"type":"oauth"}}""")
        assertEquals("github", f.store.account())

        f.write(f.auth, """{"opencode":{"type":"api","key":"k"}}""")
        assertEquals("key", f.store.account())

        for (p in listOf("opencode-go", "google", "groq", "openrouter")) {
            f.write(f.auth, """{"$p":{"type":"api","key":"k"}}""")
            assertEquals("key", f.store.account(), p)
        }

        f.write(f.auth, """{"anthropic":{"type":"api","key":"k"}}""")
        assertEquals("", f.store.account())

        // a broken live file falls back to the vault copy
        f.write(f.auth, "{}")
        f.store.forgetAccount()
        f.write(File(f.vault, "files/auth.json"), """{"opencode-go":{"type":"api","key":"k"}}""")
        assertEquals("key", f.store.account())
    }

    @Test
    fun saveDoesNothingWhenThereIsNothingToSave() = withFixture { f ->
        f.store.save()
        assertFalse(f.files.exists())
        assertTrue(f.store.restore().isEmpty())
    }
}
