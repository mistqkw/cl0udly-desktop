package app.cl0udly

import almost.ears.Said
import almost.ears.Words
import app.cl0udly.data.Levels
import app.cl0udly.data.Refusal
import kotlin.test.Test
import kotlin.test.assertEquals

class VoiceTest {
    @Test fun namesAreWrittenTheUsersWay() {
        val w = Words(Words.FIRST)
        assertEquals("Открой cl0udly, там OpenCode.", w.fix("Открой Клаудли, там опен код."))
        assertEquals(listOf(Said("GitHub", false)), w.fix(listOf(Said("git", true), Said("hub", false))))
    }

    @Test fun theClosestLevel() {
        assertEquals("high", Levels.nearest(listOf("low", "medium", "high"), "max"))
        assertEquals("", Levels.nearest(emptyList(), "high"))
    }

    @Test fun copilotIsTold() {
        assertEquals(Refusal.Kind.Copilot, Refusal.of("Forbidden: access denied", false, "github-copilot"))
        assertEquals(Refusal.Kind.Other, Refusal.of("Forbidden: access denied", false, "openai"))
    }
}
