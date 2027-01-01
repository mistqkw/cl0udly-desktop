package app.cl0udly

import app.cl0udly.data.Review
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

class ReviewTest {
    @Test
    fun reversePutsTheOldLinesBack() {
        val after = "a\nnew\nb\nc\n"
        val patch = "@@ -1,3 +1,3 @@\n a\n-old\n+new\n b\n c\n"
        assertEquals("a\nold\nb\nc\n", Review.reverse(after, patch))
    }

    @Test
    fun reverseHandlesSeveralHunksAndDropOnlyLines() {
        val after = "two\nthree\nfour\nextra\nfive\n"
        val patch = "@@ -1,2 +1,1 @@\n-one\n two\n@@ -4,2 +3,3 @@\n four\n+extra\n five\n"
        assertEquals("one\ntwo\nthree\nfour\nfive\n", Review.reverse(after, patch))
    }

    @Test
    fun reverseFailsWhenFileChanged() {
        assertFailsWith<IllegalStateException> { Review.reverse("something else", "@@ -1 +1 @@\n-a\n+b\n") }
    }

    @Test
    fun targetResolvesRelativeAndAbsolutePaths() {
        val abs = java.io.File("C:/work/app.txt")
        assertEquals(abs, Review.target("C:/work", "C:/work/app.txt"))
        val rel = java.io.File("C:/work", "src/app.txt")
        assertEquals(rel, Review.target("C:/work", "src/app.txt"))
    }
}
