package app.cl0udly.data

import app.cl0udly.api.MessageWithParts
import app.cl0udly.api.obj
import app.cl0udly.api.str
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** A whole chat as one Markdown file, to keep, send or open anywhere (#37). */
object ChatExport {
    private val EDITS = setOf("edit", "write", "apply_patch", "patch", "multiedit")

    /**
     * Your messages and the replies in order, a heading for each side with its time; what the agent ran and changed
     * stands as short quoted lines, without the output. Thinking and the app's own hidden notes stay out.
     */
    fun markdown(title: String, list: List<MessageWithParts>, you: String = "You", agent: String = "cl0udly", attached: String = "Attached", edited: String = "Edited"): String = buildString {
        append("# ").append(title.ifBlank { "Chat" }).append("\n")
        val time = SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.US)
        var side: String? = null
        list.forEach { m ->
            if (m.info.isSummary) return@forEach
            val body = m.parts.mapNotNull { p ->
                when (p.type) {
                    "text" -> when {
                        parseAttached(p.text) != null -> "> $attached: " + parseAttached(p.text)!!.first
                        p.raw.str("synthetic") == "true" -> null
                        else -> p.text.trim()
                    }
                    "file" -> "> $attached: " + (p.raw.str("filename") ?: "file")
                    "tool" -> p.raw.obj("state")?.obj("input")?.let { input ->
                        when (p.raw.str("tool")) {
                            "bash" -> input.str("command")?.let { "> `" + it.lineSequence().first().take(200).replace("`", "'") + "`" }
                            in EDITS -> input.str("filePath")?.let { "> $edited: $it" }
                            else -> null
                        }
                    }
                    else -> null
                }?.ifBlank { null }
            }
            if (body.isEmpty()) return@forEach
            // a reply is many messages, one per step: one heading for all of them
            val who = if (m.info.isUser) you else agent
            if (who != side || m.info.isUser) {
                append("\n## ").append(who)
                if (m.info.time.created > 0) append(", ").append(time.format(Date(m.info.time.created)))
                append("\n")
            }
            side = who
            append("\n").append(body.fold("") { a, b -> if (a.isEmpty()) b else a + (if (a.lastLine().startsWith("> ") && b.startsWith("> ")) "\n" else "\n\n") + b }).append("\n")
        }
    }

    private fun String.lastLine() = substringAfterLast('\n')

    /** The phone puts small text files into the message itself, under this heading: (name, path) of one. */
    private fun parseAttached(text: String): Pair<String, String?>? {
        if (!text.startsWith("<attached-file ")) return null // i18n-ignore
        val head = text.substringBefore("/>")
        fun attr(k: String) = Regex("$k=\"([^\"]*)\"").find(head)?.groupValues?.get(1)
        return (attr("name") ?: "file") to attr("path")
    }
}
