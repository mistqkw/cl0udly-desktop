package app.cl0udly

import app.cl0udly.data.Skills
import java.io.ByteArrayOutputStream
import java.io.File
import java.nio.file.Files
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue

class SkillsTest {
    private fun zipOf(files: Map<String, String>): ByteArray {
        val out = ByteArrayOutputStream()
        ZipOutputStream(out).use { z ->
            files.forEach { (name, text) -> z.putNextEntry(ZipEntry(name)); z.write(text.toByteArray()); z.closeEntry() }
        }
        return out.toByteArray()
    }

    @Test
    fun importsZipWithSkillFolder() {
        val dir = Files.createTempDirectory("skills-test").toFile()
        try {
            val zip = zipOf(mapOf(
                "my-skill/SKILL.md" to "---\nname: my-skill\ndescription: Does a thing: with colon\n---\n\nDo the steps.\n",
                "my-skill/scripts/run.sh" to "echo hi\n",
                "__MACOSX/._my-skill" to "junk",
            ))
            val names = Skills.importZip(zip, "bundle.skill", dir)
            assertEquals(listOf("my-skill"), names)
            val md = File(dir, "my-skill/SKILL.md").readText()
            assertTrue(md.contains("Do the steps."))
            assertTrue(md.contains("description: \"Does a thing: with colon\""))
            assertTrue(File(dir, "my-skill/scripts/run.sh").isFile)
            assertEquals(1, Skills.localIn(dir).size)
        } finally { dir.deleteRecursively() }
    }

    @Test
    fun importsSeveralNestedSkills() {
        val dir = Files.createTempDirectory("skills-test").toFile()
        try {
            val zip = zipOf(mapOf(
                "pack/one/SKILL.md" to "---\nname: one\ndescription: First\n---\n\nOne body\n",
                "pack/two/SKILL.md" to "---\nname: two\ndescription: Second\n---\n\nTwo body\n",
            ))
            assertEquals(listOf("one", "two"), Skills.importZip(zip, "pack.zip", dir).sorted())
            assertEquals(2, Skills.localIn(dir).size)
        } finally { dir.deleteRecursively() }
    }

    @Test
    fun zipSlipEntriesNeverLeaveTheSkillFolder() {
        val dir = Files.createTempDirectory("skills-test").toFile()
        try {
            val zip = zipOf(mapOf(
                "evil/SKILL.md" to "---\nname: evil\ndescription: Bad\n---\n\nBody\n",
                "evil/../../escaped.txt" to "nope",
            ))
            Skills.importZip(zip, "evil.zip", dir)
            assertTrue(!File(dir.parentFile, "escaped.txt").exists())
            assertTrue(!File(dir, "escaped.txt").exists())
        } finally { dir.deleteRecursively() }
    }

    @Test
    fun rejectsZipWithoutSkillFile() {
        val dir = Files.createTempDirectory("skills-test").toFile()
        try {
            val zip = zipOf(mapOf("readme.txt" to "nothing here"))
            assertFailsWith<IllegalStateException> { Skills.importZip(zip, "empty.zip", dir) }
        } finally { dir.deleteRecursively() }
    }

    @Test
    fun markdownFileBecomesSkill() {
        val dir = Files.createTempDirectory("skills-test").toFile()
        try {
            val zip = zipOf(mapOf("notes.md" to "---\nname: Notes Skill\ndescription: From markdown\n---\n\nBody text\n"))
            assertEquals(listOf("notes-skill"), Skills.importZip(zip, "notes.zip", dir))
            assertTrue(File(dir, "notes-skill/SKILL.md").isFile)
        } finally { dir.deleteRecursively() }
    }

    @Test
    fun parseHandlesMultilineDescription() {
        val (name, desc, body) = Skills.parse("---\nname: demo\ndescription: >\n  first line\n  second line\n---\n\nThe body")
        assertEquals("demo", name)
        assertEquals("first line second line", desc)
        assertEquals("The body", body)
    }
}
