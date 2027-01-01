package app.cl0udly.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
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
import app.cl0udly.ui.kit.Txt
import app.cl0udly.ui.kit.hoverTap
import app.cl0udly.ui.theme.Oc
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** This build's version; the "what's new" window and the update check go by it. */
const val APP_VERSION = "0.0.1 beta-9"

/** What each version brought, said simply, like on the phone. Add a line per feature when it lands. */
private val NOTES: Map<String, List<String>> = mapOf(
    "0.0.1 beta-9" to listOf(
        "Plan and Build: switch with the chip on the input or Shift+Tab. In Plan the agent reads and proposes, and changes nothing",
        "Sign in to GitHub in the Git window: enter the code on github.com/login/device; the token stays in the vault and git uses it",
        "Review changes before keeping them: Keep or Undo each changed file in the Changes panel",
        "A vault that keeps sign-ins, memory and rules safe, and Backup: save everything to a zip in Downloads or restore it, in Settings, Account",
        "Import skills from a .zip or .skill archive, a .md file or a folder, in Settings, Capabilities",
        "Make your own language: Settings, Language opens a chat where the agent translates cl0udly, and the language shows in the list by itself",
    ),
    "0.0.1 beta-8" to listOf(
        "Speak, and it writes: your speech becomes text right on the computer, while you talk, on Linux, Windows and macOS. Click the microphone and download your language, about 30 MB",
        "A dictionary of your own: names come out written the way you want. Settings, General, Dictation",
        "How deep the players think: Low, Medium, High, Max, or Auto for the whole orchestra. Settings, Orchestra",
        "Happy New Year: until 7 January, click the greeting on the home screen and see your 2026 with cl0udly",
        "Fixed: Copilot now says why it refuses and where to turn it on",
    ),
    "0.0.1 beta-7" to listOf(
        "An orchestra: a big task is split between the Scout, the Builder and the Checker, and the score in the chat shows who worked and when. Settings, Orchestra",
        "Pictures: ask for a photo, a logo or a wallpaper and it appears in the chat, for free",
        "A message sent while it works can wait its turn, go in now, or stop the task and take its place",
        "Your own picture behind the chat, and a time limit for commands that hang",
        "It repairs itself: a mistake in OpenCode's settings, a damaged database, a full disk",
        "Fixed: a message sent again showed twice, silent free models are swapped after 45 seconds, and the card says why a model refused",
    ),
    "0.0.1 beta-6" to listOf(
        "What to do next: when the work is done, the cloud on the input offers the next step. Tab writes it in, the arrow sends it",
        "Ask for a setting in a chat, like \"make the text bigger\": cl0udly changes it, and the switch is right there",
        "Watch it write: a file appears line by line, the plan stands in the chat, code has clear colors",
        "Find in chat (Ctrl+F), and the whole chat saved as Markdown",
        "Built-in skills for websites, 3D and web animation, and one that reads your past chats",
        "Limits of ChatGPT, Claude and Copilot for the model in use",
        "Chess with the cloud, simpler settings and menus, a welcome on first launch",
        "Fixed: replies that never started, chats that vanished after a slow answer, files lost on edit and retry, long chats that stopped, Stop that didn't react at once",
    ),
    "0.0.1 beta-5" to listOf(
        "Winter look: snow on the input, winter icons, a New Year countdown; Settings turns off any part of it",
        "Talk to the agent while it works: a message sent mid-task is picked up after the current step",
        "Reasoning levels from Low to Max, and Test levels keeps the ones your model really takes",
        "Draw on a picture or crop it before sending: the pencil on an attached picture",
        "Memory graph in districts, one area per topic",
        "Fixed: messages shown twice, the server not starting on some Windows computers, no models on first start",
    ),
    "0.0.1 beta-4" to listOf(
        "Go limits come from opencode.ai: the same percents as the console",
        "Sending is smooth: no jumps with text or pictures, the reply types out evenly",
        "Your message goes to the top with room below for the reply, like in Claude",
        "New look: Alternative Claude",
    ),
    "0.0.1 beta-3" to listOf(
        "Major bug fix: error 413 with Pollinations, copying Russian text on Wayland, Ctrl+, typing a comma",
        "A right-click menu on messages and chats",
        "Chats grouped by day, state or folder, a small + menu",
        "A Files button under a reply; folder and branch above the input in code chats",
        "Hold the mic to dictate; code wrap, + and − in changes, text size",
        "Scheduled tasks, your own server, agent editing, profiles, integrations, plots",
        "The new things are in Settings → Layout, each one can be turned off",
    ),
    "0.0.1 beta-2" to listOf(
        "New look: a night sky with pixel clouds, and a new launch screen",
        "Search (Ctrl+K) finds words inside messages and in memory",
        "A speaker under each reply reads it aloud",
        "A card says when the server or the internet is gone; a stopped server restarts on a click",
        "The cloud reacts when a reply is done or fails",
        "The sidebar rows can be reordered in Settings → Appearance",
        "Code in replies is highlighted, with line numbers; a deleted chat can be brought back",
        "Fixed: the \"OK\" error with GitHub Copilot, broken replies from GPT-OSS, the chat jumping down when you scroll up",
    ),
    "0.0.1 beta-1" to listOf(
        "cl0udly on the computer: chats, Code with projects, a terminal, a browser and files side by side",
        "Chats and memory move between the phone and the computer by themselves when you're home",
        "Remember this? cards: the agent offers what it heard about you, you decide",
        "Sub-agents work as a team: add them in the model picker, they know the whole conversation",
        "Memory as a graph in the sidebar, plus import and export (a memory zip from Claude works too)",
        "OpenCode updates itself, and you can go back to the previous version in Settings → Server",
        "Russian and English: pick it in Settings → General",
    ),
)

