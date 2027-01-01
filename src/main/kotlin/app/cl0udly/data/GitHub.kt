package app.cl0udly.data

import app.cl0udly.Graph
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.int
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.long
import okhttp3.FormBody
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.util.concurrent.TimeUnit

/**
 * GitHub sign-in on the desktop: a device code (like `gh auth login --web`), then git is set to the
 * account's name and noreply email and the token goes to the vault. Push, pull and clone over https use
 * the token through git's extraheader (see [Git]), so the token is never written into git config.
 */
object GitHub {
    /** GitHub CLI's public client id. */
    private const val CLIENT_ID = "178c6fc778ccc68e1d6a"
    private const val SCOPES = "repo read:org gist workflow" // i18n-ignore

    sealed interface State {
        data object Idle : State
        data class Code(val userCode: String, val url: String) : State
        data class Working(val step: String, val log: String = "") : State
        data object Done : State
        data class Failed(val message: String) : State
    }

    val state = MutableStateFlow<State>(State.Idle)
    private val http = OkHttpClient.Builder().connectTimeout(20, TimeUnit.SECONDS).readTimeout(30, TimeUnit.SECONDS).build()
    private val json = Json { ignoreUnknownKeys = true }

    private val tokenFile get() = File(File(Paths.data, "vault"), "github-token") // i18n-ignore

    val signedIn get() = Graph.prefs.githubLogin.isNotBlank()

    /** The token from the vault, only while signed in. */
    val token: String?
        get() = tokenFile.takeIf { it.isFile }?.let { runCatching { it.readText(Charsets.UTF_8).trim() }.getOrNull() }?.takeIf { it.isNotEmpty() && signedIn }

    private fun post(url: String, form: Map<String, String>): JsonObject {
        val body = FormBody.Builder().apply { form.forEach { (k, v) -> add(k, v) } }.build()
        val req = Request.Builder().url(url).post(body).header("Accept", "application/json").build()
        http.newCall(req).execute().use { r -> return json.parseToJsonElement(r.body?.string().orEmpty()).jsonObject }
    }

    private fun user(token: String): JsonObject {
        val req = Request.Builder().url("https://api.github.com/user").header("Authorization", "Bearer $token").header("Accept", "application/vnd.github+json").build() // i18n-ignore
        http.newCall(req).execute().use { r ->
            if (!r.isSuccessful) error("GitHub said ${r.code}")
            return json.parseToJsonElement(r.body?.string().orEmpty()).jsonObject
        }
    }

    private fun JsonObject.s(k: String) = this[k]?.jsonPrimitive?.takeIf { it.isString }?.content

    /** The whole sign-in: code → wait for confirmation → set up git and save the token. */
    suspend fun signIn() = withContext(Dispatchers.IO) {
        try {
            val dc = post("https://github.com/login/device/code", mapOf("client_id" to CLIENT_ID, "scope" to SCOPES))
            val device = dc.s("device_code") ?: error(dc.s("error_description") ?: "GitHub did not give a code")
            val code = dc.s("user_code")!!
            var interval = (dc["interval"]?.jsonPrimitive?.int ?: 5).coerceAtLeast(5)
            val until = System.currentTimeMillis() + (dc["expires_in"]?.jsonPrimitive?.long ?: 900) * 1000
            state.value = State.Code(code, dc.s("verification_uri") ?: "https://github.com/login/device")
            var token: String? = null
            while (token == null) {
                if (state.value !is State.Code) return@withContext   // cancelled
                if (System.currentTimeMillis() > until) error("The code expired. Try again.")
                delay(interval * 1000L)
                if (state.value !is State.Code) return@withContext   // cancelled while waiting
                val r = post("https://github.com/login/oauth/access_token", mapOf("client_id" to CLIENT_ID, "device_code" to device, "grant_type" to "urn:ietf:params:oauth:grant-type:device_code"))
                token = r.s("access_token")
                when (r.s("error")) {
                    null, "authorization_pending" -> {}
                    "slow_down" -> interval += 5
                    "access_denied" -> error("You declined the request on GitHub.")
                    "expired_token" -> error("The code expired. Try again.")
                    else -> if (token == null) error(r.s("error_description") ?: "GitHub sign-in failed")
                }
            }
            setup(token)
        } catch (e: java.io.IOException) {
            state.value = State.Failed("Could not reach GitHub")
        } catch (e: Exception) {
            state.value = State.Failed(e.message ?: "GitHub sign-in failed")
        }
    }

