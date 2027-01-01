package app.cl0udly

import app.cl0udly.data.AgentSettings
import kotlin.test.Test
import kotlin.test.assertEquals

class AgentTest {
    @Test
    fun planAndBuildSwitchIntoEachOther() {
        assertEquals("plan", AgentSettings.nextMode("build"))
        assertEquals("build", AgentSettings.nextMode("plan"))
    }

    @Test
    fun anyOtherAgentGoesToPlan() {
        assertEquals("plan", AgentSettings.nextMode("review"))
        assertEquals("plan", AgentSettings.nextMode(""))
    }
}