/**
 * After an update: a small window "Updated to v…" with what's new, once per version. While a newer
 * release waits on GitHub, a bar at the bottom says so; a click opens its page.
 */
@Composable
fun WhatsNewHost() {
    val p = Graph.prefs
    val c = Oc.c
    var newer by remember { mutableStateOf<Pair<String, String>?>(null) }
    LaunchedEffect(Unit) { newer = withContext(Dispatchers.IO) { latestRelease() } }
    newer?.let { (tag, url) ->
        Box(Modifier.fillMaxWidth().padding(bottom = 92.dp), contentAlignment = Alignment.BottomCenter) {
            Row(
                Modifier.clip(CircleShape).background(c.surfaceHigh).border(1.dp, c.border, CircleShape).hoverTap(CircleShape) { Nav.openUrl(url) }.padding(horizontal = 16.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(Modifier.size(7.dp).clip(CircleShape).background(c.accent))
                Spacer(Modifier.width(10.dp))
                Txt("$tag is out", size = 14.sp)
                Spacer(Modifier.width(10.dp))
                Txt("Update", size = 14.sp, color = c.accent, weight = FontWeight.Medium)
            }
        }
    }
    if (p.ocNotice.isNotBlank()) {
        LaunchedEffect(p.ocNotice) { kotlinx.coroutines.delay(8000); p.ocNotice = "" }
        Box(Modifier.fillMaxWidth().padding(bottom = 140.dp), contentAlignment = Alignment.BottomCenter) {
            Row(
                Modifier.clip(CircleShape).background(c.surfaceHigh).border(1.dp, c.border, CircleShape).hoverTap(CircleShape) { p.ocNotice = "" }.padding(horizontal = 16.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(Modifier.size(7.dp).clip(CircleShape).background(c.ok))
                Spacer(Modifier.width(10.dp))
                Txt("OpenCode updated to ${p.ocNotice}", size = 14.sp)
            }
        }
    }
    if (p.seenVersion == APP_VERSION) { StorageOffer(); return }
    val lines = NOTES[APP_VERSION]
    if (lines.isNullOrEmpty()) { LaunchedEffect(Unit) { p.seenVersion = APP_VERSION }; return }
    androidx.compose.ui.window.Dialog(onDismissRequest = { p.seenVersion = APP_VERSION }) {
        Column(Modifier.width(500.dp).clip(Oc.round(16.dp)).background(c.surface).border(1.dp, c.border, Oc.round(16.dp)).verticalScroll(androidx.compose.foundation.rememberScrollState()).padding(24.dp)) {
            Txt("Updated to v$APP_VERSION", size = 20.sp, weight = FontWeight.SemiBold, family = Oc.heading)
            Txt("What's new", size = 14.sp, color = c.textDim, modifier = Modifier.padding(top = 4.dp, bottom = 14.dp))
            // the octopus of this version's picture shows the new things itself
            if (APP_VERSION == "0.0.1 beta-8") { OctopusDemo(); Spacer(Modifier.height(14.dp)) }
            lines.forEach { l -> Txt(l, size = 14.sp, lineHeight = 20.sp, modifier = Modifier.padding(vertical = 5.dp)) }
            Spacer(Modifier.height(18.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) { Button("Nice") { p.seenVersion = APP_VERSION } }
        }
    }
}

/** The newest release on GitHub when it's newer than this build: (tag, page), or null (also when GitHub can't be reached). */
private fun latestRelease(): Pair<String, String>? = runCatching {
    val req = okhttp3.Request.Builder().url("https://api.github.com/repos/mistqkw/cl0udly-desktop/releases?per_page=5")
        .header("Accept", "application/vnd.github+json").header("User-Agent", "cl0udly").build()
    val body = Graph.api.http.newCall(req).execute().use { if (!it.isSuccessful) return null; it.body.string() }
    val arr = kotlinx.serialization.json.Json.parseToJsonElement(body) as kotlinx.serialization.json.JsonArray
    arr.mapNotNull { e ->
        val o = e as? kotlinx.serialization.json.JsonObject ?: return@mapNotNull null
        val tag = (o["tag_name"] as? kotlinx.serialization.json.JsonPrimitive)?.content ?: return@mapNotNull null
        val url = (o["html_url"] as? kotlinx.serialization.json.JsonPrimitive)?.content ?: return@mapNotNull null
        (tag to url).takeIf { newer(tag, APP_VERSION) }
    }.firstOrNull()
}.getOrNull()

private fun newer(a: String, b: String): Boolean {
    fun key(v: String): List<Int> {
        val m = Regex("""(\d+)\.(\d+)(?:\.(\d+))?(?:[\s._-]*(alpha|beta|rc)[\s._-]*(\d+)?)?""", RegexOption.IGNORE_CASE).find(v) ?: return listOf(0, 0, 0, 0, 0)
        val stage = when (m.groupValues[4].lowercase()) { "alpha" -> 0; "beta" -> 1; "rc" -> 2; else -> 3 }
        return listOf(m.groupValues[1].toInt(), m.groupValues[2].toInt(), m.groupValues[3].toIntOrNull() ?: 0, stage, m.groupValues[5].toIntOrNull() ?: 0)
    }
    val ka = key(a); val kb = key(b)
    for (i in ka.indices) if (ka[i] != kb[i]) return ka[i] > kb[i]
    return false
}

/**
 * Once per version (and once a month), after the what's new window: when the server's folder holds
 * more than a gigabyte that can go (download caches, the previous OpenCode, undo history), cl0udly offers
 * to free it. Some users had 11 GB in there.
 */
@Composable
private fun StorageOffer() {
    val p = Graph.prefs
    val c = Oc.c
    var use by remember { mutableStateOf<app.cl0udly.runtime.RuntimeController.Use?>(null) }
    val st by Graph.runtime.state.collectAsState()
    val running = st is app.cl0udly.runtime.RuntimeState.Running
    LaunchedEffect(running) {
        if (!running) return@LaunchedEffect
        val month = 30L * 24 * 3600 * 1000
        if (p.storageChecked == APP_VERSION && System.currentTimeMillis() - (p.storageCheckedAt.toLongOrNull() ?: 0L) < month) return@LaunchedEffect
        kotlinx.coroutines.delay(8000)
        val u = withContext(Dispatchers.IO) { Graph.runtime.measure() }
        p.storageChecked = APP_VERSION; p.storageCheckedAt = System.currentTimeMillis().toString()
        if (u.freeable + u.snapshots > 1_000_000_000L) use = u
    }
    val u = use ?: return
    var undo by remember { mutableStateOf(u.snapshots > 500_000_000L) }
    var busy by remember { mutableStateOf(false) }
    val scope = androidx.compose.runtime.rememberCoroutineScope()
    androidx.compose.ui.window.Dialog(onDismissRequest = { if (!busy) use = null }) {
        Column(Modifier.width(460.dp).clip(Oc.round(16.dp)).background(c.surface).border(1.dp, c.border, Oc.round(16.dp)).padding(24.dp)) {
            Txt(app.cl0udly.data.I18n.t("cl0udly takes") + " " + human(u.total), size = 20.sp, weight = FontWeight.SemiBold, family = Oc.heading)
            Txt("Most of it can go without touching your chats, projects or settings:", size = 14.sp, color = c.textDim, modifier = Modifier.padding(top = 4.dp, bottom = 14.dp))
            @Composable fun line(label: String, b: Long) {
                if (b <= 0) return
                Row(Modifier.fillMaxWidth().padding(vertical = 5.dp)) { Txt(label, size = 14.sp, modifier = Modifier.weight(1f)); Txt(human(b), size = 14.sp, color = c.textDim) }
            }
            line("Download caches", u.caches)
            line("Previous OpenCode", u.previous)
            if (u.snapshots > 0) Row(Modifier.fillMaxWidth().padding(vertical = 5.dp), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Txt(app.cl0udly.data.I18n.t("Undo history") + ", " + human(u.snapshots), size = 14.sp)
                    Txt("past edits can't be undone after", size = 12.sp, color = c.textDim)
                }
                Switch(undo) { undo = it }
            }
            Txt("Settings, Server shows it any time.", size = 12.sp, color = c.textDim, modifier = Modifier.padding(top = 10.dp))
            Spacer(Modifier.height(18.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                Button("Not now", primary = false) { if (!busy) use = null }
                Spacer(Modifier.width(8.dp))
                val n = u.freeable + if (undo) u.snapshots else 0
                Button(if (busy) app.cl0udly.data.I18n.t("Freeing…") else app.cl0udly.data.I18n.t("Free") + " " + human(n)) {
                    if (busy) return@Button
                    busy = true
                    Graph.scope.launch {
                        Graph.runtime.free(undo)
                        Graph.hub.toasts.tryEmit(app.cl0udly.data.I18n.t("Freed") + " " + human(n))
                        busy = false; use = null
                    }
                }
            }
        }
    }
}
