package app.cl0udly.data

/**
 * Git for the chat's folder without a terminal: the branch, what changed, commit, pull, push and the
 * last commits. Commands run where the agent works (on the phone inside Ubuntu), with no prompts: a push
 * that needs a password fails with git's own message instead of hanging. The same on both apps.
 * While signed in to GitHub the token goes in as a per-command header for github.com (see [GitHub.token]).
 */
object Git {
    class Status(val repo: Boolean, val branch: String, val ahead: Int, val behind: Int, val files: List<Pair<String, String>>, val error: String? = null)

    /** GitHub's token as a request header for github.com only, so https push/pull/clone never ask for a password. */
    private fun authArgs(): List<String> {
        val token = GitHub.token ?: return emptyList()
        val basic = java.util.Base64.getEncoder().encodeToString("x-access-token:$token".toByteArray(Charsets.UTF_8))
        return listOf("-c", "http.https://github.com/.extraheader=AUTHORIZATION: basic $basic")
    }

    /** git with [args] in [dir]: (exit code, output). */
    suspend fun run(dir: String, vararg args: String): Pair<Int, String> = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
        runCatching {
            val pb = ProcessBuilder(listOf("git", "-c", "core.quotepath=off") + authArgs() + args).directory(java.io.File(dir)).redirectErrorStream(true)
            pb.environment()["GIT_TERMINAL_PROMPT"] = "0"
            val p = pb.start()
            val out = p.inputStream.bufferedReader().readText()
            if (!p.waitFor(120, java.util.concurrent.TimeUnit.SECONDS)) { p.destroyForcibly(); -1 to "git took too long" } else p.exitValue() to out
        }.getOrElse { -1 to (it.message ?: "git didn't start") }
    }

    suspend fun status(dir: String): Status {
        val (code, out) = run(dir, "status", "--porcelain=v1", "-b")
        if (code != 0) return Status(false, "", 0, 0, emptyList(), out.trim().takeIf { !it.contains("not a git repository") }) // i18n-ignore
        val lines = out.lines().filter { it.isNotBlank() }
        val head = lines.firstOrNull { it.startsWith("## ") }?.removePrefix("## ").orEmpty()
        val branch = head.substringBefore("...").substringBefore(" ").ifBlank { "HEAD" }
        val ahead = Regex("ahead (\\d+)").find(head)?.groupValues?.get(1)?.toInt() ?: 0
        val behind = Regex("behind (\\d+)").find(head)?.groupValues?.get(1)?.toInt() ?: 0
        val files = lines.filterNot { it.startsWith("## ") }.map { l ->
            val code2 = l.take(2)
            val kind = when {
                code2 == "??" -> "new"
                'D' in code2 -> "deleted"
                'A' in code2 -> "added"
                'R' in code2 -> "renamed"
                else -> "changed"
            }
            l.drop(3).substringAfter(" -> ") to kind
        }
        return Status(true, branch, ahead, behind, files)
    }

    /** Everything changed goes into one commit with [message]. */
    suspend fun commitAll(dir: String, message: String): Pair<Int, String> {
        val add = run(dir, "add", "-A")
        if (add.first != 0) return add
        return run(dir, "commit", "-m", message)
    }

    suspend fun push(dir: String) = run(dir, "push")
    suspend fun pull(dir: String) = run(dir, "pull", "--ff-only")
    suspend fun init(dir: String) = run(dir, "init")
    suspend fun log(dir: String): List<String> = run(dir, "log", "--oneline", "-n", "12").let { (c, o) -> if (c == 0) o.lines().filter { it.isNotBlank() } else emptyList() }
    suspend fun diffStat(dir: String): String = run(dir, "diff", "--stat").second.trim()

    /** A first try at a message from the changed files, for the user to edit. */
    fun suggest(s: Status): String = when {
        s.files.isEmpty() -> ""
        s.files.size == 1 -> "Update " + s.files[0].first.substringAfterLast('/')
        else -> "Update " + s.files.take(3).joinToString(", ") { it.first.substringAfterLast('/') } + (if (s.files.size > 3) " and ${s.files.size - 3} more" else "")
    }
}
