package app.cl0udly

import app.cl0udly.data.LangMaker
import kotlin.test.Test
import kotlin.test.assertEquals

class LangMakerTest {
    @Test
    fun dropsLinesWithoutTabOrWithEmptyTranslation() {
        val lines = listOf("@name\tDeutsch", "Hello\tHallo", "broken line", "Empty\t", "\tNur Text")
        assertEquals(listOf("@name\tDeutsch", "Hello\tHallo"), LangMaker.validLines(lines, pattern = false))
    }

    @Test
    fun patternsMustCompileAndUseOnlyExistingGroups() {
        val lines = listOf(
            "Add (.*)\tHinzufügen $1",
            "Broken ([\tKaputt",
            "Too many (.*)\tZu viel $2",
            "Literal only\tNur Text",
            "No group\tKein $1",
        )
        assertEquals(
            listOf("Add (.*)\tHinzufügen $1", "Literal only\tNur Text"),
            LangMaker.validLines(lines, pattern = true),
        )
    }

    @Test
    fun minimumCountIgnoresHeaderLines() {
        val half = (1..LangMaker.MIN_LINES - 1).map { "Text $it\tText $it" } + "@name\tTest"
        assertEquals(LangMaker.MIN_LINES - 1, LangMaker.validLines(half, pattern = false).count { !it.startsWith("@") })
    }
}
