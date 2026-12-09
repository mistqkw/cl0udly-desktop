package app.cl0udly.ui

import app.cl0udly.ui.theme.Mo

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicTextField
import app.cl0udly.ui.kit.Pop
import app.cl0udly.ui.kit.PopItem
import app.cl0udly.ui.kit.Side
import app.cl0udly.ui.kit.PopDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.cl0udly.Graph
import app.cl0udly.ui.kit.Ic
import app.cl0udly.ui.kit.Icon
import app.cl0udly.ui.kit.Txt
import app.cl0udly.ui.kit.hoverTap
import app.cl0udly.ui.theme.Looks
import app.cl0udly.ui.theme.Oc
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@Composable
fun Menu(open: Boolean, onDismiss: () -> Unit, side: Side = Side.Below, content: @Composable () -> Unit) = Pop(open, onDismiss, side) { content() }

@Composable
fun MenuItem(ic: Ic?, label: String, hint: String? = null, danger: Boolean = false, checked: Boolean = false, onClick: () -> Unit) =
    PopItem(label, ic, hint = hint, danger = danger, checked = checked, onClick = onClick)

/** The ☰ menu: Claude desktop's menu bar (File, Edit, View, Go, Help) folded into one button. */
@Composable
fun AppMenu(open: Boolean, onDismiss: () -> Unit) {
    val p = Graph.prefs
    Pop(open, onDismiss, minWidth = 140.dp) {
        PopItem("File", submenu = { close ->
            PopItem("New chat", Ic.Plus, hint = "Ctrl+N") { close(); onDismiss(); p.mode = "chat"; Nav.go(Screen.Home) }
            PopItem("Open folder…", Ic.Folder, hint = "Ctrl+O") { close(); onDismiss(); pickProject() }
            PopItem("Open file…", Ic.File, hint = "Ctrl+Shift+O") { close(); onDismiss(); Pickers.openFile() }
            PopDivider()
            PopItem("Settings", Ic.Settings, hint = "Ctrl+,") { close(); onDismiss(); Nav.settings = "general" }
            PopDivider()
            PopItem("Quit", hint = "Ctrl+Q") { close(); onDismiss(); Nav.quit() }
        })
        PopItem("View", submenu = { close ->
            PopItem("Sidebar", Ic.Sidebar, hint = "Ctrl+B", checked = p.sidebarOpen) { close(); onDismiss(); p.sidebarOpen = !p.sidebarOpen }
            PopItem("Context", Ic.Info, hint = "Ctrl+I", checked = Nav.pane == "context") { close(); onDismiss(); Nav.toggle("context") }
            PopItem("Terminal", Ic.Terminal, hint = "Ctrl+`", checked = Nav.pane == "terminal") { close(); onDismiss(); Nav.toggle("terminal") }
            PopItem("Changes", Ic.Diff, hint = "Ctrl+Shift+D", checked = Nav.pane == "diff") { close(); onDismiss(); Nav.toggle("diff") }
            PopItem("Browser", Ic.Globe, hint = "Ctrl+Shift+B", checked = Nav.pane == "browser") { close(); onDismiss(); Nav.toggle("browser") }
            PopItem("Files", Ic.Folder, hint = "Ctrl+Shift+E", checked = Nav.pane == "files") { close(); onDismiss(); Nav.toggle("files") }
            PopDivider()
            PopItem("Bigger text", hint = "Ctrl+=") { close(); onDismiss(); p.textSize = app.cl0udly.ui.stepText(p.textSize, 1) }
            PopItem("Smaller text", hint = "Ctrl+-") { close(); onDismiss(); p.textSize = app.cl0udly.ui.stepText(p.textSize, -1) }
        })
        PopItem("Go", submenu = { close ->
            PopItem("Back", Ic.Back, hint = "Ctrl+[", enabled = Nav.canBack) { close(); onDismiss(); Nav.back() }
            PopItem("Forward", Ic.Forward, hint = "Ctrl+]", enabled = Nav.canForward) { close(); onDismiss(); Nav.forward() }
            PopItem("Search", Ic.Search, hint = "Ctrl+K") { close(); onDismiss(); Nav.search = true }
            PopItem("Quick entry", Ic.Cloud, hint = "Ctrl+Shift+Space") { close(); onDismiss(); Nav.quick = true }
            PopItem("Projects", Ic.Folder) { close(); onDismiss(); Nav.go(Screen.Projects) }
            PopItem("Usage", Ic.Gauge) { close(); onDismiss(); Nav.settings = "usage" }
        })
        PopItem("Help", submenu = { close ->
            PopItem("Keyboard shortcuts", Ic.Key) { close(); onDismiss(); Nav.settings = "shortcuts" }
            PopItem("Server log", Ic.File) { close(); onDismiss(); app.cl0udly.data.Desktop.open(Graph.runtime.logFile.absolutePath) }
            PopItem("OpenCode docs", Ic.Globe) { close(); onDismiss(); Nav.openUrl("https://opencode.ai/docs") }
            PopItem("About cl0udly", Ic.Info) { close(); onDismiss(); Nav.settings = "about" }
        })
    }
}

