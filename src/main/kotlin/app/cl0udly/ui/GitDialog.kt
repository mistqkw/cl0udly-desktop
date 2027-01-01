package app.cl0udly.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.cl0udly.Graph
import app.cl0udly.data.Git
import app.cl0udly.ui.kit.Txt
import app.cl0udly.ui.theme.Oc
import kotlinx.coroutines.launch

/** Which chat's Git window is open (from the chat's menu). */
object GitUi {
    /** The chat whose folder it shows, or [dir] itself (Code before the first message). */
    var id by androidx.compose.runtime.mutableStateOf<String?>(null)
    var dir by androidx.compose.runtime.mutableStateOf<String?>(null)
    fun close() { id = null; dir = null }
}

/** Git for the chat's folder, as on the phone: branch, changed files, commit, pull, push, the last commits. */
@Composable
fun GitHost() {
    val id = GitUi.id ?: GitUi.dir ?: return
    val dir = GitUi.dir ?: Graph.hub.session(id)?.directory ?: return
    val c = Oc.c
    var st by remember(id) { mutableStateOf<Git.Status?>(null) }
    var log by remember(id) { mutableStateOf(emptyList<String>()) }
    var message by remember(id) { mutableStateOf("") }
    var busy by remember(id) { mutableStateOf<String?>(null) }
    var output by remember(id) { mutableStateOf("") }
    var showGithub by remember(id) { mutableStateOf(false) }
    suspend fun load() { st = Git.status(dir); log = Git.log(dir); if (message.isBlank()) message = st?.let { Git.suggest(it) }.orEmpty() }
    LaunchedEffect(id) { load() }
    fun act(name: String, block: suspend () -> Pair<Int, String>) {
        busy = name
        Graph.scope.launch { val (_, out) = block(); output = out.trim().takeLast(1500); load(); busy = null }
    }
    val box = Modifier.fillMaxWidth().clip(Oc.round(10.dp)).border(1.dp, c.border, Oc.round(10.dp)).padding(12.dp)
    androidx.compose.ui.window.Dialog(onDismissRequest = { GitUi.close() }) {
        Column(
            Modifier.width(600.dp).heightIn(max = 700.dp).clip(Oc.round(16.dp)).background(c.surface).border(1.dp, c.border, Oc.round(16.dp))
                .verticalScroll(rememberScrollState()).padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Txt("Git", size = 18.sp, weight = FontWeight.SemiBold, family = Oc.heading)
                Spacer(Modifier.weight(1f))
                val login = Graph.prefs.githubLogin
                Button(if (login.isNotBlank()) "@$login" else "GitHub", primary = false) { showGithub = true }
            }
            Txt(dir, size = 12.sp, color = c.textDim, family = Oc.mono, raw = true)
            val s = st
            when {
                s == null -> Txt("Looking…", size = 14.sp, color = c.textDim)
                !s.repo -> {
                    Txt(s.error ?: "This folder isn't a git repository yet.", size = 14.sp, color = c.textDim)
                    if (s.error == null) Button("Start a repository here") { act("init") { Git.init(dir) } }
                }
                else -> {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Txt(s.branch, size = 16.sp, raw = true)
                        Spacer(Modifier.width(10.dp))
                        Txt(listOfNotNull(if (s.ahead > 0) "${s.ahead} to push" else null, if (s.behind > 0) "${s.behind} to pull" else null).joinToString(", ").ifBlank { "up to date" }, size = 13.sp, color = c.textDim)
                    }
                    if (s.files.isEmpty()) Txt("No changes", size = 14.sp, color = c.textDim)
                    s.files.take(60).forEach { (f, kind) ->
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Txt(kind, size = 12.sp, color = when (kind) { "new", "added" -> c.ok; "deleted" -> c.danger; else -> c.textDim }, modifier = Modifier.width(70.dp))
                            Txt(f, size = 13.sp, maxLines = 1, family = Oc.mono, raw = true)
                        }
                    }
                    if (s.files.size > 60) Txt("and ${s.files.size - 60} more", size = 13.sp, color = c.textDim)
                    if (s.files.isNotEmpty()) Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                        Field(message, { message = it }, "What changed", box.weight(1f), size = 14)
                        Button(if (busy == "commit") "Committing…" else "Commit all", primary = message.isNotBlank()) {
                            if (busy == null && message.isNotBlank()) { act("commit") { Git.commitAll(dir, message.trim()) }; message = "" }
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(if (busy == "pull") "Pulling…" else "Pull", primary = false) { if (busy == null) act("pull") { Git.pull(dir) } }
                        Button(if (busy == "push") "Pushing…" else "Push", primary = s.ahead > 0) { if (busy == null) act("push") { Git.push(dir) } }
                        Button("Refresh", primary = false) { Graph.scope.launch { load() } }
                    }
                    if (output.isNotBlank()) Txt(output, size = 12.sp, color = c.textDim, family = Oc.mono, raw = true)
                    if (log.isNotEmpty()) {
                        Txt("Last commits", size = 13.sp, color = c.textDim, modifier = Modifier.padding(top = 6.dp))
                        log.forEach { Txt(it, size = 12.sp, maxLines = 1, family = Oc.mono, raw = true) }
                    }
                }
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) { Button("Close", primary = false) { GitUi.close() } }
            if (showGithub) GitHubDialog(onClose = { showGithub = false })
        }
    }
}
