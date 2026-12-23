package app.cl0udly.data

import app.cl0udly.Graph
import app.cl0udly.api.OcJson
import com.sun.net.httpserver.HttpExchange
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonArray
import kotlinx.serialization.json.putJsonObject
import java.security.MessageDigest
import java.security.SecureRandom

/**
 * The "cl0udly" MCP server: [AppControl]'s three tools for the OpenCode server on this computer. It answers on the
 * loopback port of [ToolCallFix] under /mcp and only to a caller with the token, since any program (and any web
 * page) on the computer can reach localhost.
 */
object AppBridge {
    const val NAME = "cl0udly"
    val TOOLS = AppControl.TOOLS.map { "${NAME}_$it" }

    private val token: String
        get() = Graph.prefs.appToken.ifBlank {
            ByteArray(24).also { SecureRandom().nextBytes(it) }.joinToString("") { "%02x".format(it) }.also { Graph.prefs.appToken = it }
        }

    /** The agent of this very computer's server has the tools; another computer's server has its own app. */
    fun on() = Graph.prefs.remoteUrl.isBlank() && ToolCallFix.running

    /** Puts the server into OpenCode's config; writes only when something changed. */
    suspend fun register() {
        if (!on()) return
        val url = "http://127.0.0.1:${ToolCallFix.port()}/mcp"
        val cur = (Graph.api.config()["mcp"] as? JsonObject)?.get(NAME) as? JsonObject
        fun JsonObject.s(k: String) = (this[k] as? JsonPrimitive)?.contentOrNull
        if (cur != null && cur.s("url") == url && cur.s("enabled") != "false" && (cur["headers"] as? JsonObject)?.s("Authorization") == "Bearer $token") return
        Graph.api.patchGlobalConfig(buildJsonObject {
            putJsonObject("mcp") {
                putJsonObject(NAME) {
                    put("type", "remote"); put("url", url); put("enabled", true); put("oauth", false)
                    putJsonObject("headers") { put("Authorization", "Bearer $token") }
                }
            }
        })
        runCatching { Graph.api.mcpConnect(NAME) }
    }

    // ---------- the question on the screen ----------

    /** What the agent may not do by itself: the user answers in the app, and no answer in a minute is a no. */
    class Ask(val what: String, val detail: String, val answer: CompletableDeferred<Boolean>)
    val asking = MutableStateFlow<Ask?>(null)
    private val turn = Mutex()

    private suspend fun allowed(what: String, detail: String): Boolean = turn.withLock {
        val a = Ask(what, detail, CompletableDeferred())
        asking.value = a
        if (!Desktop.focused && Graph.prefs.notifyPermission) Desktop.notify(I18n.t("cl0udly needs your OK"), I18n.t(what))
        // OpenCode gives a tool a minute: the answer has to be there before that
        try { withTimeoutOrNull(55_000) { a.answer.await() } == true } finally { if (asking.value === a) asking.value = null }
    }

    // ---------- HTTP and MCP (JSON answers only, as on the phone) ----------

    fun serve(ex: HttpExchange) {
        val said = ex.requestHeaders.getFirst("Authorization").orEmpty()
        if (!MessageDigest.isEqual(said.toByteArray(), "Bearer $token".toByteArray())) return ex.sendResponseHeaders(401, -1)
        if (ex.requestMethod != "POST") { ex.responseHeaders.add("Allow", "POST"); return ex.sendResponseHeaders(405, -1) }
        val body = ex.requestBody.readNBytes(1 shl 20).decodeToString()
        val reply = runCatching { rpc(body) }.getOrElse { error(JsonNull, -32700, it.message ?: "parse error") } // i18n-ignore
            ?: return ex.sendResponseHeaders(202, -1)
        val out = reply.toString().toByteArray()
        ex.responseHeaders.add("Content-Type", "application/json")
        ex.sendResponseHeaders(200, out.size.toLong())
        ex.responseBody.use { it.write(out) }
    }

