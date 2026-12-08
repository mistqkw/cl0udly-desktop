package app.cl0udly.data

import app.cl0udly.Graph
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonArray
import kotlinx.serialization.json.putJsonObject

/**
 * Pollinations, as on the phone. It used to be the no-account fallback when OpenCode Zen's free tier
 * was capped, but since November 2026 it refuses any prompt over 16,000 characters without a key, and
 * OpenCode's own prompt with its tools is longer: every message, even "hi", came back with a 413.
 * Installs that have it are switched off (retire).
 */
object FreeModels {
    const val POLLINATIONS_ID = "pollinations"

    /** Switches Pollinations off; a chat model set to it moves to another free one, or to none. */
    suspend fun retire() {
        val prov = (Graph.api.config()["provider"] as? JsonObject)?.get(POLLINATIONS_ID) ?: return
        val off = (Graph.api.config()["disabled_providers"] as? kotlinx.serialization.json.JsonArray)?.mapNotNull { (it as? JsonPrimitive)?.content }.orEmpty()
        if (POLLINATIONS_ID in off || prov !is JsonObject) return
        Graph.api.patchGlobalConfig(buildJsonObject { putJsonArray("disabled_providers") { (off + POLLINATIONS_ID).forEach { add(JsonPrimitive(it)) } } })
        runCatching { Graph.api.disposeAll() }
        Graph.hub.loadModels()
        val p = Graph.prefs
        if (p.providerId != POLLINATIONS_ID) return
        val next = Limits.nextFree()
        if (next != null) { p.providerId = next.provider.id; p.modelId = next.model.id; p.variant = "" } else { p.providerId = ""; p.modelId = "" }
        Graph.hub.toasts.tryEmit("Pollinations no longer works without a key. " + (next?.let { "Switched to ${it.label}." } ?: "Pick another model.")) // i18n-ignore
    }

    /** Through ToolCallFix on this computer; another computer's server can't reach our localhost. */
    private fun base() = if (Graph.prefs.remoteUrl.isBlank()) ToolCallFix.baseUrl(POLLINATIONS_ID) else ToolCallFix.upstream.getValue(POLLINATIONS_ID)

    /** Pollinations added before the proxy points straight at it: move it over. */
    suspend fun routeThroughFix() {
        val opts = (Graph.api.config()["provider"] as? JsonObject)?.get(POLLINATIONS_ID)?.let { it as? JsonObject }?.get("options") as? JsonObject ?: return
        if ((opts["baseURL"] as? JsonPrimitive)?.content == base()) return
        Graph.api.patchGlobalConfig(buildJsonObject {
            putJsonObject("provider") { putJsonObject(POLLINATIONS_ID) { putJsonObject("options") { put("baseURL", base()); put("apiKey", "anonymous") } } }
        })
        runCatching { Graph.api.disposeAll() }
    }

}