@Composable
fun LookMenu(open: Boolean, onDismiss: () -> Unit) {
    Menu(open, onDismiss) {
        Looks.all.forEach { l -> MenuItem(null, l.title, checked = Graph.prefs.edition == l.id) { Graph.prefs.edition = l.id; onDismiss() } }
        Box(Modifier.fillMaxWidth().padding(vertical = 4.dp).height(1.dp).background(Oc.c.border))
        listOf("system" to "Match system", "dark" to "Dark", "light" to "Light").forEach { (id, t) ->
            MenuItem(null, t, checked = Graph.prefs.colorMode == id) { Graph.prefs.colorMode = id; onDismiss() }
        }
    }
}

/** A dimmed layer with a card in the middle; a click outside or Esc closes it. */
@Composable
fun Scrim(visible: Boolean, onDismiss: () -> Unit, top: Boolean = false, content: @Composable () -> Unit) {
    val c = Oc.c
    AnimatedVisibility(visible, enter = fadeIn(tween(Mo.SMALL, easing = Mo.Out)), exit = fadeOut(tween(Mo.TAP, easing = Mo.Out))) {
        Box(
            Modifier.fillMaxSize().background(c.scrim).clickable(remember { MutableInteractionSource() }, null, onClick = onDismiss)
                .onPreviewKeyEvent { if (it.type == KeyEventType.KeyDown && it.key == Key.Escape) { onDismiss(); true } else false },
            contentAlignment = if (top) Alignment.TopCenter else Alignment.Center,
        ) {
            // the card grows a little out of the middle with the dim and shrinks back as it goes
            Box(
                Modifier.padding(top = if (top) 110.dp else 0.dp)
                    .animateEnterExit(
                        enter = androidx.compose.animation.scaleIn(tween(Mo.MEDIUM, easing = Mo.Out), initialScale = 0.96f),
                        exit = androidx.compose.animation.scaleOut(tween(Mo.TAP, easing = Mo.Out), targetScale = 0.97f),
                    )
                    .clickable(remember { MutableInteractionSource() }, null) { },
            ) { content() }
        }
    }
}

@Composable
fun Field(value: String, onChange: (String) -> Unit, placeholder: String, modifier: Modifier = Modifier, size: Int = 16, singleLine: Boolean = true, mask: Boolean = false) {
    val c = Oc.c
    Box(modifier, contentAlignment = Alignment.CenterStart) {
        if (value.isEmpty()) Txt(placeholder, size = size.sp, color = c.textDim, maxLines = 1)
        BasicTextField(
            value, onChange, singleLine = singleLine, modifier = Modifier.fillMaxWidth(),
            textStyle = TextStyle(color = c.text, fontSize = size.sp, fontFamily = Oc.body),
            cursorBrush = SolidColor(c.accent),
            visualTransformation = if (mask) androidx.compose.ui.text.input.PasswordVisualTransformation() else androidx.compose.ui.text.input.VisualTransformation.None,
        )
    }
}