    private fun setup(token: String) {
        state.value = State.Working("Checking your account")
        val u = user(token)
        if (state.value !is State.Working) return   // cancelled
        val login = u.s("login") ?: error("No login in the GitHub answer")
        val id = u["id"]?.jsonPrimitive?.long ?: 0
        val name = u.s("name")?.takeIf { it.isNotBlank() } ?: login
        val email = "$id+$login@users.noreply.github.com"

        state.value = State.Working("Setting up git")
        if (exec(listOf("git", "--version"), timeoutSec = 15) == null) error("Git was not found. Install Git and try again.")
        val nameRes = git("config", "--global", "user.name", name)
        val emailRes = git("config", "--global", "user.email", email)
        if (nameRes == null || nameRes.first != 0 || emailRes == null || emailRes.first != 0) {
            val detail = (nameRes?.takeIf { it.first != 0 } ?: emailRes)?.second?.lineSequence()?.lastOrNull { it.isNotBlank() }.orEmpty()
            error("Could not set your git name and email" + detail.takeIf { it.isNotBlank() }?.let { ":\n$it" }.orEmpty())
        }

        // gh is optional: sign it in too when it is installed
        if (exec(listOf("gh", "--version"), timeoutSec = 15) != null) {
            exec(listOf("gh", "auth", "login", "--hostname", "github.com", "--git-protocol", "https", "--with-token"), timeoutSec = 60, stdin = token + "\n")
            exec(listOf("gh", "auth", "setup-git", "--hostname", "github.com"), timeoutSec = 60)
        }

        if (state.value !is State.Working) return   // cancelled
        state.value = State.Working("Saving your token")
        saveToken(token)
        Graph.prefs.githubLogin = login
        Graph.prefs.githubName = name
        Graph.prefs.githubAvatar = u.s("avatar_url").orEmpty()
        state.value = State.Done
    }

    private fun saveToken(token: String) {
        val f = tokenFile
        f.parentFile?.mkdirs()
        f.writeText(token, Charsets.UTF_8)
        runCatching { f.setReadable(false, false); f.setReadable(true, true); f.setWritable(true, true) }
    }

    fun cancel() { state.value = State.Idle }

    suspend fun signOut() = withContext(Dispatchers.IO) {
        runCatching { tokenFile.delete() }
        // gh's own sign-in and the helper gh setup-git added; git's name and email stay as they are
        if (exec(listOf("gh", "--version"), timeoutSec = 15) != null) {
            exec(listOf("gh", "auth", "logout", "--hostname", "github.com"), timeoutSec = 30, stdin = "")
        }
        val helper = git("config", "--global", "--get", "credential.https://github.com.helper")
        if (helper != null && helper.first == 0 && helper.second.contains("auth git-credential")) {
            git("config", "--global", "--unset-all", "credential.https://github.com.helper")
        }
        Graph.prefs.githubLogin = ""
        Graph.prefs.githubName = ""
        Graph.prefs.githubAvatar = ""
        state.value = State.Idle
    }

    private fun git(vararg args: String): Pair<Int, String>? = exec(listOf("git") + args, timeoutSec = 30)

    /** Runs [cmd] without a shell; null when it could not start (not installed). */
    private fun exec(cmd: List<String>, timeoutSec: Long = 60, stdin: String? = null): Pair<Int, String>? {
        val p = try { ProcessBuilder(cmd).redirectErrorStream(true).start() } catch (e: Exception) { return null }
        val out = StringBuilder()
        val reader = Thread {
            runCatching { p.inputStream.bufferedReader(Charsets.UTF_8).forEachLine { line -> synchronized(out) { out.appendLine(line) } } }
        }.apply { isDaemon = true; start() }
        runCatching { p.outputStream.use { if (stdin != null) it.write(stdin.toByteArray(Charsets.UTF_8)) } }
        if (!p.waitFor(timeoutSec, TimeUnit.SECONDS)) {
            p.destroyForcibly()
            return -1 to "took too long"
        }
        reader.join(1500)
        return p.exitValue() to synchronized(out) { out.toString().trim() }
    }
}
