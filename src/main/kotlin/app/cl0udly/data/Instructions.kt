package app.cl0udly.data

import app.cl0udly.Graph
import kotlinx.serialization.Serializable
import kotlinx.serialization.builtins.ListSerializer

/**
 * Custom instructions, as on the phone: the user's own words to the model with every message, in named sets
 * to switch between. One set is active, or none. What they say is the user's choice and responsibility; the
 * model and its provider still decide what they answer. AGENTS.md ("Your cl0udly") stays for project rules.
 */
object Instructions {
    @Serializable
    data class Set(val id: String, val name: String, val text: String)

    private val json = kotlinx.serialization.json.Json { ignoreUnknownKeys = true }

    fun sets(): List<Set> = Graph.prefs.instructionSets.takeIf { it.isNotBlank() }
        ?.let { runCatching { json.decodeFromString(ListSerializer(Set.serializer()), it) }.getOrNull() }.orEmpty()

    fun save(list: List<Set>) { Graph.prefs.instructionSets = json.encodeToString(ListSerializer(Set.serializer()), list) }

    /** Replaces the set with the same id in place, or adds it at the end. */
    fun upsert(s: Set) {
        val l = sets()
        save(if (l.any { it.id == s.id }) l.map { if (it.id == s.id) s else it } else l + s)
    }

    fun remove(id: String) {
        save(sets().filter { it.id != id })
        if (Graph.prefs.activeInstructions == id) Graph.prefs.activeInstructions = ""
    }

    fun newId() = "s" + System.currentTimeMillis().toString(36)

    fun active(): Set? {
        val p = Graph.prefs
        if (!p.instructionsOn) return null
        return sets().firstOrNull { it.id == p.activeInstructions }?.takeIf { it.text.isNotBlank() }
    }

    fun block(): String? = active()?.let {
        "The user's own instructions for every reply (from their settings, their choice):\n" + it.text.trim() // i18n-ignore
    }
}
