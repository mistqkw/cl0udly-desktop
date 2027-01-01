package app.cl0udly.ui

import app.cl0udly.ui.theme.Mo

import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.input.pointer.onPointerEvent
import androidx.compose.ui.input.pointer.PointerButton
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.runtime.rememberCoroutineScope
import kotlinx.coroutines.flow.first
import androidx.compose.runtime.withFrameNanos
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.foundation.focusable
import androidx.compose.ui.focus.focusRequester
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.toComposeImageBitmap
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.cl0udly.Graph
import app.cl0udly.api.Part
import app.cl0udly.api.PermissionReq
import app.cl0udly.api.QuestionReq
import app.cl0udly.api.obj
import app.cl0udly.api.str
import app.cl0udly.data.ChatMessage
import app.cl0udly.data.Helpers
import app.cl0udly.ui.cloud.CloudThinking
import app.cl0udly.ui.kit.Ic
import app.cl0udly.ui.kit.Icon
import app.cl0udly.ui.kit.Txt
import app.cl0udly.ui.kit.Work
import app.cl0udly.ui.kit.hoverTap
import app.cl0udly.ui.theme.Oc
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull

@Composable
@OptIn(androidx.compose.ui.ExperimentalComposeUiApi::class, androidx.compose.foundation.ExperimentalFoundationApi::class)
fun ChatScreen(id: String) {
    val c = Oc.c
    val hub = Graph.hub
    val chat = remember(id) { hub.chat(id) }
    val busy = hub.statuses[id] != null
    // this chat's own model in the picker while it is open, the last picked one again after
    androidx.compose.runtime.DisposableEffect(id) {
        app.cl0udly.data.ChatModels.enter(id)
        onDispose { app.cl0udly.data.ChatModels.leave(id) }
    }
    // an older chat with nothing saved yet: its model is read from the replies once they load
    val loaded = chat.messages.isNotEmpty()
    androidx.compose.runtime.LaunchedEffect(id, loaded) { if (loaded) app.cl0udly.data.ChatModels.enter(id) }
    // a Mega search: while it runs the planet takes the place of the messages, after it the report scrolls up over it
    val megaRun = app.cl0udly.data.MegaSearch.run(id)
    val megaLive = app.cl0udly.data.MegaSearch.searching(id)
    var megaBand by remember(id) { mutableStateOf(0.dp) }
    // going back: the message being edited, and the edit or undo waiting for "yes" after the warning
    var editing by remember(id) { mutableStateOf<app.cl0udly.data.ChatMessage?>(null) }
    var rewindAsk by remember(id) { mutableStateOf<Pair<app.cl0udly.data.ChatMessage, Boolean>?>(null) }
    val list = rememberLazyListState()
    // the room under a just-sent message (see the list below): its item and where it rests, for the follow loop
    val roomAt = remember(id) { androidx.compose.runtime.mutableIntStateOf(-1) }
    val roomTop = remember(id) { androidx.compose.runtime.mutableIntStateOf(0) }
    val roomPx = remember(id) { androidx.compose.runtime.mutableIntStateOf(0) }
    val atBottom by remember { derivedStateOf { list.layoutInfo.visibleItemsInfo.lastOrNull()?.index?.let { it >= list.layoutInfo.totalItemsCount - 2 } ?: true } }
    // at the very bottom it follows the reply as it grows (every frame, so the typed-out text too);
    // scrolled up to read, it stays put and a "down" button shows
    // opened from a search result: to that message instead of the end (it lights up for a moment)
    val jumpTo = remember(id) { app.cl0udly.data.Search.jump?.takeIf { it.first == id }?.second.also { if (it != null) app.cl0udly.data.Search.jump = null } }
    var lit by remember(id) { mutableStateOf<String?>(null) }
    var stick by remember(id) { mutableStateOf(!app.cl0udly.data.MegaSearch.isMega(id) && jumpTo == null) }
    var auto by remember { mutableStateOf(false) }
    // "at the bottom" is near it, not exactly at it: while a reply grows the end moves away, and an
    // exact check left the chat unstuck after you had scrolled all the way down
    val density = androidx.compose.ui.platform.LocalDensity.current
    fun nearEnd(): Boolean {
        val i = list.layoutInfo
        val last = i.visibleItemsInfo.lastOrNull() ?: return true
        if (last.index < i.totalItemsCount - 1) return false
        return last.offset + last.size - i.viewportEndOffset < with(density) { 160.dp.toPx() }
    }
    LaunchedEffect(id) {
        // near the end counts only on the way down: a small scroll up from the bottom stays where you left it
        snapshotFlow { list.isScrollInProgress }.collect { if (!it && !auto) stick = !list.canScrollForward || (list.lastScrolledForward && nearEnd()) }
    }
    LaunchedEffect(id) {
        var over = 0
        while (true) {
            withFrameNanos { }
            // the end can need more than the room left once the players' row has taken some: then it is followed after
            // all, or that row covers the last lines
            val end = list.layoutInfo.visibleItemsInfo.lastOrNull()
            over = if (end != null && end.index == list.layoutInfo.totalItemsCount - 1 && end.size > roomPx.intValue + 1) over + 1 else 0
            if (stick && list.canScrollForward) {
                auto = true
                runCatching {
                    val info = list.layoutInfo
                    val last = info.visibleItemsInfo.lastOrNull()
                    // room under a just-sent message: the reply grows into it, so hold that message near the top and
                    // don't chase the end. The room is measured a frame late; chasing it moved the chat up and back on every line.
                    val held = if (over < 8) info.visibleItemsInfo.firstOrNull { it.index == roomAt.intValue } else null
                    if (held != null) { val d = held.offset - roomTop.intValue; if (d > 0) list.scrollBy(maxOf(2f, d * 0.4f).coerceAtMost(d.toFloat())) }
                    // a new message or two just came in below: glide down to them; far away (an old chat): straight there
                    if (held != null) Unit
                    else if (last != null && last.index < info.totalItemsCount - 2 && last.index >= info.totalItemsCount - 4) list.animateScrollToItem(info.totalItemsCount - 1)
                    else if (last == null || last.index < info.totalItemsCount - 2) list.scrollToItem(info.totalItemsCount - 1, Int.MAX_VALUE / 2)
                    else list.scrollBy(maxOf(2f, (last.offset + last.size - info.viewportEndOffset) * 0.4f))
                }
                auto = false
            }
        }
    }
    LaunchedEffect(jumpTo, chat.messages.size) {
        if (jumpTo == null || chat.messages.isEmpty() || lit == "$jumpTo/done") return@LaunchedEffect
        val at = chat.messages.indexOfFirst { it.info.id == jumpTo }
        // older than what's loaded: the end, as usual
        if (at < 0) { lit = "$jumpTo/done"; stick = true; return@LaunchedEffect }
        list.scrollToItem(at + 1, -with(density) { 96.dp.roundToPx() })
        lit = jumpTo
        delay(1600)
        lit = "$jumpTo/done"
    }
    // Ctrl+F: the places with those words, the one being shown lit and a third down from the top
    androidx.compose.runtime.DisposableEffect(id) { onDispose { ChatFind.close() } }
    val places = remember(ChatFind.q, chat.messages.size, id) { ChatFind.q?.let { q -> findIn(chat.messages.map { it.info.id to findable(it) }, q) }.orEmpty() }
    val foundAt = places.getOrNull(places.lastIndex - ChatFind.back)
    LaunchedEffect(foundAt) {
        val f = foundAt ?: return@LaunchedEffect
        delay(120) // while the words are being typed
        val at = chat.messages.indexOfFirst { it.info.id == f.messageId }
        if (at < 0) return@LaunchedEffect
        stick = false
        list.scrollToItem(at + 1)
        val info = list.layoutInfo
        val h = info.visibleItemsInfo.firstOrNull { it.index == at + 1 }?.size ?: return@LaunchedEffect
        list.scrollToItem(at + 1, (f.at * h - (info.viewportEndOffset - info.viewportStartOffset) * 0.33f).toInt().coerceAtLeast(-with(density) { 72.dp.roundToPx() }))
    }
    // the chat's own requests first, then its helpers' (they would wait unseen otherwise)
    val perm = hub.permissions.firstOrNull { it.sessionID == id } ?: hub.permissions.firstOrNull { it.sessionID != id && hub.rootOf(it.sessionID) == id }
    val question = hub.questions.firstOrNull { it.sessionID == id }
    val links = remember {
        object : androidx.compose.ui.platform.UriHandler {
            override fun openUri(uri: String) {
                val path = localPath(uri) ?: uri.takeIf { it.startsWith("/") || it.startsWith("~/") }?.replaceFirst("~", System.getProperty("user.home"))
                when {
                    path != null && java.io.File(path).isFile -> if (Images.isImageSrc(path)) Lightbox.src = path else FileView.open(path)
                    path != null && java.io.File(path).isDirectory -> app.cl0udly.data.Desktop.open(path)
                    path != null -> hub.toasts.tryEmit("File not found: $path")
                    else -> Nav.openUrl(uri)
                }
            }
        }
    }
    rewindAsk?.let { (m, isEdit) -> RewindDialog(chat.messages.toList(), m, isEdit, { rewindAsk = null }) {
        rewindAsk = null
        if (isEdit) { editing = m; Draft.setText = m.parts.filter { it.type == "text" && it.raw.str("synthetic") != "true" }.joinToString("\n") { it.text } }
        else hub.undoFrom(id, m)
    } }
    androidx.compose.runtime.CompositionLocalProvider(androidx.compose.ui.platform.LocalUriHandler provides links) {
    BoxWithConstraints(Modifier.fillMaxSize().chatPicture().fileDrop()) {
        val col = minOf(if (Graph.prefs.transcriptWidth == "wide") 1240.dp else M.column, maxWidth - 64.dp)
        // the messages run under the input, which floats over them half see-through: no edge the text
        // stops at, and the padding keeps the last line clear of it
        val dens = androidx.compose.ui.platform.LocalDensity.current
        var bottomPad by remember { mutableStateOf(0.dp) }
        Box(Modifier.fillMaxSize()) {
            if (megaLive) app.cl0udly.ui.mega.MegaScene(id, chat, 16.dp, bottomPad)
            else Box(Modifier.fillMaxSize()) {
                if (megaRun != null) app.cl0udly.ui.mega.MegaBackdrop(id, chat, 16.dp, bottomPad) { megaBand = it }
                // right click: the item notes its message (Initial pass, first), this box the pointer (Main pass, after)
                var menuAt by remember(id) { mutableStateOf<androidx.compose.ui.unit.IntOffset?>(null) }
                var chatOrigin by remember { mutableStateOf(androidx.compose.ui.geometry.Offset.Zero) }
                androidx.compose.runtime.CompositionLocalProvider(androidx.compose.foundation.text.LocalTextContextMenu provides SelectionTap) {
                Box(Modifier.fillMaxSize().onGloballyPositioned { chatOrigin = it.positionInWindow() }.onPointerEvent(PointerEventType.Press) { e ->
                    if (e.button == PointerButton.Secondary) {
                        val p = e.changes.first().position
                        menuAt = androidx.compose.ui.unit.IntOffset((chatOrigin.x + p.x).toInt(), (chatOrigin.y + p.y).toInt())
                    }
                }) {
                // only for a message sent since the chat opened (or just before), so old chats end as they did
                val openedAt = remember(id) { System.currentTimeMillis() }
                val room by remember(id, list) {
                    androidx.compose.runtime.derivedStateOf {
                        val ui = chat.messages.indexOfLast { it.info.isUser }
                        if (ui < 0 || chat.messages[ui].info.time.created < openedAt - 120_000) 0 else {
                            val info = list.layoutInfo
                            val end = info.totalItemsCount - 1   // the end spacer; the user message is item ui + 1 (after the top spacer)
                            val seen = info.visibleItemsInfo.filter { it.index in (ui + 1) until end }
                            if (seen.size != end - ui - 1) 0
                            else (info.viewportSize.height - seen.sumOf { it.size } - with(dens) { (32.dp + megaBand).roundToPx() }).coerceAtLeast(0)
                        }
                    }
                }
                androidx.compose.runtime.SideEffect {
                    roomPx.intValue = room; roomAt.intValue = if (room > 0) chat.messages.indexOfLast { it.info.isUser } + 1 else -1
                    roomTop.intValue = with(dens) { (32.dp + megaBand).roundToPx() }
                }
                SelectionContainer {
                    LazyColumn(Modifier.fillMaxSize(), state = list, horizontalAlignment = Alignment.CenterHorizontally) {
                        item { Spacer(Modifier.height(32.dp + megaBand)) }
                        items(chat.messages, key = { it.key }) { m ->
                            // a right click notes which message it was on, for the menu
                            Column(Modifier.width(col).animateItem(fadeInSpec = tween(Mo.SMALL, easing = Mo.Out), fadeOutSpec = null)
                                .padding(vertical = when (Graph.prefs.chatDensity) { "roomy" -> 10.dp; else -> 0.dp })
                                .onPointerEvent(PointerEventType.Press, PointerEventPass.Initial) { e -> if (e.button == PointerButton.Secondary) MessageMenu.target = m }
                                .then(foundMark(lit == m.info.id))) {
                                ChapterLine(id, m.info.id)
                                androidx.compose.runtime.CompositionLocalProvider(LocalFind provides ChatFind.q?.takeIf { it.trim().length >= 2 }?.let { FindMark(it, foundAt?.messageId == m.info.id) }) {
                                    if (m.info.isUser) UserMessage(m) else AssistantMessage(m)
                                }
                                // sent while the agent works: the server hands it over at the next step, until then it says so
                                if (m.info.isUser && busy && m === chat.messages.lastOrNull { it.info.isUser } && chat.messages.none { it.info.parentID == m.info.id } &&
                                    chat.messages.any { !it.info.isUser && it.info.time.completed == null && it.info.time.created <= m.info.time.created })
                                    Txt("It reads this after the current step", Modifier.fillMaxWidth().padding(top = 4.dp, end = 6.dp), size = 12.sp, color = Oc.c.textDim, align = androidx.compose.ui.text.style.TextAlign.End)
                            }
                        }
                        // at work with a plan: the plan itself says what is going on, the cloud stands at the step in hand
                        if (busy && planFresh(chat)) item(key = "plan") { Box(Modifier.width(col)) { PlanList(chat.todos, workOf(chat.messages.lastOrNull(), id), Modifier.padding(top = 8.dp, bottom = 12.dp)) } }
                        else if (busy) item(key = "working") { Box(Modifier.width(col).padding(top = 6.dp, bottom = 10.dp)) { Working(chat.messages.lastOrNull(), id) } }
                        // right after a reply ends the mascot reacts for a moment, by its eyes (as on the phone)
                        item(key = "outcome") { Box(Modifier.width(col)) { OutcomeNote(id, busy) } }
                        // like Claude: a message sent here goes to the top with room below for the reply (it shrinks as the reply fills it)
                        item(key = "end") { Spacer(Modifier.height(maxOf(24.dp + bottomPad, with(dens) { room.toDp() }))) }
                    }
                }
                }
                }
                ChatMenu(id, chat.messages, menuAt, { menuAt = null; MessageMenu.target = null }) { m, isEdit -> rewindAsk = m to isEdit }
                val scope = rememberCoroutineScope()
                if (ChatFind.q == null) ChaptersButton(id, chat.messages, Modifier.align(Alignment.TopEnd).padding(top = 8.dp, end = 18.dp)) { i ->
                    if (i >= 0) { stick = false; scope.launch { auto = true; list.animateScrollToItem(i + 1); auto = false } }
                }
                // only when there is something below: the empty room under a just-sent message is not "more chat"
                val endSeen by remember(list) { derivedStateOf {
                    val info = list.layoutInfo
                    info.totalItemsCount == 0 || info.visibleItemsInfo.lastOrNull()?.index == info.totalItemsCount - 1
                } }
                androidx.compose.animation.AnimatedVisibility(
                    !stick && !endSeen, Modifier.align(Alignment.BottomCenter).padding(bottom = bottomPad + 10.dp),
                    enter = androidx.compose.animation.fadeIn(tween(Mo.SMALL, easing = Mo.Out)) + androidx.compose.animation.scaleIn(tween(Mo.SMALL, easing = Mo.Out), initialScale = 0.8f),
                    exit = androidx.compose.animation.fadeOut(tween(Mo.SMALL, easing = Mo.Out)) + androidx.compose.animation.scaleOut(tween(Mo.SMALL, easing = Mo.Out), targetScale = 0.8f),
                ) {
                    Box(
                        Modifier.size(36.dp).clip(CircleShape).background(c.surfaceHigh).border(1.dp, c.border, CircleShape)
                            .hoverTap(CircleShape) { stick = true; scope.launch { auto = true; list.animateScrollToItem(maxOf(0, list.layoutInfo.totalItemsCount - 1), Int.MAX_VALUE / 2); auto = false } },
                        contentAlignment = Alignment.Center,
                    ) { Icon(Ic.ArrowDown, 18.dp, c.text) }
                }
                if (chat.loading && chat.messages.isEmpty()) Txt("Loading…", color = c.textDim, modifier = Modifier.align(Alignment.Center))
                chat.loadError?.let { Txt(it, color = c.danger, modifier = Modifier.align(Alignment.Center)) }
                androidx.compose.foundation.VerticalScrollbar(
                    androidx.compose.foundation.rememberScrollbarAdapter(list),
                    Modifier.align(Alignment.CenterEnd).fillMaxHeight().padding(end = 3.dp, top = 4.dp, bottom = bottomPad + 4.dp).width(8.dp),
                    style = androidx.compose.foundation.defaultScrollbarStyle().copy(unhoverColor = c.border, hoverColor = c.textDim, thickness = 6.dp),
                )
            }
            // the top darkens the messages that scroll under it, fading out instead of a hard edge
            Box(
                Modifier.align(Alignment.TopCenter).fillMaxWidth().height(44.dp)
                    .background(androidx.compose.ui.graphics.Brush.verticalGradient(0f to c.bg.copy(alpha = 0.92f), 1f to c.bg.copy(alpha = 0f))),
            )
            androidx.compose.animation.AnimatedVisibility(
                ChatFind.q != null, Modifier.align(Alignment.TopEnd).padding(top = 10.dp, end = 18.dp),
                enter = androidx.compose.animation.fadeIn(tween(Mo.SMALL, easing = Mo.Out)) + androidx.compose.animation.slideInVertically(tween(Mo.SMALL, easing = Mo.Out)) { -it / 3 },
                exit = androidx.compose.animation.fadeOut(tween(Mo.TAP, easing = Mo.Out)),
            ) { FindBar(places.size) }
            Column(Modifier.align(Alignment.BottomCenter).width(col + M.composerExtra * 2).onSizeChanged { bottomPad = with(dens) { it.height.toDp() } }.padding(bottom = 14.dp, top = 6.dp)) {
                HelperClouds(id)
                // the message went out but the agent never started on it
                Graph.hub.stalled[id]?.let { st -> if (!busy) StallCard(st, onAgain = {
                    Graph.scope.launch { Graph.hub.sendAgain(id, st) }
                }, onHide = { Graph.hub.stalled.remove(id) }) }
                // the agent's plan, right over the input while it works
                // the plan was written after the last message of yours: it is this reply's, done or not
                val fresh = planWritten(chat)
                if (perm == null && question == null && !(busy && planFresh(chat))) ProgressCard(chat.todos, busy, id, fresh)
                if (editing != null || app.cl0udly.data.Rewind.undone[id] == true) Row(
                    Modifier.fillMaxWidth().padding(bottom = 8.dp).clip(Oc.round(12.dp)).background(c.surface).border(1.dp, c.border, Oc.round(12.dp)).padding(start = 14.dp, end = 6.dp, top = 4.dp, bottom = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(if (editing != null) Ic.Edit else Ic.Retry, 15.dp, c.textDim)
                    Spacer(Modifier.width(10.dp))
                    Txt(if (editing != null) "Editing a message: the chat goes back to it" else "Undone. Your next message makes it final.", size = 14.sp, color = c.textDim, modifier = Modifier.weight(1f))
                    if (editing != null) Box(Modifier.size(30.dp).hoverTap(Oc.round(8.dp)) { editing = null; Draft.setText = "" }, contentAlignment = Alignment.Center) { Icon(Ic.Close, 14.dp, c.textDim) }
                    else Txt("Restore", Modifier.hoverTap(Oc.round(8.dp)) { hub.restoreUndone(id) }.padding(horizontal = 10.dp, vertical = 6.dp), size = 14.sp, color = c.text)
                }
                when {
                    perm != null && perm.permission == "task" -> TaskPermissionPanel(perm)
                    perm != null -> {
                        val agent = if (perm.sessionID != id) hub.session(perm.sessionID)?.agent ?: hub.session(perm.sessionID)?.title?.substringAfter("(@")?.substringBefore(" ") else null
                        PermissionPanel(perm, agent?.let(Helpers::label) ?: if (perm.sessionID != id) Helpers.label(null) else null, agent.orEmpty())
                    }
                    question != null -> QuestionPanel(question)
                    else -> {
                    QueueCard(id)
                    Composer(big = false, busy = busy, busyChoice = !megaLive && editing == null,
                        // the work is done: the cloud offers what could come next, one click sends it
                        offers = remember(chat.messages.lastOrNull()?.info, chat.messages.lastOrNull()?.parts?.size, editing) {
                            chat.messages.lastOrNull()?.takeIf { Graph.prefs.nextSteps && editing == null && !it.info.isUser && it.info.time.completed != null && it.info.errorName == null }
                                ?.let { r -> NextSteps.of(r.parts.filter { it.type == "text" }.joinToString("\n\n") { it.text }) }.orEmpty()
                        },
                        onSend = { t, files -> val e = editing; editing = null; if (e != null) hub.edit(id, e, t)
                            else if (busy && !megaLive && Graph.prefs.busySend == "queue") hub.enqueue(id, t, files)
                            else if (busy && !megaLive && Graph.prefs.busySend == "stop") hub.sendInstead(id, t, files)
                            else Graph.scope.launchIt { hub.send(id, t, files) } }, onStop = { if (megaLive) app.cl0udly.data.MegaSearch.finish(id, "the user stopped it") else hub.stop(id) }, placeholder = if (megaLive) "Add a hint while it searches" else if (busy) "Change something on the way" else "Reply to cl0udly", draftKey = id, floating = true, directory = hub.session(id)?.directory)
                    }
                }
            }
        }
    }
    }
}

/** The messages that wait for the task to end. A click takes one back into the input, the cross drops it. */
@Composable
private fun QueueCard(id: String) {
    val hub = Graph.hub
    val list = hub.queue.waiting[id] ?: return
    val held = id in hub.queue.held
    val c = Oc.c
    Column(Modifier.fillMaxWidth().padding(bottom = 8.dp).clip(Oc.round(12.dp)).background(c.surface).border(1.dp, c.border, Oc.round(12.dp)).padding(4.dp)) {
        list.forEachIndexed { i, m ->
            Row(Modifier.fillMaxWidth().hoverTap(Oc.round(8.dp)) {
                hub.unqueue(id, m); Draft.add(m.files)
                ComposerPrefill.text = listOf(Graph.prefs.draft(id).trim(), m.text).filter { it.isNotBlank() }.joinToString("\n")
            }.padding(start = 10.dp, end = 2.dp, top = 2.dp, bottom = 2.dp), verticalAlignment = Alignment.CenterVertically) {
                Icon(Ic.Clock, 15.dp, c.textDim)
                Spacer(Modifier.width(10.dp))
                Txt(m.text.ifBlank { m.files.joinToString(", ") { it.substringAfterLast('/') } }.replace('\n', ' '), size = 14.sp, maxLines = 1, modifier = Modifier.weight(1f))
                if (held && i == 0) Txt("Send now", Modifier.hoverTap(Oc.round(8.dp)) { hub.releaseQueue(id) }.padding(horizontal = 10.dp, vertical = 6.dp), size = 14.sp, color = c.text)
                Box(Modifier.size(30.dp).hoverTap(Oc.round(8.dp)) { hub.unqueue(id, m) }, contentAlignment = Alignment.Center) { Icon(Ic.Close, 14.dp, c.textDim) }
            }
        }
    }
}

/** What going back loses, said before you agree (as on the phone). */
@Composable
private fun RewindDialog(messages: List<app.cl0udly.data.ChatMessage>, m: app.cl0udly.data.ChatMessage, isEdit: Boolean, onDismiss: () -> Unit, onYes: () -> Unit) {
    val c = Oc.c
    val lines = remember(m.id) { app.cl0udly.data.Rewind.warning(app.cl0udly.data.Rewind.risk(messages, m.id), isEdit) }
    // the last message: nothing to lose, no question
    if (isEdit && lines.isEmpty()) { androidx.compose.runtime.LaunchedEffect(m.id) { onYes() }; return }
    androidx.compose.ui.window.Dialog(onDismissRequest = onDismiss) {
        Column(Modifier.width(480.dp).clip(Oc.round(16.dp)).background(c.surface).border(1.dp, c.border, Oc.round(16.dp)).padding(22.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Txt(if (isEdit) "Edit an earlier message?" else "Undo from here?", size = 18.sp, weight = FontWeight.SemiBold, family = Oc.heading)
            Txt(if (isEdit) "The chat goes back to this message and the agent answers your new text." else "The chat goes back to before this reply.", size = 14.sp, color = c.textDim, lineHeight = 20.sp)
            lines.ifEmpty { listOf("Nothing after it is lost.") }.forEach { Txt("• $it", size = 14.sp, lineHeight = 20.sp) }
            if (!isEdit) Txt("Until you send the next message, Restore brings it all back.", size = 13.sp, color = c.textDim)
            Row(Modifier.fillMaxWidth().padding(top = 6.dp), horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End)) {
                Button("Cancel", primary = false) { onDismiss() }
                Button(if (isEdit) "Edit" else "Undo", danger = !isEdit) { onYes() }
            }
        }
    }
}

fun kotlinx.coroutines.CoroutineScope.launchIt(block: suspend () -> Unit) = launch { block() }

/** Your message: pictures and files first (like Claude), the text bubble under them. */
@Composable
private fun UserMessage(m: ChatMessage) = Column(Modifier.fillMaxWidth()) { UserMessageBody(m) }

@Composable
private fun UserMessageBody(m: ChatMessage) {
    val c = Oc.c
    val text = m.parts.filter { it.type == "text" && it.raw["synthetic"]?.let { s -> (s as? JsonPrimitive)?.contentOrNull } != "true" }.joinToString("\n") { it.text }
    val files = m.parts.filter { it.type == "file" }
    val pics = files.mapNotNull { f -> f.raw.str("url")?.takeIf { Images.isImageSrc(it, f.raw.str("mime")) }?.let { f.raw.str("preview") ?: it } }
    val others = files.filter { f -> f.raw.str("url")?.let { Images.isImageSrc(it, f.raw.str("mime")) } != true }
    if (files.isNotEmpty()) Column(Modifier.fillMaxWidth().padding(top = 20.dp), horizontalAlignment = if (Oc.look.user == "plain") Alignment.Start else Alignment.End) {
        ImageStrip(pics)
        if (others.isNotEmpty()) Row(Modifier.padding(top = if (pics.isEmpty()) 0.dp else 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            others.forEach { f -> FileChip(f.raw.str("filename") ?: "file", f.raw.str("mime") == "application/x-directory", localPath(f.raw.str("url"))) }
        }
    }
    if (text.isBlank() && files.isNotEmpty()) { Spacer(Modifier.height(22.dp)); return }
    when (Oc.look.user) {
        "plain" -> Column(Modifier.fillMaxWidth().padding(vertical = 14.dp)) {
            Txt("You", size = 13.sp, color = c.accent, weight = FontWeight.SemiBold, family = Oc.label)
            Spacer(Modifier.height(6.dp))
            androidx.compose.material3.Text(marked(androidx.compose.ui.text.AnnotatedString(text)), color = c.text, fontSize = M.body, lineHeight = M.bodyLine, fontFamily = Oc.body)
        }
        else -> Box(Modifier.fillMaxWidth().padding(top = if (files.isEmpty()) (if (Graph.prefs.chatDensity == "compact") 8.dp else 20.dp) else 8.dp, bottom = if (Graph.prefs.chatDensity == "compact") 10.dp else 22.dp), contentAlignment = Alignment.CenterEnd) {
            val shape = Oc.round(M.bubbleRadius)
            val line = Oc.look.user == "line"
            Box(
                Modifier.widthIn(max = M.bubbleMax).clip(shape)
                    .then(if (line) Modifier.border(1.dp, c.border, shape) else Modifier.background(c.userBubble))
                    .padding(horizontal = 20.dp, vertical = 16.dp),
            ) { androidx.compose.material3.Text(marked(androidx.compose.ui.text.AnnotatedString(text)), color = c.text, fontSize = M.body, lineHeight = M.bodyLine, fontFamily = Oc.body) }
        }
    }
}

/** One reply: steps (thoughts and tools) fold into a line, the text is markdown, actions show on hover. */
@OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
@Composable
internal fun AssistantMessage(m: ChatMessage) {
    // the summary of a compacted chat is a line across the chat, like Claude's; its text opens on a click
    if (m.info.isSummary) {
        CompactedLine(m.parts.filter { it.type == "text" }.joinToString("\n\n") { it.text }, m.info.time.completed != null)
        return
    }
    val c = Oc.c
    val hover = remember { MutableInteractionSource() }
    val hovered by hover.collectIsHoveredAsState()
    // the hidden notes that ride with a message of ours (the time, the attachment numbering) are never shown
    val groups = remember(m.parts.toList()) { group(m.parts.filter { !(it.type == "text" && it.raw.str("synthetic") == "true") }) }
    val live = m.info.time.completed == null
    // a reply that was typed out here keeps typing after it ends (the typing is a moment behind), instead of the rest landing at once
    val typed = remember(m.id) { live }
    Column(Modifier.fillMaxWidth().hoverable(hover).padding(bottom = 6.dp), verticalArrangement = Arrangement.spacedBy(if (Graph.prefs.chatDensity == "compact") 8.dp else M.paragraphGap)) {
        groups.forEach { g ->
            when (g) {
                // a live reply is typed out word by word and the block grows smoothly, like Claude's
                is Group.Text -> if (typed) Box(Modifier.animateContentSize(androidx.compose.animation.core.spring(stiffness = 600f))) { Typed(g.text, live) { Markdown(it, cards = Graph.prefs.replyCards) } }
                    else Markdown(g.text, cards = Graph.prefs.replyCards)
                // a task that was killed leaves its last step "running" for good: only a chat at work has one
                is Group.Steps -> Steps(g.parts, live && m.info.sessionID in Graph.hub.statuses)
                is Group.Remember -> RememberCard(g.part)
                is Group.App -> AppSettingsCard(g.parts)
                // all the helpers of a reply share one score, where the first of them came in: a reply is several messages here
                is Group.Played -> {
                    val all = Graph.hub.chat(m.info.sessionID).messages
                    val at = all.indexOfFirst { it.key == m.key }
                    val turn = if (at < 0) listOf(m) else all.subList(0, at).takeLastWhile { !it.info.isUser } + all.drop(at).takeWhile { !it.info.isUser }
                    val played = turn.flatMap { it.parts.filter(::isPlayed) }
                    if (played.firstOrNull()?.id == g.part.id) ScoreCard(m.info.sessionID, played, m.info.sessionID in Graph.hub.statuses && turn.last().key == all.lastOrNull()?.key)
                }
                is Group.Picture -> g.part.raw.obj("state")?.obj("metadata")?.str("filePath")?.let { ChatImage(it) }
                    ?: Txt(if (live) "Drawing a picture" else "The picture wasn't finished", size = 14.sp, color = Oc.c.textDim)
            }
        }
        m.info.errorMessage?.takeIf { m.info.errorName != "MessageAbortedError" }?.let {
            val at = m.info.providerID ?: m.info.model?.providerID
            val why = app.cl0udly.data.Refusal.of(it, at == "opencode" && (m.info.modelID ?: m.info.model?.model).orEmpty().let { id -> id.endsWith("-free") || id == "big-pickle" }, at)
            if (why in setOf(app.cl0udly.data.Refusal.Kind.Copilot, app.cl0udly.data.Refusal.Kind.Paid, app.cl0udly.data.Refusal.Kind.NoFree, app.cl0udly.data.Refusal.Kind.Region, app.cl0udly.data.Refusal.Kind.Gone) || app.cl0udly.data.Limits.isLimit(m.info.errorName, it)) LimitCard(it, m.info.sessionID, why, at)
            else ErrorCard(m.info.errorName, it, m.info.sessionID, (m.info.providerID ?: m.info.model?.providerID)?.let { pr -> (m.info.modelID ?: m.info.model?.model)?.let { md -> "$pr/$md" } })
        }
        val text = NextSteps.strip(groups.filterIsInstance<Group.Text>().joinToString("\n\n") { it.text })
        val pics = remember(text, m.parts.size) { picturesIn(m, text) }
        val docs = remember(text, m.parts.size, m.info.time.completed) { if (m.info.time.completed == null) emptyList() else filesIn(m, text) }.let { l ->
            // a page written in one step and named in a later one of the same reply gets one card, at the end
            if (l.none { it.endsWith(".html", true) }) l else {
                val all = Graph.hub.chat(m.info.sessionID).messages
                val later = all.drop(all.indexOfFirst { it.key == m.key } + 1).takeWhile { !it.info.isUser }
                l.filterNot { f -> f.endsWith(".html", true) && later.any { n -> n.info.time.completed != null && f in filesIn(n, n.parts.filter { it.type == "text" }.joinToString("\n\n") { it.text }) } }
            }
        }
        // pictures, videos and sounds as small square tiles in a row, other files as cards (as on the phone)
        val media = docs.filter { isMedia(it) }
        if (pics.isNotEmpty() || media.isNotEmpty()) androidx.compose.foundation.layout.FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            pics.forEach { ImageTile(it) }
            media.forEach { MediaTile(it) }
        }
        val rest = docs.filterNot { isMedia(it) }
        if (rest.isNotEmpty()) Column(verticalArrangement = Arrangement.spacedBy(8.dp)) { rest.forEach { FileCard(it) } }
        if (Graph.prefs.replyFiles && m.info.time.completed != null) {
            val changed = remember(m.parts.size, m.info.time.completed) { changedFiles(m.parts) }
            // one page made: its card says it all, a button with the same file under it repeats it
            if (changed.isNotEmpty() && !(changed.size == 1 && changed[0].endsWith(".html", true))) ReplyFilesButton(changed)
        }
        if (text.isNotBlank() && m.info.time.completed != null) Row(
            Modifier.graphicsLayer { alpha = if (hovered) 1f else 0f }.height(30.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            var copied by remember { mutableStateOf(false) }
            Box(Modifier.size(30.dp).hoverTap(Oc.round(8.dp)) { copyText(text); copied = true }, contentAlignment = Alignment.Center) { Icon(if (copied) Ic.Check else Ic.Copy, 16.dp, c.textDim) }
            // read aloud, as on the phone; the same button stops it
            val reading = app.cl0udly.data.Speech.reading == text
            Box(Modifier.size(30.dp).hoverTap(Oc.round(8.dp), reading) { app.cl0udly.data.Speech.toggle(text) }, contentAlignment = Alignment.Center) { Icon(if (reading) Ic.Stop else Ic.Volume, 16.dp, c.textDim) }
            Spacer(Modifier.width(8.dp))
            Txt(m.info.modelName.orEmpty(), size = 13.sp, color = c.textDim)
        }
    }
}

/**
 * A sent file or folder, as on the phone: a flat card with a hairline, the kind on the left as a small square
 * with the extension ("PDF", "KT"), the name and "PDF, 1.2 MB" under it. A click opens it.
 */
@Composable
private fun FileChip(name: String, folder: Boolean, path: String?) {
    val c = Oc.c
    val open = path?.let { p -> { if (folder) app.cl0udly.data.Desktop.open(p) else FileView.open(p) } }
    val shape = Oc.round(14.dp)
    val size = remember(path) { path?.let { java.io.File(it) }?.takeIf { it.isFile }?.length() }
    val kind = if (folder) app.cl0udly.data.I18n.t("Folder") else name.substringAfterLast('.', "").uppercase().ifBlank { "FILE" } // i18n-ignore
    Row(
        Modifier.widthIn(min = 180.dp, max = 300.dp).clip(shape).background(c.surface).border(1.dp, c.border, shape)
            .then(if (open != null) Modifier.hoverTap(shape, onClick = open) else Modifier).padding(start = 8.dp, end = 14.dp, top = 8.dp, bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        ExtBadge(name, folder)
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f, fill = false)) {
            Txt(name, size = 14.sp, weight = FontWeight.Medium, maxLines = 1, raw = true)
            Txt(listOfNotNull(kind, size?.let { human(it) }).joinToString(", "), size = 12.sp, color = c.textDim, maxLines = 1, raw = true)
        }
    }
}

/** The file's kind as a small square with its extension in mono; a folder gets its icon. */
@Composable
internal fun ExtBadge(name: String, folder: Boolean = false, side: androidx.compose.ui.unit.Dp = 36.dp) {
    val c = Oc.c
    val ext = name.substringAfterLast('.', "").take(4).uppercase()
    Box(Modifier.size(side).clip(Oc.round(9.dp)).background(c.surfaceHigh), contentAlignment = Alignment.Center) {
        if (folder || ext.isBlank()) Icon(if (folder) Ic.Folder else iconFor(name), side * 0.45f, c.textDim)
        else Txt(ext, size = if (ext.length > 3) 9.sp else 10.sp, color = c.textDim, weight = FontWeight.Medium, family = Oc.mono, raw = true, maxLines = 1)
    }
}

/** A file part's address as a path on this computer (file:// only). */
private fun localPath(url: String?): String? = url?.takeIf { it.startsWith("file:") }?.let { runCatching { java.io.File(java.net.URI(it)).path }.getOrNull() }

/**
 * Files the agent points to (not pictures, those show above): its own file parts and absolute paths in
 * the text — a link `[name](/path)`, `/path` in backticks or alone on a line — that exist on this computer.
 */
private fun filesIn(m: ChatMessage, text: String): List<String> {
    val out = LinkedHashSet<String>()
    m.parts.filter { it.type == "file" }.forEach { f -> localPath(f.raw.str("url"))?.takeIf { !Images.isImageSrc(it, f.raw.str("mime")) }?.let(out::add) }
    listOf(Regex("""]\(((?:/|~/|file:)[^)\s]+)\)"""), Regex("""`((?:/|~/)[^`\s]+)`"""), Regex("""(?m)^\s*((?:/|~/)[^\s`*]+)\s*$""")).forEach { re ->
        re.findAll(text).forEach { out.add(it.groupValues[1].trimEnd('.', ',', ';', ':').let { p -> localPath(p) ?: p.replaceFirst("~", System.getProperty("user.home")) }) }
    }
    // what it made with its write tool: documents, media, archives (not the code it edits)
    m.parts.filter { it.type == "tool" && it.raw.str("tool") in setOf("write", "edit") }.forEach { p ->
        p.raw.obj("state")?.obj("input")?.str("filePath")?.takeIf { it.substringAfterLast('.').lowercase().let { e -> if (p.raw.str("tool") == "write") e in HANDOUT else e == "html" } && !it.substringAfterLast('/').startsWith("README", true) }?.let(out::add)
    }
    return out.filter { val f = java.io.File(it); f.isFile && !Images.isImageSrc(it) }.take(8)
}

private val HANDOUT = setOf(
    "pdf", "mp3", "wav", "ogg", "flac", "m4a", "mp4", "webm", "mov", "zip", "tar", "gz", "7z", "apk",
    "docx", "xlsx", "pptx", "odt", "ods", "csv", "epub", "html", "txt", "md",
)

/**
 * Pictures the agent shows: its own file parts, Markdown images, and paths to picture files it
 * mentions (it saved a picture and named it). Only files that exist on this computer.
 */
private fun picturesIn(m: ChatMessage, text: String): List<String> {
    val out = LinkedHashSet<String>()
    m.parts.filter { it.type == "file" }.forEach { f -> f.raw.str("url")?.takeIf { Images.isImageSrc(it, f.raw.str("mime")) }?.let(out::add) }
    Regex("""!\[[^\]]*]\(([^)\s]+)\)""").findAll(text).forEach { out.add(it.groupValues[1].removePrefix("file://")) }
    Regex("""(?<![\w/.])((?:/|~/)[^\s`'"()<>\[\]]+\.(?:png|jpe?g|gif|webp|bmp))""", RegexOption.IGNORE_CASE).findAll(text).forEach {
        out.add(it.groupValues[1].replaceFirst("~", System.getProperty("user.home")))
    }
    return out.filter { it.startsWith("data:") || java.io.File(it).isFile }.take(8)
}

private sealed interface Group {
    data class Text(val text: String) : Group
    data class Steps(val parts: List<Part>) : Group
    data class Remember(val part: Part) : Group
    /** Made by generate_image, shown from its file. */
    data class Picture(val part: Part) : Group
    /** A part handed to a helper: it goes into the reply's score (ScoreCard). */
    data class Played(val part: Part) : Group
    /** Settings the agent changed or showed, one after another: one card. */
    data class App(val parts: List<Part>) : Group
}

private fun group(parts: List<Part>): List<Group> {
    val out = ArrayList<Group>()
    val steps = ArrayList<Part>()
    fun flush() { if (steps.isNotEmpty()) { out.add(Group.Steps(steps.toList())); steps.clear() } }
    parts.forEach { p ->
        when (p.type) {
            "text" -> if (p.text.isNotBlank()) { flush(); out.add(Group.Text(p.text)) }
            "reasoning" -> if (p.text.isNotBlank()) steps.add(p)
            "tool" -> if (p.raw.str("tool") == "remember") { flush(); out.add(Group.Remember(p)) }
                else if (p.raw.str("tool") == "generate_image" && p.raw.obj("state")?.str("status") != "error") { flush(); out.add(Group.Picture(p)) }
                else if (isPlayed(p)) { flush(); if (out.lastOrNull() !is Group.Played) out.add(Group.Played(p)) }
                else if (isAppRow(p)) { flush(); (out.lastOrNull() as? Group.App)?.let { g -> out[out.lastIndex] = Group.App(g.parts + p) } ?: out.add(Group.App(listOf(p))) }
                else steps.add(p)
        }
    }
    flush()
    return out
}

private val Part.tool get() = raw.str("tool") ?: ""
private val Part.state get() = raw.obj("state")
private val Part.status get() = state?.str("status") ?: ""
private val Part.input get() = state?.obj("input")

/** What a tool did, in a few words (the phone's StepsGroup wording). */
internal fun Part.title(): String {
    val inp = input
    val t = state?.str("title")
    return when (tool) {
        "bash" -> inp?.str("description") ?: inp?.str("command") ?: "Ran a command"
        "write", "edit" -> if (status == "running" || status == "pending") app.cl0udly.data.I18n.t(if (tool == "write") "Writing a file" else "Editing a file") else (if (tool == "write") "Wrote " else "Edited ") + (inp?.str("filePath")?.substringAfterLast('/') ?: "a file") // i18n-ignore
        "read" -> "Read " + (inp?.str("filePath")?.substringAfterLast('/') ?: "a file") // i18n-ignore
        "grep", "glob" -> "Searched for " + (inp?.str("pattern") ?: "files") // i18n-ignore
        "webfetch" -> "Opened " + (inp?.str("url") ?: "a page") // i18n-ignore
        "todowrite" -> "Updated the plan"
        "skill" -> (if (status == "running" || status == "pending") "Loading the skill " else "Loaded the skill ") + inp?.str("name").orEmpty() // i18n-ignore
        "task" -> inp?.str("description") ?: "Ran a helper"
        else -> if (appTool(tool) != null) app.cl0udly.data.I18n.t("Looked at the app's settings") else t?.takeIf { it.isNotBlank() } ?: tool.orEmpty().replace('_', ' ').replaceFirstChar { it.uppercase() }
    }
}

private fun summary(parts: List<Part>): String {
    val bits = ArrayList<String>()
    if (parts.any { it.type == "reasoning" }) bits.add(app.cl0udly.data.I18n.t("thought"))
    val tools = parts.filter { it.type == "tool" }
    fun count(n: Int, one: String, many: String) { if (n > 0) bits.add(if (n == 1) app.cl0udly.data.I18n.t(one) else app.cl0udly.data.I18n.t(many).format(n)) }
    count(tools.count { it.tool == "bash" }, "ran a command", "ran %d commands")
    count(tools.count { it.tool == "read" }, "read a file", "read %d files")
    count(tools.count { it.tool == "write" && it.state?.obj("metadata")?.str("exists") != "true" }, "created a file", "created %d files")
    count(tools.count { it.tool in setOf("edit", "patch") || it.tool == "write" && it.state?.obj("metadata")?.str("exists") == "true" }, "edited a file", "edited %d files")
    if (tools.any { appTool(it.tool) != null }) bits.add(app.cl0udly.data.I18n.t("looked at the settings"))
    count(tools.count { it.tool in setOf("grep", "glob", "list") }, "searched", "searched %d times")
    count(tools.count { it.tool == "skill" }, "loaded a skill", "loaded %d skills")
    if (tools.any { it.tool == "todowrite" }) bits.add(app.cl0udly.data.I18n.t("updated the plan"))
    count(tools.count { it.tool !in setOf("todowrite", "skill", "bash", "read", "edit", "write", "patch", "grep", "glob", "list") && appTool(it.tool) == null }, "used a tool", "used %d tools")
    return bits.joinToString(", ").replaceFirstChar { it.uppercase() }.ifBlank { "Worked" }
}

@Composable
private fun Steps(parts: List<Part>, running: Boolean) {
    val c = Oc.c
    val view = Graph.prefs.transcriptView
    var open by remember(view) { mutableStateOf(view == "verbose" || view == "thinking" && parts.any { it.type == "reasoning" }) }
    val failed = parts.any { it.status == "error" }
    val now = if (running) parts.lastOrNull { it.status == "running" || it.status == "pending" } else null
    // a file being written is shown as it goes (WritingCard); one that was finished before the chat was opened isn't replayed
    val folded = remember { androidx.compose.runtime.mutableStateMapOf<String, Boolean>() }
    val seen = remember { HashSet<String>().apply { parts.forEach { p -> if (p.status == "completed" || p.status == "error") add(p.id) } } }
    val writing = fileInWork(parts, running, seen, folded.keys)
    val done = parts.filter { it !== now && (it !== writing || it.status == "completed") }
    Column(Modifier.fillMaxWidth().animateContentSize(tween(Mo.SMALL, easing = Mo.Out))) {
        if (open || writing == null || done.any { it !== writing }) Row(Modifier.hoverTap(Oc.round(8.dp)) { open = !open }.padding(horizontal = 6.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            Txt(summary(done.ifEmpty { parts }), size = 15.sp, color = if (failed) c.danger else c.textDim, maxLines = 1, modifier = Modifier.weight(1f, fill = false))
            Spacer(Modifier.width(4.dp))
            Icon(if (open) Ic.Chevron else Ic.ChevronRight, 14.dp, c.textDim)
        }
        // folded while it works: one quiet line says what runs right now, as on the phone
        if (!open && now != null && now !== writing) Row(Modifier.padding(start = 6.dp, bottom = 2.dp), verticalAlignment = Alignment.CenterVertically) {
            Txt(if (now.type == "reasoning") "Thinking" else now.title(), size = 13.sp, color = c.textDim, maxLines = 1, raw = now.type != "reasoning", family = if (now.tool == "bash") Oc.mono else null, modifier = Modifier.widthIn(max = 760.dp))
            Spacer(Modifier.width(8.dp)); Dots()
        }
        AnimatedVisibility(writing != null && !open, enter = expandVertically(tween(Mo.SMALL, easing = Mo.Out)) + fadeIn(tween(Mo.SMALL, easing = Mo.Out)), exit = shrinkVertically(tween(Mo.MEDIUM, easing = Mo.Out)) + fadeOut(tween(Mo.SMALL, easing = Mo.Out))) {
            // the last one stays drawn while the card folds
            var last by remember { mutableStateOf(writing) }
            if (writing != null) last = writing
            last?.let { w -> androidx.compose.runtime.key(w.id) { WritingCard(w, w.input?.str("filePath")?.substringAfterLast('/')) { folded[w.id] = true } } }
        }
        AnimatedVisibility(open, enter = expandVertically(tween(Mo.SMALL, easing = Mo.Out)) + fadeIn(tween(Mo.SMALL, easing = Mo.Out)), exit = shrinkVertically(tween(Mo.TAP, easing = Mo.Out)) + fadeOut(tween(Mo.TAP, easing = Mo.Out))) {
            Column(Modifier.padding(start = 6.dp, top = 2.dp, bottom = 4.dp).fillMaxWidth()) {
                parts.forEachIndexed { i, p -> androidx.compose.runtime.key(p.id.ifEmpty { "i$i" }) { StepRow(p, i == 0, i == parts.lastIndex, running) } }
            }
        }
    }
}

@Composable
internal fun Dots() {
    val c = Oc.c
    val t = rememberInfiniteTransition(label = "dots")
    val a by t.animateFloat(0.25f, 1f, infiniteRepeatable(tween(520), RepeatMode.Reverse), label = "a")
    Row(horizontalArrangement = Arrangement.spacedBy(3.dp)) {
        repeat(3) { i -> Box(Modifier.size(4.dp).graphicsLayer { alpha = if (i == 1) 1.25f - a else a }.clip(CircleShape).background(c.textDim)) }
    }
}

/** What the agent is doing now: the cl0udly cloud at work, or the measured "working 46s ›" line. */
@Composable
private fun OutcomeNote(id: String, busy: Boolean) {
    val c = Oc.c
    val outcome = app.cl0udly.ui.cloud.MascotSignals.outcome
    var reacting by remember { mutableStateOf(false) }
    LaunchedEffect(outcome) { if (outcome != null && System.currentTimeMillis() - outcome.at < 1000) { reacting = true; delay(1800); reacting = false } }
    androidx.compose.animation.AnimatedVisibility(
        !busy && reacting && outcome != null && outcome.sessionId == id && Oc.look.clouds,
        enter = androidx.compose.animation.fadeIn(tween(Mo.SMALL, easing = Mo.Out)), exit = androidx.compose.animation.fadeOut(tween(Mo.SMALL, easing = Mo.Out)),
    ) {
        var last by remember { mutableStateOf(outcome) }
        if (outcome != null) last = outcome
        Row(Modifier.padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            app.cl0udly.ui.cloud.CloudOutcomeGlyph(last?.ok == true, 28.dp)
            Spacer(Modifier.width(10.dp))
            Txt(if (last?.ok == true) "Done" else "That didn't work", size = 14.sp, color = c.textDim)
        }
    }
}

/** The plan was written after the last message of yours: it is this reply's, done or not. */
private fun planWritten(chat: app.cl0udly.data.Chat): Boolean =
    chat.messages.takeLastWhile { !it.info.isUser }.any { m -> m.parts.any { it.type == "tool" && it.raw.str("tool") == "todowrite" } }

/** Such a plan with something to show: it stands in the chat while the agent works, unless the one line was chosen. */
private fun planFresh(chat: app.cl0udly.data.Chat): Boolean = Graph.prefs.planPlace != "line" && planWritten(chat) && chat.todos.count { it.status != "cancelled" } >= 2

private fun workOf(last: ChatMessage?, id: String): Work {
    val running = last?.takeIf { !it.info.isUser }?.parts?.lastOrNull { it.type == "tool" && it.status in setOf("running", "pending") }
    return when {
        Graph.hub.statuses[id] == "retry" -> Work.Wait
        running != null -> when (running.tool) {
            "bash" -> Work.Run; "read" -> Work.Read; "edit", "patch" -> Work.Edit; "write" -> Work.Write
            "grep", "glob", "list" -> Work.Search; "webfetch" -> Work.Web; "todowrite" -> Work.Plan; else -> Work.Other
        }
        last?.info?.isUser != false -> Work.Think
        last.parts.lastOrNull()?.type == "reasoning" -> Work.Think
        else -> Work.Write
    }
}

@Composable
private fun Working(last: ChatMessage?, id: String) {
    val c = Oc.c
    val running = last?.takeIf { !it.info.isUser }?.parts?.lastOrNull { it.type == "tool" && it.status in setOf("running", "pending") }
    val work = workOf(last, id)
    val since = remember(id) { System.currentTimeMillis() }
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) { while (true) { delay(1000); now = System.currentTimeMillis() } }
    val label = Graph.hub.retryNote[id] ?: running?.title() ?: work.label
    if (Oc.look.clouds) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            CloudThinking(work, Modifier)
            Graph.hub.retryNote[id]?.let { Spacer(Modifier.width(10.dp)); Txt(it, size = 14.sp, color = c.warn, maxLines = 1, modifier = Modifier.widthIn(max = 520.dp)) }
            Spacer(Modifier.width(10.dp))
            Txt("${(now - since) / 1000}s", size = 14.sp, color = c.textDim.copy(alpha = 0.7f))
        }
    } else Row(verticalAlignment = Alignment.CenterVertically) {
        SpinDots()
        Spacer(Modifier.width(14.dp))
        Txt(label, size = 16.sp, color = c.textDim, maxLines = 1, modifier = Modifier.widthIn(max = 640.dp))
        Spacer(Modifier.width(10.dp))
        Txt("${(now - since) / 1000}s", size = 15.sp, color = c.textDim.copy(alpha = 0.7f))
    }
}