@Composable
fun RenameDialog(current: String, onDismiss: () -> Unit, onDone: (String) -> Unit) {
    val c = Oc.c
    var text by remember { mutableStateOf(current) }
    val focus = remember { FocusRequester() }
    androidx.compose.ui.window.Dialog(onDismissRequest = onDismiss) {
        Column(Modifier.width(440.dp).clip(Oc.round(16.dp)).background(c.surface).border(1.dp, c.border, Oc.round(16.dp)).padding(20.dp)) {
            Txt("Rename chat", size = 18.sp, weight = FontWeight.SemiBold, family = Oc.heading)
            Spacer(Modifier.height(14.dp))
            Field(text, { text = it }, "Title", Modifier.fillMaxWidth().clip(Oc.round(10.dp)).border(1.dp, c.border, Oc.round(10.dp)).padding(12.dp).focusRequester(focus)
                .onPreviewKeyEvent { if (it.type == KeyEventType.KeyDown && it.key == Key.Enter) { onDone(text.trim()); true } else false })
            Spacer(Modifier.height(16.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End)) {
                Button("Cancel", primary = false, onClick = onDismiss)
                Button("Save") { onDone(text.trim()) }
            }
        }
    }
    LaunchedEffect(Unit) { focus.requestFocus() }
}

@Composable
fun Button(label: String, primary: Boolean = true, danger: Boolean = false, modifier: Modifier = Modifier, onClick: () -> Unit) {
    val c = Oc.c
    val bg = when { danger -> c.danger; primary -> c.text; else -> c.surfaceHigh }
    val fg = when { danger -> c.bg; primary -> c.bg; else -> c.text }
    Box(
        modifier.clip(Oc.round(10.dp)).background(bg).hoverTap(Oc.round(10.dp), onClick = onClick).padding(horizontal = 16.dp, vertical = 9.dp),
        contentAlignment = Alignment.Center,
    ) { Txt(label, size = 14.sp, color = fg, weight = FontWeight.Medium) }
}

// ---------- search (Ctrl+K) ----------