    private fun rpc(text: String): JsonElement? {
        val el = OcJson.parseToJsonElement(text)
        return if (el is JsonArray) el.mapNotNull { one(it.jsonObject) }.takeIf { it.isNotEmpty() }?.let(::JsonArray) else one(el.jsonObject)
    }

    private fun result(id: JsonElement, r: JsonObject) = buildJsonObject { put("jsonrpc", "2.0"); put("id", id); put("result", r) }
    private fun error(id: JsonElement, code: Int, msg: String) = buildJsonObject {
        put("jsonrpc", "2.0"); put("id", id); putJsonObject("error") { put("code", code); put("message", msg) }
    }

    private fun one(req: JsonObject): JsonObject? {
        val id = req["id"] ?: return null // a notification: nothing to answer
        val params = req["params"] as? JsonObject ?: JsonObject(emptyMap())
        return when (req["method"]?.jsonPrimitive?.content) {
            "initialize" -> result(id, buildJsonObject {
                put("protocolVersion", params["protocolVersion"] ?: JsonPrimitive("2025-03-26"))
                putJsonObject("capabilities") { putJsonObject("tools") { put("listChanged", false) } }
                putJsonObject("serverInfo") { put("name", "cl0udly"); put("version", "1.0") }
                put("instructions", "The settings of cl0udly, the app the user talks to you in.") // i18n-ignore
            })
            "ping" -> result(id, JsonObject(emptyMap()))
            "tools/list" -> result(id, buildJsonObject {
                put("tools", buildJsonArray { tools.forEach { t -> add(buildJsonObject { put("name", t.name); put("description", t.desc); put("inputSchema", t.schema) }) } })
            })
            "tools/call" -> {
                val name = params["name"]?.jsonPrimitive?.content
                val t = tools.firstOrNull { it.name == name } ?: return error(id, -32602, "Unknown tool: $name") // i18n-ignore
                val args = params["arguments"] as? JsonObject ?: JsonObject(emptyMap())
                val (text, bad) = runCatching { runBlocking { t.run(args) } to false }.getOrElse { (it.message ?: it.toString()) to true }
                result(id, buildJsonObject {
                    putJsonArray("content") { add(buildJsonObject { put("type", "text"); put("text", text) }) }
                    if (bad) put("isError", true)
                })
            }
            else -> error(id, -32601, "Method not found") // i18n-ignore
        }
    }

    private class Tool(val name: String, val desc: String, val schema: JsonObject, val run: suspend (JsonObject) -> String)

    private fun schema(required: List<String>, vararg props: Pair<String, String>) = buildJsonObject {
        put("type", "object")
        putJsonObject("properties") { props.forEach { (k, d) -> putJsonObject(k) { put("type", "string"); put("description", d) } } }
        if (required.isNotEmpty()) putJsonArray("required") { required.forEach { add(JsonPrimitive(it)) } }
    }

    private fun JsonObject.arg(k: String) = (this[k] as? JsonPrimitive)?.contentOrNull

    // i18n-ignore-start
    private val tools = listOf(
        Tool(AppControl.READ, "List cl0udly's own settings (the app you live in): name, where it is, current value, allowed values, and the app's sections. Call it before changing or showing one you don't know the id of.",
            schema(emptyList(), "about" to "Optional words to narrow the list, e.g. \"text size\"")) { a -> AppControl.describe(a.arg("about").orEmpty()) },
        Tool(AppControl.CHANGE, "Change one of cl0udly's own settings when the user asks for it. They see it in the chat as a row with a live switch.",
            schema(listOf("setting", "value"), "setting" to "Its id, e.g. text_size", "value" to "The new value: on or off for a switch, else one of its values")) { a ->
            AppControl.change(a.arg("setting") ?: error("setting is required"), a.arg("value") ?: error("value is required"), ::allowed)
        },
        Tool(AppControl.SHOW, "Show the user one of cl0udly's settings with its live switch, or a button to one of its sections, right in the chat. For \"where is…\" and \"how do I turn on…\".",
            schema(listOf("what"), "what" to "The setting's id or the section's name")) { a -> AppControl.show(a.arg("what") ?: error("what is required")) },
    )
    // i18n-ignore-end
}