/** Four dots in a square that pulse in turn, in the accent (the measured indicator left of "working"). */
@Composable
private fun SpinDots() {
    val c = Oc.c
    val t = rememberInfiniteTransition(label = "spin")
    val p by t.animateFloat(0f, 4f, infiniteRepeatable(tween(1100)), label = "p")
    Box(Modifier.size(18.dp)) {
        listOf(Alignment.TopStart, Alignment.TopEnd, Alignment.BottomEnd, Alignment.BottomStart).forEachIndexed { i, a ->
            val k = ((p - i + 4) % 4).let { if (it < 1f) 1f - it * 0.6f else 0.4f }
            Box(Modifier.align(a).size(6.dp).graphicsLayer { alpha = k }.clip(CircleShape).background(c.accent))
        }
    }
}

// ---------- the agent asks ----------

@Composable
internal fun PermissionPanel(r: PermissionReq, helper: String? = null, helperKey: String = "") {
    val c = Oc.c
    Column(
        Modifier.fillMaxWidth().clip(Oc.round(M.composerRadius)).background(c.surface).border(1.dp, c.accent.copy(alpha = 0.5f), Oc.round(M.composerRadius)).padding(18.dp),
    ) {
        if (helper != null) Row(Modifier.padding(bottom = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            HelperGlyph("asking", 22.dp, helperKey); Spacer(Modifier.width(8.dp)); Txt("$helper asks", size = 13.sp, color = c.accent)
        }
        Txt("Allow ${r.permission}?", size = 16.sp, weight = FontWeight.SemiBold)
        val what = r.patterns.joinToString("\n").ifBlank { r.metadata.str("command") ?: r.metadata.str("filepath") ?: "" }
        if (what.isNotBlank()) {
            Spacer(Modifier.height(10.dp))
            Txt(what.take(800), size = 13.sp, family = Oc.mono, color = c.textDim, modifier = Modifier.fillMaxWidth().clip(Oc.round(8.dp)).background(c.codeBg).padding(10.dp))
        }
        Spacer(Modifier.height(14.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button("Allow once") { Graph.hub.replyPermission(r, "once") }
            Button("Always allow", primary = false) { Graph.hub.replyPermission(r, "always") }
            Spacer(Modifier.weight(1f))
            Button("Deny", primary = false) { Graph.hub.replyPermission(r, "reject") }
        }
    }
}

/** Claude's question card: numbered answers (keys 1–9), "Something else" with your own words, Skip. Several questions go one by one. */
@OptIn(androidx.compose.ui.ExperimentalComposeUiApi::class)
@Composable
private fun QuestionPanel(q: QuestionReq) {
    val c = Oc.c
    var step by remember(q.id) { mutableStateOf(0) }
    val answers = remember(q.id) { androidx.compose.runtime.mutableStateListOf<List<String>>() }
    val item = q.questions.getOrNull(step) ?: return
    var own by remember(q.id, step) { mutableStateOf("") }
    var typing by remember(q.id, step) { mutableStateOf(false) }
    val picked = remember(q.id, step) { androidx.compose.runtime.mutableStateListOf<String>() }
    val focus = remember { androidx.compose.ui.focus.FocusRequester() }
    fun answer(a: List<String>) {
        answers.add(a)
        if (answers.size >= q.questions.size) Graph.hub.replyQuestion(q, answers.toList()) else step++
    }
    fun choose(i: Int) {
        val o = item.options.getOrNull(i) ?: return
        if (item.multiple) { if (o.label in picked) picked.remove(o.label) else picked.add(o.label) } else answer(listOf(o.label))
    }
    LaunchedEffect(q.id, step) { kotlinx.coroutines.delay(40); runCatching { focus.requestFocus() } }
    Column(
        Modifier.fillMaxWidth().clip(Oc.round(M.composerRadius)).background(c.surface).border(1.dp, c.border, Oc.round(M.composerRadius))
            .focusRequester(focus).focusable()
            .onPreviewKeyEvent { e ->
                if (e.type != KeyEventType.KeyDown || typing) return@onPreviewKeyEvent false
                val n = when (e.key) { Key.One -> 0; Key.Two -> 1; Key.Three -> 2; Key.Four -> 3; Key.Five -> 4; Key.Six -> 5; Key.Seven -> 6; Key.Eight -> 7; Key.Nine -> 8; else -> -1 }
                if (n >= 0) { if (n == item.options.size && item.custom) typing = true else choose(n); true } else false
            }
            .padding(18.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            if (item.header.isNotBlank()) Txt(item.header, size = 13.sp, color = c.textDim, modifier = Modifier.weight(1f), raw = true)
            else Spacer(Modifier.weight(1f))
            if (q.questions.size > 1) Txt("${step + 1} of ${q.questions.size}", size = 12.sp, color = c.textDim)
        }
        Row(verticalAlignment = Alignment.Top) {
            Txt(item.question, Modifier.weight(1f).padding(bottom = 4.dp), size = 19.sp, weight = FontWeight.SemiBold, lineHeight = 26.sp, raw = true)
            Box(Modifier.size(32.dp).clip(Oc.round(8.dp)).hoverTap(Oc.round(8.dp)) { Graph.hub.replyQuestion(q, null) }, contentAlignment = Alignment.Center) { Icon(Ic.Close, 18.dp, c.textDim) }
        }
        // like the Claude app: numbered answers with their hints, thin lines between them instead of boxes
        item.options.forEachIndexed { i, o ->
            val on = o.label in picked
            Row(
                Modifier.fillMaxWidth().clip(Oc.round(10.dp)).hoverTap(Oc.round(10.dp), on) { choose(i) }.padding(horizontal = 4.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(Modifier.size(34.dp).clip(Oc.round(9.dp)).background(if (on) c.text else c.surfaceHigh), contentAlignment = Alignment.Center) {
                    if (on) Icon(Ic.Check, 16.dp, c.bg) else Txt("${i + 1}", size = 15.sp, color = c.textDim)
                }
                Spacer(Modifier.width(14.dp))
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Txt(o.label, size = 16.sp, raw = true)
                    if (o.description.isNotBlank()) Txt(o.description, size = 14.sp, color = c.textDim, raw = true)
                }
            }
            Box(Modifier.fillMaxWidth().height(1.dp).background(c.border))
        }
        if (item.custom) {
            if (!typing) Row(
                Modifier.fillMaxWidth().clip(Oc.round(10.dp)).hoverTap(Oc.round(10.dp)) { typing = true }.padding(horizontal = 4.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(Modifier.size(34.dp).clip(Oc.round(9.dp)).background(c.surfaceHigh), contentAlignment = Alignment.Center) { Icon(Ic.Edit, 16.dp, c.textDim) }
                Spacer(Modifier.width(14.dp))
                Txt("Something else", size = 16.sp, color = c.textDim)
            } else Field(own, { own = it }, "Type your answer and press Enter", Modifier.fillMaxWidth().clip(Oc.round(10.dp)).border(1.dp, c.accent, Oc.round(10.dp)).padding(12.dp)
                .onPreviewKeyEvent { e -> if (e.type == KeyEventType.KeyDown && e.key == Key.Enter && own.isNotBlank()) { answer(picked.toList() + own.trim()); true } else false }, size = 15)
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            if (item.multiple || own.isNotBlank()) Button("Answer") { answer(picked.toList() + listOfNotNull(own.trim().takeIf { it.isNotEmpty() })) }
            Spacer(Modifier.weight(1f))
            Txt("Esc to skip", size = 12.sp, color = c.textDim)
            Button("Skip", primary = false) { Graph.hub.replyQuestion(q, null) }
        }
    }
}

/**
 * The reply as it should look right now: new text comes out at a steady pace (faster when it falls
 * behind, so it catches up within ~0.6 s and a big lump flows in rather than lands) instead of in the server's lumps, and words come out whole,
 * so a half-typed word never jumps to the next line. The phone's copy works the same way.
 */
@Composable
private fun Typed(target: String, live: Boolean, content: @Composable (String) -> Unit) {
    val latest = rememberUpdatedState(target)
    var shown by remember { mutableIntStateOf(0) }
    var flowing by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        var acc = 0f
        var lastT = 0L
        while (true) {
            if (shown >= latest.value.length) {
                if (shown > latest.value.length) shown = latest.value.length
                val more = snapshotFlow { latest.value.length }
                // a short wait for the next words: with none the last ones get their full colour
                if (kotlinx.coroutines.withTimeoutOrNull(220) { more.first { it > shown } } == null) { flowing = false; more.first { it > shown } }
                lastT = 0L; acc = 0f
            }
            flowing = true
            val t = withFrameNanos { it }
            val dt = if (lastT == 0L) 1f / 60 else ((t - lastT) / 1e9f).coerceAtMost(0.05f)
            lastT = t
            acc += maxOf(120f, (latest.value.length - shown) / 0.6f) * dt
            val n = acc.toInt()
            if (n > 0) { acc -= n; shown = minOf(latest.value.length, shown + n) }
        }
    }
    val words by remember {
        derivedStateOf {
            val t = latest.value
            if (shown >= t.length) t else {
                var e = shown
                while (e < t.length && !t[e].isWhitespace()) e++
                t.substring(0, e)
            }
        }
    }
    val fresh = androidx.compose.animation.core.animateFloatAsState(if (flowing && Mo.enabled) 1f else 0f, tween(Mo.SCREEN, easing = Mo.Out), label = "fresh")
    val going = live || words.length < target.length
    val typing = remember(going, fresh) { Typing(going, fresh) }
    androidx.compose.runtime.CompositionLocalProvider(LocalTyping provides typing) { content(words) }
}

/**
 * The model's allowance ran out: not a red error but what happened and a way on: another free
 * model, with the last message sent to it again.
 */
/** What went wrong in plain words, a way on, and the raw message under "Details" (as on the phone). */
@Composable
private fun ErrorCard(name: String?, message: String, sessionId: String, modelKey: String? = null) {
    val c = Oc.c
    val m = message.lowercase()
    // the key works, only not for this model: the provider lists models a plan doesn't include ("API key is
    // not allowed to use model …"); before "api key" below, which would ask to sign in again for nothing
    val noAccess = m.contains("not allowed to use model") || m.contains("does not have access to model") || m.contains("no access to model") || m.contains("model_not_found") || m.contains("not available for your") // i18n-ignore
    val (title, hint) = when {
        noAccess -> "Your key can't use this model" to "The provider lists it, but your plan or key doesn't include it. Hide it from the menu and pick another."
        name == "ProviderAuthError" || m.contains("unauthorized") || m.contains("api key") || m.contains("401") ->
            "The model's service didn't accept the sign-in" to "Sign in again in Settings, or pick a model that needs no account."
        m.contains("context") && (m.contains("length") || m.contains("too long") || m.contains("maximum") || m.contains("window")) ->
            "This chat got too long for the model" to "Type /compact to free up room, or switch to a model with a bigger memory."
        m.contains("function.name") || m.contains("expected '") || m.contains("tool call") || m.contains("invalid json") ->
            "The model sent a broken step" to "It happens with some free models. Try again, or pick another model."
        m.contains("timeout") || m.contains("timed out") || m.contains("network") || m.contains("fetch failed") || m.contains("econn") || m.contains("unable to connect") ->
            "Couldn't reach the model's server" to "Check the connection and try again."
        // the provider (often a reseller) dropped the reply midway; it may have charged for the part it sent
        m.contains("stream_interrupted") || m.contains("stream interrupted") || m.contains("поток прерван") ->
            "The provider cut the reply off midway" to "This is on the provider's side. It may have charged for the part it sent, so check your balance there before trying again, or pick another model."
        m.contains("overloaded") || m.contains("503") || m.contains("502") || m.contains("unavailable") ->
            "The model's server is busy right now" to "Try again in a moment, or pick another model."
        else -> "Something went wrong with this reply" to "Try again, or pick another model."
    }
    var details by remember { mutableStateOf(false) }
    Column(Modifier.widthIn(max = 560.dp).clip(Oc.round(12.dp)).background(c.surface).border(1.dp, c.danger.copy(alpha = 0.3f), Oc.round(12.dp)).padding(16.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(Ic.Info, 16.dp, c.danger); Spacer(Modifier.width(10.dp))
            Txt(title, size = 14.sp, weight = FontWeight.Medium)
        }
        Txt(hint, size = 13.sp, color = c.textDim, modifier = Modifier.padding(top = 6.dp))
        Row(Modifier.padding(top = 12.dp), verticalAlignment = Alignment.CenterVertically) {
            if (noAccess && modelKey != null) Box(Modifier.clip(Oc.round(8.dp)).background(c.text).hoverTap(Oc.round(8.dp)) {
                if (modelKey !in Graph.prefs.hiddenModelSet) Graph.prefs.toggleHidden(modelKey)
                Graph.hub.toasts.tryEmit(app.cl0udly.data.I18n.t("Hidden. Settings, Models brings it back"))
            }.padding(horizontal = 14.dp, vertical = 7.dp)) {
                Txt("Hide this model", size = 13.sp, color = c.bg, weight = FontWeight.Medium)
            }
            else Box(Modifier.clip(Oc.round(8.dp)).background(c.text).hoverTap(Oc.round(8.dp)) { Graph.hub.retryLast(sessionId) }.padding(horizontal = 14.dp, vertical = 7.dp)) {
                Txt("Try again", size = 13.sp, color = c.bg, weight = FontWeight.Medium)
            }
            Spacer(Modifier.width(14.dp))
            Txt(if (details) "Hide details" else "Details", size = 13.sp, color = c.textDim, modifier = Modifier.hoverTap(Oc.round(6.dp)) { details = !details }.padding(4.dp))
        }
        if (details) Txt(message, size = 12.sp, color = c.textDim, family = Oc.mono, modifier = Modifier.padding(top = 8.dp))
    }
}

@Composable
private fun LimitCard(message: String, sessionId: String, why: app.cl0udly.data.Refusal.Kind, provider: String?) {
    val c = Oc.c
    val scope = rememberCoroutineScope()
    val next = remember { app.cl0udly.data.Limits.nextFree() }
    var details by remember { mutableStateOf(false) }
    Column(Modifier.widthIn(max = 560.dp).clip(Oc.round(12.dp)).background(c.surface).border(1.dp, c.border, Oc.round(12.dp)).padding(16.dp)) {
        Txt(when (why) {
            app.cl0udly.data.Refusal.Kind.Paid -> "This model costs money"
            app.cl0udly.data.Refusal.Kind.Copilot -> "This GitHub account can't use Copilot"
            app.cl0udly.data.Refusal.Kind.NoFree -> "Your key has no free use of this model"
            app.cl0udly.data.Refusal.Kind.KeyLimit -> "Your key's limit is used up"
            app.cl0udly.data.Refusal.Kind.Region -> "This model isn't available in your country"
            app.cl0udly.data.Refusal.Kind.Gone -> "This model was switched off"
            else -> "This model's limit is used up for now"
        }, size = 15.sp, weight = FontWeight.Medium)
        Txt(when (why) {
            app.cl0udly.data.Refusal.Kind.Copilot -> "Turn on Copilot Free in your GitHub settings, it costs nothing, then try again. Other models work as before."
            app.cl0udly.data.Refusal.Kind.Paid -> app.cl0udly.data.I18n.t("There is no money for it on your account:") + " " + (Graph.hub.picks.firstOrNull { it.provider.id == provider }?.provider?.name ?: provider ?: "OpenCode") + ". " + app.cl0udly.data.I18n.t("Add some there, or go on with a free model.")
            app.cl0udly.data.Refusal.Kind.NoFree -> "Google gives this one only to keys with billing turned on. Its smaller models, the ones with Flash in the name, usually have free requests."
            app.cl0udly.data.Refusal.Kind.KeyLimit -> "The provider counts requests for your key and stopped for now. It comes back later by itself; another model goes on right away."
            app.cl0udly.data.Refusal.Kind.Region -> "Its provider doesn't serve it where you are. Pick another one."
            app.cl0udly.data.Refusal.Kind.Gone -> "Its provider no longer runs it. Pick another one."
            else -> "Free models have their own daily allowance on OpenCode's side. Another model usually still works, and this one comes back later."
        }, size = 14.sp, color = c.textDim, modifier = Modifier.padding(top = 6.dp))
        Row(Modifier.padding(top = 12.dp), verticalAlignment = Alignment.CenterVertically) {
            if (why == app.cl0udly.data.Refusal.Kind.Copilot) { Button("Open Copilot settings") { Nav.openUrl("https://github.com/settings/copilot") }; Spacer(Modifier.width(8.dp)) }
            if (next != null) Button("Go on with ${next.label}") {
                val p = Graph.prefs
                p.providerId = next.provider.id; p.modelId = next.model.id; p.variant = ""
                val last = Graph.hub.chat(sessionId).messages.lastOrNull { it.info.isUser }
                val text = last?.parts?.filter { it.type == "text" && it.raw.str("synthetic") != "true" }?.joinToString("\n") { it.text }.orEmpty()
                if (text.isNotBlank()) Graph.scope.launch { Graph.hub.send(sessionId, text) }
            }
            Spacer(Modifier.width(12.dp))
            Txt(if (details) "Hide details" else "Details", size = 13.sp, color = c.textDim, modifier = Modifier.hoverTap(Oc.round(6.dp)) { details = !details }.padding(4.dp))
        }
        if (details) Txt(message, size = 13.sp, color = c.textDim, modifier = Modifier.padding(top = 8.dp))
    }
}


/** The message went out but the agent never started on it: a quiet card over the input. */
@Composable
private fun StallCard(s: app.cl0udly.data.Hub.Stall, onAgain: () -> Unit, onHide: () -> Unit) {
    val c = Oc.c
    Column(
        Modifier.padding(bottom = 8.dp).fillMaxWidth().clip(Oc.round(14.dp))
            .background(androidx.compose.ui.graphics.lerp(c.surface, c.surfaceHigh, 0.5f)).border(1.dp, c.border, Oc.round(14.dp))
            .padding(start = 14.dp, end = 14.dp, top = 12.dp, bottom = 12.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(24.dp).clip(androidx.compose.foundation.shape.CircleShape).background(c.warn.copy(alpha = 0.13f)), contentAlignment = Alignment.Center) { Icon(Ic.Info, 14.dp, c.warn) }
            Spacer(Modifier.width(10.dp))
            Txt("The reply didn't start", size = 14.sp, weight = FontWeight.SemiBold)
        }
        Txt(
            "The message reached the server, but the agent never began on it. Send it again, or pick another model if it keeps happening.",
            Modifier.padding(start = 34.dp, top = 4.dp), size = 13.sp, color = c.textDim,
        )
        s.error?.let { Txt(it.lineSequence().first().take(240), Modifier.padding(start = 34.dp, top = 6.dp), size = 12.sp, color = c.textDim, family = Oc.mono, maxLines = 2, raw = true) }
        Row(Modifier.padding(start = 34.dp, top = 10.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button("Send again", onClick = onAgain)
            Button("Hide", primary = false, onClick = onHide)
        }
    }
}

/** The message a search result pointed to: a flat accent tint that fades in fast and out slowly. */
@Composable
private fun foundMark(on: Boolean): Modifier {
    val a by androidx.compose.animation.core.animateFloatAsState(if (on) 1f else 0f, tween(if (on) 150 else 600), label = "found")
    return if (a > 0f) Modifier.background(Oc.c.accent.copy(alpha = 0.12f * a), Oc.round(14.dp)) else Modifier
}

/** "Compacted conversation" between two lines; a click shows the summary the model kept. */
@Composable
private fun CompactedLine(summary: String, done: Boolean) {
    val c = Oc.c
    var open by remember { mutableStateOf(false) }
    Column(Modifier.fillMaxWidth().padding(vertical = 6.dp)) {
        Row(
            Modifier.fillMaxWidth().then(if (done && summary.isNotBlank()) Modifier.hoverTap(Oc.round(10.dp)) { open = !open } else Modifier).padding(vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(Modifier.weight(1f).height(1.dp).background(c.border))
            Txt(if (done) "Compacted conversation" else "Compacting the conversation…", Modifier.padding(horizontal = 14.dp), size = 14.sp, color = c.textDim)
            Box(Modifier.weight(1f).height(1.dp).background(c.border))
        }
        AnimatedVisibility(
            open,
            enter = androidx.compose.animation.fadeIn(tween(Mo.SMALL, easing = Mo.Out)) + androidx.compose.animation.expandVertically(tween(Mo.MEDIUM, easing = Mo.Out)),
            exit = androidx.compose.animation.fadeOut(tween(Mo.TAP, easing = Mo.Out)) + androidx.compose.animation.shrinkVertically(tween(Mo.SMALL, easing = Mo.Out)),
        ) {
            Column(Modifier.fillMaxWidth().clip(Oc.round(14.dp)).border(1.dp, c.border, Oc.round(14.dp)).padding(16.dp)) {
                Txt("What the model kept", size = 12.sp, color = c.textDim)
                Spacer(Modifier.height(8.dp))
                Txt(summary, size = 13.sp, color = c.textDim, lineHeight = 19.sp, raw = true)
            }
        }
    }
}