@Composable
fun SearchOverlay() {
    val c = Oc.c
    Scrim(Nav.search, { Nav.search = false }, top = true) {
        var q by remember { mutableStateOf("") }
        var sel by remember { mutableIntStateOf(0) }
        val focus = remember { FocusRequester() }
        var tab by remember { mutableStateOf("all") }
        val all = if (tab == "archived") Graph.hub.archived else Graph.hub.sessions.filter { s -> when (tab) { "chats" -> Graph.hub.isChat(s); "code" -> !Graph.hub.isChat(s); else -> true } }
        val dirs = (Graph.prefs.projectList + Graph.hub.sessions.filter { !Graph.hub.isChat(it) }.map { it.directory }).distinct()
            .filter { q.isBlank() || app.cl0udly.data.Search.matches(it, app.cl0udly.data.Search.words(q)) }
        // every word of the query, in any order, in the title or the folder
        val words = remember(q) { app.cl0udly.data.Search.words(q) }
        val found = remember(q, all, tab) {
            if (tab == "projects") emptyList()
            else if (q.isBlank()) all.take(30) else all.filter { app.cl0udly.data.Search.matches(it.displayTitle + " " + java.io.File(it.directory).name, words) }.take(30)
        }
        // inside the messages and in memory too, as on the phone; a short pause so typing doesn't query every key
        var hits by remember { mutableStateOf<List<app.cl0udly.data.Search.Hit>>(emptyList()) }
        var memHits by remember { mutableStateOf<List<app.cl0udly.data.Search.MemoryHit>>(emptyList()) }
        LaunchedEffect(q, tab) {
            val t = q.trim()
            if (app.cl0udly.data.Search.words(t).sumOf { it.length } < 2 || tab == "projects") { hits = emptyList(); memHits = emptyList(); return@LaunchedEffect }
            delay(180)
            val ids = all.map { it.id }.toSet()
            hits = app.cl0udly.data.Search.chats(t).filter { it.sessionId in ids }
            memHits = if (tab == "all") app.cl0udly.data.Search.memory(t) else emptyList()
        }
        val list = rememberLazyListState()
        val total = if (tab == "projects") dirs.size else found.size + hits.size + memHits.size
        LaunchedEffect(sel) {
            if (total == 0) return@LaunchedEffect
            // the section labels sit between the groups
            val row = sel + (if (sel >= found.size && hits.isNotEmpty()) 1 else 0) + (if (sel >= found.size + hits.size && memHits.isNotEmpty()) 1 else 0)
            list.animateScrollToItem(row.coerceIn(0, (list.layoutInfo.totalItemsCount - 1).coerceAtLeast(0)))
        }
        fun open(i: Int) {
            if (tab == "projects") { dirs.getOrNull(i)?.let { d -> Nav.search = false; Graph.prefs.mode = "code"; Nav.project = d; Graph.prefs.addProject(d); Nav.go(Screen.Home) }; return }
            found.getOrNull(i)?.let { Nav.search = false; Nav.go(Screen.Chat(it.id)); return }
            // on the message itself, not at the chat's end
            hits.getOrNull(i - found.size)?.let { app.cl0udly.data.Search.jump = it.sessionId to it.messageId; Nav.search = false; Nav.go(Screen.Chat(it.sessionId)); return }
            if (memHits.getOrNull(i - found.size - hits.size) != null) { Nav.search = false; Nav.go(Screen.Memory) }
        }
        Column(Modifier.width(640.dp).clip(Oc.round(16.dp)).background(c.surface).border(1.dp, c.border, Oc.round(16.dp))) {
            Row(Modifier.fillMaxWidth().height(56.dp).padding(horizontal = 18.dp), verticalAlignment = Alignment.CenterVertically) {
                Icon(Ic.Search, 18.dp, c.textDim)
                Spacer(Modifier.width(12.dp))
                Field(q, { q = it; sel = 0 }, "Search chats, messages and memory", Modifier.weight(1f).focusRequester(focus).onPreviewKeyEvent { e ->
                    if (e.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
                    when (e.key) {
                        Key.DirectionDown -> { sel = (sel + 1).coerceAtMost((total - 1).coerceAtLeast(0)); true }
                        Key.DirectionUp -> { sel = (sel - 1).coerceAtLeast(0); true }
                        Key.Enter -> { open(sel); true }
                        Key.Escape -> { Nav.search = false; true }
                        else -> false
                    }
                })
            }
            Row(Modifier.padding(horizontal = 12.dp).padding(bottom = 8.dp), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                (listOf("all" to "All", "chats" to "Chats", "code" to "Code") + (if (Graph.prefs.searchProjects) listOf("projects" to "Projects") else emptyList()) + listOf("archived" to "Archived")).forEach { (id, l) ->
                    Box(Modifier.hoverTap(Oc.round(8.dp), tab == id) { tab = id; sel = 0 }.padding(horizontal = 11.dp, vertical = 5.dp)) {
                        Txt(l, size = 13.sp, color = if (tab == id) c.text else c.textDim)
                    }
                }
            }
            Box(Modifier.fillMaxWidth().height(1.dp).background(c.border))
            LazyColumn(Modifier.heightIn(max = 420.dp).padding(6.dp), state = list) {
                if (tab == "projects") itemsIndexed(dirs, key = { _, d -> "d:$d" }) { i, d ->
                    Row(
                        Modifier.fillMaxWidth().height(44.dp).hoverTap(Oc.round(10.dp), i == sel) { open(i) }.padding(horizontal = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(Ic.Folder, 17.dp, c.textDim)
                        Spacer(Modifier.width(12.dp))
                        Txt(java.io.File(d).name, size = 15.sp, maxLines = 1)
                        Spacer(Modifier.width(10.dp))
                        Txt(d, size = 13.sp, color = c.textDim, maxLines = 1, modifier = Modifier.weight(1f))
                    }
                }
                itemsIndexed(found, key = { _, s -> s.id }) { i, s ->
                    Row(
                        Modifier.fillMaxWidth().height(44.dp).hoverTap(Oc.round(10.dp), i == sel) { open(i) }.padding(horizontal = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(if (Graph.hub.isChat(s)) Ic.Chat else Ic.Code, 17.dp, c.textDim)
                        Spacer(Modifier.width(12.dp))
                        androidx.compose.material3.Text(marked(s.displayTitle, words, c.accent), color = c.text, fontSize = 15.sp, maxLines = 1, fontFamily = Oc.body, modifier = Modifier.weight(1f))
                        Txt(ago(s.time.updated), size = 13.sp, color = c.textDim)
                        // a reply you haven't opened yet: a dot, as in the sidebar
                        if (s.id in Graph.hub.doneUnseen) { Spacer(Modifier.width(10.dp)); Box(Modifier.size(7.dp).clip(androidx.compose.foundation.shape.CircleShape).background(c.link)) }
                    }
                }
                if (hits.isNotEmpty()) {
                    item(key = "h-msg") { Txt("In messages", size = 12.sp, color = c.textDim, modifier = Modifier.padding(start = 12.dp, top = 12.dp, bottom = 4.dp)) }
                    itemsIndexed(hits, key = { i, _ -> "m$i" }) { i, h ->
                        val k = found.size + i
                        Column(Modifier.fillMaxWidth().hoverTap(Oc.round(10.dp), k == sel) { open(k) }.padding(horizontal = 12.dp, vertical = 8.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                androidx.compose.material3.Text(marked(h.title.ifBlank { app.cl0udly.data.I18n.t("Untitled") }, words, c.accent), Modifier.weight(1f, fill = false), color = c.textDim, fontSize = 12.sp, maxLines = 1, fontFamily = Oc.body)
                                Txt("   " + ago(h.time) + if (h.more > 0) "   " + app.cl0udly.data.I18n.t("%d more").replace("%d", h.more.toString()) else "", size = 12.sp, color = c.textDim, maxLines = 1)
                            }
                            androidx.compose.material3.Text(marked((if (h.user) app.cl0udly.data.I18n.t("You") + ": " else "") + h.snippet, words, c.accent), color = c.text, fontSize = 14.sp, maxLines = 2, lineHeight = 20.sp, fontFamily = Oc.body)
                        }
                    }
                }
                if (memHits.isNotEmpty()) {
                    item(key = "h-mem") { Txt("In memory", size = 12.sp, color = c.textDim, modifier = Modifier.padding(start = 12.dp, top = 12.dp, bottom = 4.dp)) }
                    itemsIndexed(memHits, key = { i, _ -> "k$i" }) { i, h ->
                        val k = found.size + hits.size + i
                        Column(Modifier.fillMaxWidth().hoverTap(Oc.round(10.dp), k == sel) { open(k) }.padding(horizontal = 12.dp, vertical = 8.dp)) {
                            Txt(h.shelf, size = 12.sp, color = c.textDim, maxLines = 1)
                            androidx.compose.material3.Text(marked(h.line, words, c.accent), color = c.text, fontSize = 14.sp, maxLines = 2, lineHeight = 20.sp, fontFamily = Oc.body)
                        }
                    }
                }
                if (found.isEmpty() && hits.isEmpty() && memHits.isEmpty() && (tab != "projects" || dirs.isEmpty())) item { app.cl0udly.ui.cloud.CloudEmpty("Nothing found", "No chat, project or memory has these words.", app.cl0udly.ui.cloud.MiniMood.Search, small = true) }
            }
        }
        LaunchedEffect(Unit) { delay(30); runCatching { focus.requestFocus() } }
    }
}

fun ago(ms: Long): String {
    if (ms <= 0) return ""
    val m = (System.currentTimeMillis() - ms) / 60_000
    return when {
        m < 1 -> "now"
        m < 60 -> "${m}m"
        m < 60 * 24 -> "${m / 60}h"
        m < 60 * 24 * 30 -> "${m / 60 / 24}d"
        else -> java.text.SimpleDateFormat("d MMM").format(java.util.Date(ms))
    }
}

// ---------- toasts ----------

@Composable
fun Toasts(modifier: Modifier) {
    val c = Oc.c
    val shown = remember { mutableStateListOf<Pair<Long, String>>() }
    val scope = androidx.compose.runtime.rememberCoroutineScope()
    LaunchedEffect(Unit) {
        Graph.hub.toasts.collect { t ->
            val id = System.nanoTime()
            if (shown.none { it.second == t }) shown.add(id to t)
            scope.launch { delay(4200); shown.removeAll { it.first == id } }
        }
    }
    Column(modifier, verticalArrangement = Arrangement.spacedBy(8.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        // "Chat deleted · Undo" for a few seconds after a delete
        val u = Graph.hub.undo
        AnimatedVisibility(u != null, enter = fadeIn(tween(Mo.SMALL, easing = Mo.Out)) + slideInVertically(tween(Mo.SMALL, easing = Mo.Out)) { it / 2 }, exit = fadeOut(tween(Mo.TAP, easing = Mo.Out))) {
            var last by remember { mutableStateOf(u) }
            if (u != null) last = u
            Row(
                Modifier.clip(Oc.round(12.dp)).background(c.surfaceHigh).border(1.dp, c.border, Oc.round(12.dp)).padding(start = 16.dp, end = 6.dp, top = 5.dp, bottom = 5.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Txt(last?.text.orEmpty(), size = 14.sp)
                Spacer(Modifier.width(14.dp))
                Box(Modifier.hoverTap(Oc.round(8.dp)) { last?.undo?.invoke(); Graph.hub.undo = null }.padding(horizontal = 10.dp, vertical = 6.dp)) {
                    Txt("Undo", size = 14.sp, weight = androidx.compose.ui.text.font.FontWeight.SemiBold)
                }
            }
        }
        shown.forEach { (id, t) ->
            androidx.compose.runtime.key(id) {
                var vis by remember { mutableStateOf(false) }
                LaunchedEffect(Unit) { vis = true }
                AnimatedVisibility(vis, enter = fadeIn(tween(Mo.SMALL, easing = Mo.Out)) + slideInVertically(tween(Mo.SMALL, easing = Mo.Out)) { it / 2 }, exit = fadeOut(tween(Mo.TAP, easing = Mo.Out)) + slideOutVertically { it / 2 }) {
                    Row(
                        Modifier.widthIn(max = 560.dp).clip(Oc.round(12.dp)).background(c.surfaceHigh).border(1.dp, c.border, Oc.round(12.dp)).padding(horizontal = 16.dp, vertical = 11.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Txt(t, size = 14.sp, maxLines = 3)
                    }
                }
            }
        }
    }
}

// ---------- quick entry ----------

/** Claude's Quick Entry: one field on top of everything; Enter starts a new chat with it. */
@Composable
fun QuickEntry() {
    val c = Oc.c
    Scrim(Nav.quick, { Nav.quick = false }, top = true) {
        var q by remember { mutableStateOf("") }
        val focus = remember { FocusRequester() }
        Row(
            Modifier.width(680.dp).clip(Oc.round(18.dp)).background(c.surface).border(1.dp, c.border, Oc.round(18.dp)).padding(horizontal = 18.dp, vertical = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            app.cl0udly.ui.cloud.MiniCloudIcon(22.dp)
            Spacer(Modifier.width(14.dp))
            Field(q, { q = it }, "Ask cl0udly anything", Modifier.weight(1f).focusRequester(focus).onPreviewKeyEvent { e ->
                if (e.type == KeyEventType.KeyDown && e.key == Key.Enter && q.isNotBlank()) {
                    val text = q.trim(); Nav.quick = false; q = ""
                    Graph.scope.launchSend(app.cl0udly.data.CHAT_DIR, text); true
                } else false
            }, size = 18)
        }
        LaunchedEffect(Unit) { delay(30); runCatching { focus.requestFocus() } }
    }
}

fun kotlinx.coroutines.CoroutineScope.launchSend(dir: String, text: String, files: List<String> = emptyList()) = launch {
    Graph.hub.startAndSend(dir, text, files)?.let { Nav.go(Screen.Chat(it)) }
}

/**
 * The text with every word of the query marked, like a highlighter: a soft accent background under the
 * letters and the letters a little bolder, so you see at a glance why it was found. Matched folded
 * (case, ё as е), which keeps every char in its place, so the marks land on the original letters.
 */
private fun marked(text: String, words: List<String>, accent: androidx.compose.ui.graphics.Color) = androidx.compose.ui.text.buildAnnotatedString {
    append(text)
    if (words.sumOf { it.length } < 2) return@buildAnnotatedString
    val folded = app.cl0udly.data.Search.fold(text)
    val style = androidx.compose.ui.text.SpanStyle(background = accent.copy(alpha = 0.28f), fontWeight = androidx.compose.ui.text.font.FontWeight.SemiBold)
    for (w in words) {
        var at = 0
        while (true) {
            val i = folded.indexOf(w, at)
            if (i < 0) break
            addStyle(style, i, i + w.length)
            at = i + w.length
        }
    }
}
