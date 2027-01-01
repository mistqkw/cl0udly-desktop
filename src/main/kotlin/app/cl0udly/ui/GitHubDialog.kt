package app.cl0udly.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.runtime.collectAsState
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
import app.cl0udly.data.Desktop
import app.cl0udly.data.GitHub
import app.cl0udly.ui.kit.Txt
import app.cl0udly.ui.theme.Oc
import kotlinx.coroutines.launch

/** Sign in with GitHub: a code for github.com/login/device, then git is set up and the token goes to the vault. */
@Composable
fun GitHubDialog(onClose: () -> Unit) {
    val c = Oc.c
    val state by GitHub.state.collectAsState()
    val login = Graph.prefs.githubLogin
    var copied by remember { mutableStateOf("") }
    fun dismiss() { GitHub.cancel(); onClose() }
    androidx.compose.ui.window.Dialog(onDismissRequest = { dismiss() }) {
        Column(
            Modifier.width(480.dp).heightIn(max = 640.dp).clip(Oc.round(16.dp)).background(c.surface).border(1.dp, c.border, Oc.round(16.dp))
                .verticalScroll(rememberScrollState()).padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Txt("GitHub", size = 18.sp, weight = FontWeight.SemiBold, family = Oc.heading, raw = true)
            when (val s = state) {
                is GitHub.State.Working -> {
                    Txt(s.step, size = 14.sp)
                    if (s.log.isNotBlank()) Txt(s.log, size = 12.sp, color = c.textDim, family = Oc.mono, maxLines = 4, raw = true)
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                        Button("Cancel", primary = false) { GitHub.cancel() }
                    }
                }
                is GitHub.State.Code -> {
                    LaunchedEffect(s.userCode) {
                        copied = ""
                        Desktop.open(s.url)
                    }
                    Txt("GitHub opened in your browser. Paste or type the code there and approve. This screen continues by itself.", size = 14.sp, color = c.textDim)
                    Box(
                        Modifier.fillMaxWidth().clip(Oc.round(12.dp)).background(c.surfaceHigh).border(1.dp, c.border, Oc.round(12.dp)).padding(vertical = 18.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Txt(s.userCode, size = 34.sp, weight = FontWeight.SemiBold, family = Oc.mono, raw = true)
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                        Button(if (copied == s.userCode) "Code copied" else "Copy code") { copyText(s.userCode); copied = s.userCode }
                        Button("Open GitHub", primary = false) { Desktop.open(s.url) }
                    }
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                        Button("Cancel", primary = false) { GitHub.cancel() }
                    }
                }
                is GitHub.State.Failed -> {
                    Txt(s.message, size = 14.sp, color = c.danger)
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End)) {
                        Button("Cancel", primary = false) { dismiss() }
                        Button("Try again") { Graph.scope.launch { GitHub.signIn() } }
                    }
                }
                else -> if (login.isNotBlank()) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Txt("Signed in as", size = 15.sp, color = c.textDim)
                        Spacer(Modifier.width(6.dp))
                        Txt("@$login", size = 15.sp, weight = FontWeight.Medium, raw = true)
                    }
                    val name = Graph.prefs.githubName
                    if (name.isNotBlank() && name != login) Txt(name, size = 13.sp, color = c.textDim, raw = true)
                    Txt("Sign in once. Then OpenCode can clone your repositories, edit them, commit, push and open pull requests as you, with no co-authors.", size = 14.sp, color = c.textDim)
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End)) {
                        Button("Sign out", primary = false) { Graph.scope.launch { GitHub.signOut() } }
                        Button("Close", primary = false) { dismiss() }
                    }
                } else {
                    Txt("Sign in once. Then OpenCode can clone your repositories, edit them, commit, push and open pull requests as you, with no co-authors.", size = 14.sp, color = c.textDim)
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End)) {
                        Button("Cancel", primary = false) { dismiss() }
                        Button("Sign in with GitHub") { Graph.scope.launch { GitHub.signIn() } }
                    }
                }
            }
        }
    }
}
