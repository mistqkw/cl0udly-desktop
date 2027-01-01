package app.cl0udly.ui

import app.cl0udly.ui.theme.Mo
import almost.ears.InkOrb
import almost.ears.LiveText
import almost.ears.OrbMood

import app.cl0udly.data.Levels
import androidx.compose.runtime.rememberCoroutineScope
import kotlinx.coroutines.launch
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.foundation.gestures.detectTapGestures
import app.cl0udly.data.Helpers
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateContentSize
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.runtime.key
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.draganddrop.dragAndDropTarget
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.verticalScroll
import androidx.compose.ui.graphics.toComposeImageBitmap
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.Color
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.isCtrlPressed
import androidx.compose.ui.input.key.isShiftPressed
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.layout.layout
import app.cl0udly.ui.kit.tap
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.cl0udly.Graph
import app.cl0udly.data.Pick
import app.cl0udly.ui.kit.Ic
import app.cl0udly.ui.kit.Icon
import app.cl0udly.ui.kit.IconButton
import app.cl0udly.ui.kit.Pop
import app.cl0udly.ui.kit.PopDivider
import app.cl0udly.ui.kit.PopHeader
import app.cl0udly.ui.kit.PopItem
import app.cl0udly.ui.kit.Side
import app.cl0udly.ui.kit.Txt
import app.cl0udly.ui.kit.hoverTap
import app.cl0udly.ui.theme.Oc
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import androidx.compose.runtime.snapshotFlow

/** What the input is doing right now: the mascot looks down at it while someone types. */
object ComposerState {
    var typing by mutableStateOf(false)
}

/** One suggestion under "/" or "@". */
private data class Suggest(val insert: String, val label: String, val sub: String?, val ic: Ic)

/**
 * The input. [big] is the home screen's (text on top, tools under it); the chat's is the measured
 * one-row field (56 px, radius 14) with the model and the permission mode under it on the right.
 * "/" lists slash commands, "@" finds files in the project, "+" adds files, folders, skills.
 */
@Composable
fun Composer(
    big: Boolean,
    busy: Boolean,
    onSend: (String, List<String>) -> Unit,
    onStop: () -> Unit = {},
    placeholder: String = "How can I help you today?",
    modifier: Modifier = Modifier,
    directory: String? = null,
    sessionId: String? = null,
    below: @Composable (() -> Unit)? = null,
    /** The chat whose unsent text is kept: it comes back when you return, even after a restart. */
    draftKey: String? = null,
    /** Over the chat, which shows a little through it. */
    floating: Boolean = false,
    /** What the cloud on the input offers to send next, dim in the empty field: Tab writes it in, a click on the cloud shows the next one. */
    offers: List<String> = emptyList(),
    /** Something typed while the agent works offers how it goes in (BusySend). */
    busyChoice: Boolean = false,
) {
    val c = Oc.c
    var value by remember(draftKey) { mutableStateOf(draftKey?.let { Graph.prefs.draft(it) }.orEmpty().let { TextFieldValue(it, TextRange(it.length)) }) }
    if (draftKey != null) {
        LaunchedEffect(draftKey) { snapshotFlow { value.text }.collectLatest { delay(300); Graph.prefs.setDraft(draftKey, it) } }
        androidx.compose.runtime.DisposableEffect(draftKey) { onDispose { Graph.prefs.setDraft(draftKey, value.text) } }
    }
    var focused by remember { mutableStateOf(false) }
    val focus = remember { FocusRequester() }
    val border by animateColorAsState(if (focused) c.textDim.copy(alpha = 0.6f) else c.border, tween(Mo.SMALL, easing = Mo.Out), label = "border")
    LaunchedEffect(Unit) { runCatching { focus.requestFocus() } }
    LaunchedEffect(ComposerPrefill.text) {
        val t = ComposerPrefill.text ?: return@LaunchedEffect
        value = TextFieldValue(t, TextRange(t.length)); ComposerPrefill.text = null
        runCatching { focus.requestFocus() }
    }
    LaunchedEffect(value.text, focused) { ComposerState.typing = focused && value.text.isNotEmpty() }

    // the word under the cursor decides the suggestions: "/cmd" at the start, "@file" anywhere
    val word = remember(value) {
        val t = value.text; val at = value.selection.start.coerceIn(0, t.length)
        val start = t.lastIndexOfAny(charArrayOf(' ', '\n'), (at - 1).coerceAtLeast(0)).let { if (it < 0 || at == 0) 0 else it + 1 }
        if (start <= at) t.substring(start, at) to start else "" to at
    }
    var files by remember { mutableStateOf<List<String>>(emptyList()) }
    LaunchedEffect(word.first) {
        if (word.first.startsWith("@") && word.first.length >= 2) {
            delay(120)
            files = runCatching { Graph.api.findFiles(word.first.drop(1), directory) }.getOrDefault(emptyList())
        } else files = emptyList()
    }
    val suggestions = remember(word, files, Graph.hub.commands) {
        val w = word.first
        when {
            w.startsWith("/") && word.second == 0 && !value.text.contains(' ') -> (
                listOf(Suggest("/compact ", "compact", "Summarize the session to free up context", Ic.Layers)) +
                    Graph.hub.commands.map { Suggest("/${it.name} ", it.name, it.description, if (it.source == "skill") Ic.Bulb else Ic.Slash) }
                ).filter { it.label.startsWith(w.drop(1), true) }.take(10)
            w.startsWith("@") -> files.map { Suggest("@$it ", it.substringAfterLast('/'), it, iconFor(it)) }
            else -> emptyList()
        }
    }
    var sel by remember(suggestions) { mutableIntStateOf(0) }
    fun accept(s: Suggest) {
        val t = value.text; val start = word.second; val end = value.selection.start
        val nt = t.substring(0, start) + s.insert + t.substring(end)
        value = TextFieldValue(nt, TextRange(start + s.insert.length))
    }
    var offerAt by remember(offers) { mutableIntStateOf(0) }
    val offered = offers.getOrNull(offerAt)?.takeIf { !busy && value.text.isEmpty() && Draft.files.isEmpty() && Draft.quotes.isEmpty() && app.cl0udly.data.Voice.state == app.cl0udly.data.Voice.State.Idle }
    fun insert(s: String) {
        val t = value.text; val at = value.selection.start
        value = TextFieldValue(t.substring(0, at) + s + t.substring(value.selection.end), TextRange(at + s.length))
        runCatching { focus.requestFocus() }
    }
    fun send() {
        val t = Draft.withQuotes(value.text.trim())
        val files = Draft.files.toList()
        if (t.isEmpty() && files.isEmpty()) return
        onSend(t, files); value = TextFieldValue(""); Draft.files.clear(); Draft.quotes.clear()
    }
    fun attach(paths: List<String>) { Draft.add(paths); runCatching { focus.requestFocus() } }
    LaunchedEffect(Draft.setText) {
        val t = Draft.setText ?: return@LaunchedEffect
        Draft.setText = null
        value = TextFieldValue(t, TextRange(t.length)); runCatching { focus.requestFocus() }
    }

    // dictation: the mic listens, stopping it puts the recognized text at the cursor
    val voice = app.cl0udly.data.Voice
    val listening = voice.state != app.cl0udly.data.Voice.State.Idle
    fun said(t: String, thenSend: Boolean) {
        if (t.isNotBlank()) {
            val before = value.text.substring(0, value.selection.start)
            insert(if (before.isNotEmpty() && !before.last().isWhitespace()) " $t" else t)
        }
        if (thenSend) send()
    }
    fun toggleVoice() {
        when (voice.state) {
            app.cl0udly.data.Voice.State.Idle -> voice.start { Graph.hub.toasts.tryEmit(it) }
            app.cl0udly.data.Voice.State.Listening -> voice.stop({ said(it, false) }, { Graph.hub.toasts.tryEmit(it) })
            else -> {}
        }
    }
    fun voiceSend() = voice.stop({ said(it, true) }, { Graph.hub.toasts.tryEmit(it) })
    androidx.compose.runtime.DisposableEffect(Unit) { onDispose { voice.cancel() } }

    val field = @Composable { mod: Modifier ->
        // grows line by line instead of jumping; past eight lines it scrolls inside
        Box(mod.animateContentSize(tween(Mo.SMALL, easing = Mo.Out)), contentAlignment = Alignment.CenterStart) {
            if (value.text.isEmpty() && voice.words.isEmpty()) Txt(
                when (voice.state) { app.cl0udly.data.Voice.State.Listening -> "Listening…"; app.cl0udly.data.Voice.State.Transcribing -> "Writing it down…"; else -> offered ?: placeholder }, raw = offered != null && !listening,
                size = M.body, color = c.textDim, maxLines = 1, italic = listening,
            )
            val live = voice.words
            if (live.isNotEmpty()) {
                // the words where they will stand, while they are said; the field under them keeps the keys
                val down = androidx.compose.foundation.rememberScrollState()
                LaunchedEffect(down.maxValue) { down.animateScrollTo(down.maxValue, tween(Mo.SMALL, easing = Mo.Out)) }
                LiveText(
                    value.text.substring(0, value.selection.start), live, TextStyle(color = c.text, fontSize = M.body, lineHeight = M.bodyLine, fontFamily = Oc.body), c.textDim,
                    { voice.level() }, voice.state == app.cl0udly.data.Voice.State.Listening, Mo.enabled, Modifier.fillMaxWidth().heightIn(max = 190.dp).then(Modifier.verticalScroll(down)).padding(end = 16.dp),
                )
            }
            BasicTextField(
                value, { value = it },
                modifier = (if (live.isNotEmpty()) Modifier.matchParentSize().graphicsLayer { alpha = 0f } else Modifier.fillMaxWidth()).focusRequester(focus).onFocusChanged { focused = it.isFocused }
                    .onPreviewKeyEvent { e ->
                        if (e.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
                        if (suggestions.isNotEmpty()) when (e.key) {
                            Key.DirectionDown -> { sel = (sel + 1) % suggestions.size; return@onPreviewKeyEvent true }
                            Key.DirectionUp -> { sel = (sel - 1 + suggestions.size) % suggestions.size; return@onPreviewKeyEvent true }
                            Key.Tab, Key.Enter -> { accept(suggestions[sel.coerceIn(0, suggestions.lastIndex)]); return@onPreviewKeyEvent true }
                            else -> {}
                        }
                        when {
                            offered != null && e.key == Key.Tab && !e.isShiftPressed -> { insert(offered); true }
                            // while listening: Enter writes it down and sends, Esc drops the recording
                            listening && e.key == Key.Enter -> { voiceSend(); true }
                            listening && e.key == Key.Escape -> { voice.cancel(); true }
                            e.key == Key.M && e.isCtrlPressed && e.isShiftPressed -> { toggleVoice(); true }
                            e.key == Key.Enter && e.isShiftPressed -> { insert("\n"); true }
                            e.key == Key.Enter -> { send(); true }
                            e.key == Key.U && e.isCtrlPressed -> { Pickers.files { attach(it) }; true }
                            // a copied picture or files from the file manager become attachments; plain text pastes as usual
                            e.key == Key.V && e.isCtrlPressed && !e.isShiftPressed -> app.cl0udly.data.Attachments.fromClipboard().let { got -> if (got.isNotEmpty()) { attach(got); true } else false }
                            else -> false
                        }
                    },
                textStyle = TextStyle(color = c.text, fontSize = M.body, lineHeight = M.bodyLine, fontFamily = Oc.body),
                cursorBrush = SolidColor(c.accent),
                maxLines = 8,
            )
        }
    }
    val shape = Oc.round(if (big) 20.dp else M.composerRadius)
    // the mic stays put: you can add a few words by voice to what's already typed
    val micShown = true
    Column(modifier) {
        // folder · branch in Code (Settings → Layout); a click opens Git
        if (Graph.prefs.composerChips && directory != null && directory != app.cl0udly.data.CHAT_DIR) ComposerChips(directory, sessionId, folder = !big)
        // "/" and "@" suggestions sit right above the field
        Box(Modifier.fillMaxWidth()) {
            Pop(suggestions.isNotEmpty() && focused, { value = TextFieldValue(value.text + " ", TextRange(value.text.length + 1)) }, Side.Above, width = 420.dp, focusable = false) {
                PopHeader(if (word.first.startsWith("/")) "Commands" else "Files")
                suggestions.forEachIndexed { i, s ->
                    Box(Modifier.background(if (i == sel) c.surfaceHigh.copy(alpha = 0.6f) else c.surface, Oc.round(8.dp))) {
                        PopItem(s.label, s.ic, sub = s.sub?.take(90)) { accept(s); runCatching { focus.requestFocus() } }
                    }
                }
            }
        }
        androidx.compose.animation.AnimatedVisibility(
            busyChoice && busy && (value.text.isNotBlank() || Draft.files.isNotEmpty() || Draft.quotes.isNotEmpty()),
            enter = androidx.compose.animation.fadeIn(tween(Mo.SMALL, easing = Mo.Out)) + androidx.compose.animation.expandVertically(tween(Mo.SMALL, easing = Mo.Out)),
            exit = androidx.compose.animation.fadeOut(tween(Mo.SMALL, easing = Mo.Out)) + androidx.compose.animation.shrinkVertically(tween(Mo.SMALL, easing = Mo.Out)),
        ) { Box(Modifier.padding(bottom = 8.dp)) { Segmented(app.cl0udly.data.BUSY_SEND, Graph.prefs.busySend) { Graph.prefs.busySend = it } } }
        if (Oc.look.clouds) Perch(offered != null) { if (offers.size > 1) offerAt = (offerAt + 1) % offers.size }
        if (big) {
            Column(Modifier.fillMaxWidth().clip(shape).background(c.surface).border(1.dp, border, shape).frostEdge(busy, if (big) 20.dp else M.composerRadius).padding(start = 18.dp, end = 12.dp, top = 18.dp, bottom = 12.dp)) {
                AttachRow()
                field(Modifier.fillMaxWidth().heightIn(min = 30.dp).padding(end = 6.dp))
                Spacer(Modifier.size(14.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    PlusMenu(::insert, ::attach)
                    Spacer(Modifier.weight(1f))
                    MicSlot(micShown) { MicButton(voice.state, ::toggleVoice, { voice.start { Graph.hub.toasts.tryEmit(it) } }, { voice.stop({ said(it, false) }, { Graph.hub.toasts.tryEmit(it) }) }); Spacer(Modifier.width(6.dp)) }
                    SendButton(busy, value.text.isNotBlank() || Draft.files.isNotEmpty() || Draft.quotes.isNotEmpty(), ::send, onStop, listening, ::voiceSend)
                }
            }
        } else {
            Column(Modifier.fillMaxWidth().clip(shape).background(if (floating) c.surface.copy(alpha = 0.95f) else c.surface).border(1.dp, border, shape).frostEdge(busy, if (big) 20.dp else M.composerRadius).animateContentSize(tween(Mo.SMALL, easing = Mo.Out))) {
            if (Draft.quotes.isNotEmpty()) Box(Modifier.padding(start = 12.dp, end = 12.dp, top = 10.dp)) { QuoteRow() }
            if (Draft.files.isNotEmpty()) Box(Modifier.padding(start = 12.dp, end = 12.dp, top = 10.dp)) { AttachRow() }
            Row(
                Modifier.fillMaxWidth().heightIn(min = M.composerHeight).padding(start = 12.dp, end = 10.dp, top = 8.dp, bottom = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                PlusMenu(::insert, ::attach)
                Spacer(Modifier.width(8.dp))
                field(Modifier.weight(1f))
                Spacer(Modifier.width(10.dp))
                SendButton(busy, offered != null || value.text.isNotBlank() || Draft.files.isNotEmpty() || Draft.quotes.isNotEmpty(), { if (offered != null) onSend(offered, emptyList()) else send() }, onStop, listening, ::voiceSend)
                MicSlot(micShown) { Spacer(Modifier.width(6.dp)); MicButton(voice.state, ::toggleVoice, { voice.start { Graph.hub.toasts.tryEmit(it) } }, { voice.stop({ said(it, false) }, { Graph.hub.toasts.tryEmit(it) }) }) }
            }
            }
        }
        Row(Modifier.fillMaxWidth().padding(top = 10.dp, end = 6.dp), verticalAlignment = Alignment.CenterVertically) {
            // the folder on the left takes what the model and the rest leave: in a narrow window it ends with "…"
            Box(Modifier.weight(1f), contentAlignment = Alignment.CenterStart) { below?.invoke() }
            VoiceWave(voice.state)
            if (sessionId != null) ContextRing(sessionId)
            ModelPicker()
            PermissionChip()
            PlanChip()
        }
    }
}

/** The cloud sitting on the input's top edge. It takes no room of its own, so nothing moves when it comes and goes. */
@Composable
private fun Perch(shown: Boolean, onTap: () -> Unit) {
    val d = androidx.compose.ui.platform.LocalDensity.current
    // whole pixels a cell, else a gap shows between the cloud and the edge it sits on
    val side = with(d) { (kotlin.math.floor(38.dp.toPx() / 12f) * 12f).toDp() }
    val seen by androidx.compose.animation.core.animateFloatAsState(if (shown) 1f else 0f, tween(Mo.SMALL, easing = Mo.Out), label = "perch")
    if (seen == 0f && !shown) return
    Box(
        Modifier.layout { m, cons ->
            val p = m.measure(cons.copy(minWidth = 0, minHeight = 0))
            layout(0, 0) { p.placeWithLayer(36.dp.roundToPx(), -p.height) { alpha = seen; translationY = (1f - seen) * 6.dp.toPx() } }
        }.tap(onClick = onTap),
    ) { app.cl0udly.ui.cloud.MiniCloudIcon(side, app.cl0udly.ui.cloud.MiniMood.Idle) }
}

/**
 * Send turns into a stop square while the agent works (Claude desktop: same spot). While dictating it's
 * a plain ↵: it writes the speech down and sends it.
 */
@Composable
private fun SendButton(busy: Boolean, ready: Boolean, onSend: () -> Unit, onStop: () -> Unit, listening: Boolean = false, onVoiceSend: () -> Unit = {}) {
    val c = Oc.c
    if (listening) {
        IconButton(Ic.Return, onVoiceSend, size = 34.dp, icon = 20.dp, tint = c.text)
        return
    }
    val bg by animateColorAsState(if (busy || ready) c.text else c.surfaceHigh, tween(Mo.SMALL, easing = Mo.Out), label = "send")
    Box(
        Modifier.size(34.dp).clip(Oc.pill).background(bg)
            .hoverTap(Oc.pill) { if (busy && !ready) onStop() else onSend() },
        contentAlignment = Alignment.Center,
    ) {
        AnimatedContent(busy && !ready, transitionSpec = {
            // the arrow comes up from below, the stop square grows in place
            val enter = if (targetState) scaleIn(tween(Mo.SMALL, easing = Mo.Out), 0.6f) + fadeIn(tween(Mo.TAP, easing = Mo.Out))
            else androidx.compose.animation.slideInVertically(tween(Mo.SMALL, easing = Mo.Out)) { it / 2 } + fadeIn(tween(Mo.TAP, easing = Mo.Out))
            enter togetherWith (fadeOut(tween(Mo.TAP, easing = Mo.Out)) + androidx.compose.animation.scaleOut(tween(Mo.TAP, easing = Mo.Out), 0.8f))
        }, label = "sendIcon") { stop ->
            if (stop) Icon(Ic.Stop, 14.dp, c.bg) else Icon(Ic.ArrowUp, 18.dp, if (ready) c.bg else c.textDim, stroke = 2f)
        }
    }
}

/** Folds the mic sideways when there's something to send. */
@Composable
private fun androidx.compose.foundation.layout.RowScope.MicSlot(shown: Boolean, content: @Composable () -> Unit) {
    androidx.compose.animation.AnimatedVisibility(
        shown,
        enter = fadeIn(tween(Mo.SMALL, easing = Mo.Out)) + androidx.compose.animation.expandHorizontally(tween(Mo.SMALL, easing = Mo.Out)),
        exit = fadeOut(tween(Mo.TAP, easing = Mo.Out)) + androidx.compose.animation.shrinkHorizontally(tween(Mo.SMALL, easing = Mo.Out)),
    ) { Row(verticalAlignment = Alignment.CenterVertically) { content() } }
}

/**
 * The microphone: click to talk, click again to put the words in the field (Ctrl+Shift+M). With "Hold the
 * mic" on (Settings → Layout) holding it records and letting go puts the words in.
 */
@Composable
private fun MicButton(state: app.cl0udly.data.Voice.State, onClick: () -> Unit, holdStart: () -> Unit, holdEnd: () -> Unit) {
    val c = Oc.c
    val on = state != app.cl0udly.data.Voice.State.Idle
    // Claude's blue while it listens, whatever the theme's accent is
    val blue = Color(0xFF5B9CF6)
    val bg by animateColorAsState(if (on) blue.copy(alpha = 0.18f) else Color.Transparent, tween(Mo.SMALL, easing = Mo.Out), label = "micBg")
    val tint by animateColorAsState(if (on) blue else c.textDim, tween(Mo.SMALL, easing = Mo.Out), label = "mic")
    val scope = androidx.compose.runtime.rememberCoroutineScope()
    val hold = Graph.prefs.micHold
    var held by remember { mutableStateOf(false) }
    Box(
        Modifier.size(34.dp).clip(Oc.round(9.dp)).background(bg).hoverTap(Oc.round(9.dp)) {}
            .pointerInput(hold) {
                detectTapGestures(onPress = {
                    held = false
                    val timer = scope.launch { delay(350); if (hold && state == app.cl0udly.data.Voice.State.Idle) { held = true; holdStart() } }
                    tryAwaitRelease()
                    timer.cancel()
                    if (held) holdEnd() else onClick()
                })
            },
        contentAlignment = Alignment.Center,
    ) {
        Icon(Ic.Mic, 19.dp, tint)
    }
}

/**
 * The voice under the field while dictating: a ball of ink with waves to both sides. While the last words are
 * written down, the waves go back into it.
 */
@Composable
private fun VoiceWave(state: app.cl0udly.data.Voice.State) {
    val c = Oc.c
    val shown = state != app.cl0udly.data.Voice.State.Idle
    val alpha by animateFloatAsState(if (shown) 1f else 0f, tween(Mo.SMALL, easing = Mo.Out), label = "wave")
    if (alpha == 0f) return
    val levels = app.cl0udly.data.Voice.levels
    val writing = state == app.cl0udly.data.Voice.State.Transcribing
    // as on the phone: a ball of ink listens, and the voice runs out of it to both sides, lower and paler on its way
    val grow = remember { androidx.compose.animation.core.Animatable(0f) }
    LaunchedEffect(shown) { if (shown) { grow.snapTo(0f); grow.animateTo(1f, tween(Mo.SCREEN, easing = Mo.Out)) } }
    val out by animateFloatAsState(if (writing) 0f else 1f, tween(Mo.SMALL, easing = Mo.Out), label = "waves")
    val eased = remember { FloatArray(app.cl0udly.data.Voice.BARS) }
    var frame by remember { androidx.compose.runtime.mutableLongStateOf(0L) }
    LaunchedEffect(shown) {
        while (shown) androidx.compose.runtime.withFrameMillis {
            for (i in eased.indices) eased[i] += (levels.getOrElse(levels.lastIndex - i) { 0f } - eased[i]) * 0.35f
            frame = System.currentTimeMillis()
        }
    }
    Box(Modifier.padding(end = 14.dp).width(168.dp).height(30.dp).graphicsLayer { this.alpha = alpha }, contentAlignment = Alignment.Center) {
        androidx.compose.foundation.Canvas(Modifier.width(168.dp).height(22.dp)) {
            val w = 2.dp.toPx(); val step = 5.dp.toPx(); val from = 20.dp.toPx(); val room = size.width / 2 - from
            val now = frame
            for (i in eased.indices) {
                val at = i * step
                if (at > room) break
                val far = at / room
                val breath = 0.07f + 0.05f * ((kotlin.math.sin(now / 260.0 - i * 0.5).toFloat() + 1f) / 2f)
                val v = maxOf(eased[i], breath) * (1f - 0.55f * far) * (grow.value * 1.5f - far * 0.5f).coerceIn(0f, 1f) * out
                val h = (size.height * v).coerceAtLeast(w * out)
                for (side in intArrayOf(-1, 1)) drawRoundRect(
                    c.text.copy(alpha = (1f - far) * out), androidx.compose.ui.geometry.Offset(size.width / 2 + side * (from + at) - w / 2, (size.height - h) / 2),
                    androidx.compose.ui.geometry.Size(w, h), androidx.compose.ui.geometry.CornerRadius(w / 2),
                )
            }
        }
        InkOrb(
            if (writing) OrbMood.Thinking else OrbMood.Listening, { app.cl0udly.data.Voice.level() },
            Modifier.size(30.dp).graphicsLayer { scaleX = grow.value; scaleY = grow.value }, c.isDark, Mo.enabled, grid = 40, image = ::orbImage,
        )
    }
}

/** ARGB points to a picture. */
private fun orbImage(px: IntArray, side: Int): androidx.compose.ui.graphics.ImageBitmap {
    val bytes = java.nio.ByteBuffer.allocate(px.size * 4).order(java.nio.ByteOrder.LITTLE_ENDIAN).also { it.asIntBuffer().put(px) }.array()
    val info = org.jetbrains.skia.ImageInfo(side, side, org.jetbrains.skia.ColorType.BGRA_8888, org.jetbrains.skia.ColorAlphaType.UNPREMUL)
    return org.jetbrains.skia.Image.makeRaster(info, bytes, side * 4).toComposeImageBitmap()
}

/** "+": files, a folder, slash commands, skills, MCP servers, the agent (Claude desktop's + menu). */
@Composable
private fun PlusMenu(insert: (String) -> Unit, attach: (List<String>) -> Unit) {
    val hub = Graph.hub
    var open by remember { mutableStateOf(false) }
    Box {
        IconButton(Ic.Plus, { open = true }, tint = Oc.c.textDim, selected = open)
        // Settings → Layout: the short menu (files, skills, connectors, the rest under More) or the full one
        if (Graph.prefs.plusStyle == "popover") Pop(open, { open = false }, Side.Above, minWidth = 250.dp) {
            PopItem("Add files or photos", Ic.File, hint = "Ctrl+U") { open = false; Pickers.files { attach(it) } }
            PopItem("Add folder", Ic.Folder) { open = false; Pickers.folder("Add a folder") { attach(listOf(it)) } }
            PopDivider()
            PopItem("Skills", Ic.Bulb, submenu = { close ->
                val skills = hub.skills
                if (skills.isEmpty()) PopItem("No skills yet", enabled = false)
                skills.take(20).forEach { s -> PopItem(s.name, sub = s.description?.take(80)) { close(); open = false; insert("/${s.name} ") } }
            })
            PopItem("Connectors (MCP)", Ic.Box) { open = false; Nav.settings = "capabilities" }
            PopItem("More", Ic.More, submenu = { close ->
                PopItem("Slash commands", Ic.Slash) { close(); open = false; insert("/") }
                PopItem("Agent: " + Graph.prefs.agent.replaceFirstChar { it.uppercase() }, Ic.Layers, submenu = { close2 -> // i18n-ignore
                    hub.agents.forEach { a -> PopItem(a.replaceFirstChar { it.uppercase() }, checked = Graph.prefs.agent == a) { Graph.prefs.agent = a; close2(); close(); open = false } }
                })
                PopItem("Plan mode", Ic.Sections, sub = "Reads and plans, changes nothing", checked = Graph.prefs.agent == "plan") {
                    app.cl0udly.data.AgentSettings.toggleMode(); close(); open = false
                }
                PopItem("Orchestra", Ic.Layers, value = helpersLabel(), submenu = { close2 -> SubAgentsMenu { close2(); close(); open = false } })
            })
        } else Pop(open, { open = false }, Side.Above, minWidth = 250.dp) {
            PopItem("Add files or photos", Ic.File, hint = "Ctrl+U") { open = false; Pickers.files { attach(it) } }
            PopItem("Add folder", Ic.Folder) { open = false; Pickers.folder("Add a folder") { attach(listOf(it)) } }
            PopItem("Slash commands", Ic.Slash) { open = false; insert("/") }
            PopDivider()
            PopItem("Skills", Ic.Bulb, submenu = { close ->
                val skills = hub.skills
                if (skills.isEmpty()) PopItem("No skills yet", enabled = false)
                skills.take(20).forEach { s -> PopItem(s.name, sub = s.description?.take(80)) { close(); open = false; insert("/${s.name} ") } }
            })
            PopItem("Agent", Ic.Layers, value = Graph.prefs.agent.replaceFirstChar { it.uppercase() }, submenu = { close ->
                hub.agents.forEach { a ->
                    PopItem(a.replaceFirstChar { it.uppercase() }, sub = when (a) { "build" -> "Edits files and runs commands"; "plan" -> "Reads and plans, changes nothing"; else -> null }, checked = Graph.prefs.agent == a) {
                        Graph.prefs.agent = a; close(); open = false
                    }
                }
            })
            PopItem("Plan mode", Ic.Sections, sub = "Reads and plans, changes nothing", checked = Graph.prefs.agent == "plan") {
                app.cl0udly.data.AgentSettings.toggleMode(); open = false
            }
            PopItem("Orchestra", Ic.Layers, value = helpersLabel(), submenu = { close -> SubAgentsMenu { close(); open = false } })
            PopItem("Connectors (MCP)", Ic.Box) { open = false; Nav.settings = "capabilities" }
        }
    }
}

/** Claude's picker: the four latest models with number keys, Effort and More models to the side. */
@Composable
fun ModelPicker() {
    val c = Oc.c
    val prefs = Graph.prefs
    val hub = Graph.hub
    var open by remember { mutableStateOf(false) }
    val pick = hub.pick
    val visible = hub.picks.filter { it.key !in prefs.hiddenModelSet }
    val top = (prefs.recentModelList.mapNotNull { k -> visible.firstOrNull { it.key == k } } + listOfNotNull(pick) + visible).distinct().take(4)
    val mega = prefs.megaEnabled && prefs.megaArmed
    fun choose(p: Pick) {
        prefs.megaArmed = false
        prefs.providerId = p.provider.id; prefs.modelId = p.model.id
        if (prefs.variant !in p.model.variantNames) prefs.variant = ""
        app.cl0udly.data.ChatModels.picked()
        prefs.useModel(p.key); open = false
    }
    Box {
        Row(Modifier.hoverTap(Oc.round(8.dp), open) { open = true }.padding(horizontal = 9.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
            Txt(if (mega) "Mega search" else pick?.label ?: "Pick a model", size = 15.sp, maxLines = 1, modifier = Modifier.widthIn(max = 260.dp))
            if (mega) Txt("  beta", size = 15.sp, color = c.textDim)
            else if (prefs.variant.isNotBlank()) Txt("  " + Levels.title(prefs.variant), size = 15.sp, color = c.textDim)
        }
        Pop(open, { open = false }, Side.Above, width = 340.dp, onKey = { e ->
            if (e.type == KeyEventType.KeyDown) {
                val n = when (e.key) { Key.One -> 0; Key.Two -> 1; Key.Three -> 2; Key.Four -> 3; else -> -1 }
                if (n in top.indices) { choose(top[n]); true } else false
            } else false
        }) {
            top.forEachIndexed { i, p ->
                PopItem(p.label, sub = p.provider.name + (if (p.model.id.endsWith("-free")) ", free" else ""), hint = "${i + 1}", checked = !mega && p == pick) { choose(p) } // i18n-ignore
            }
            if (top.isEmpty()) PopItem("No models yet", sub = "Add a provider in Settings → Models", enabled = false)
            // saved setups: one click switches model, agent and permission mode together
            app.cl0udly.data.Profiles.all().takeIf { it.isNotEmpty() }?.let { list ->
                PopDivider()
                list.forEach { pr ->
                    PopItem(pr.name, sub = "Profile: " + listOf(pr.agent, pr.perm).filter { it.isNotBlank() }.joinToString(", "), checked = !mega && app.cl0udly.data.Profiles.isCurrent(pr)) { // i18n-ignore
                        prefs.megaArmed = false; app.cl0udly.data.Profiles.apply(pr); open = false
                    }
                }
            }
            if (prefs.megaEnabled) {
                PopDivider()
                PopItem("Mega search  beta", sub = "Searches the web for a long time, up to your limits", checked = mega) { prefs.megaArmed = true; open = false }
            }
            PopDivider()
            val variants = Levels.ordered(pick?.model)
            PopItem("More models", submenu = { close ->
                var q by remember { mutableStateOf("") }
                val qf = remember { FocusRequester() }
                Field(q, { q = it }, "Search models", Modifier.width(300.dp).padding(horizontal = 10.dp, vertical = 8.dp).focusRequester(qf), size = 14)
                LaunchedEffect(Unit) { runCatching { qf.requestFocus() } }
                visible.filter { q.isBlank() || it.label.contains(q, true) || it.provider.name.contains(q, true) }
                    .groupBy { it.provider.name }.forEach { (prov, list) ->
                        PopHeader(prov)
                        list.forEach { p -> PopItem(p.label, checked = p == pick) { choose(p); close() } }
                    }
            })
            PopItem("Agent", Ic.Layers, value = prefs.agent.replaceFirstChar { it.uppercase() }, submenu = { close ->
                hub.agents.forEach { a ->
                    PopItem(a.replaceFirstChar { it.uppercase() }, sub = when (a) { "build" -> "Edits files and runs commands"; "plan" -> "Reads and plans, changes nothing"; else -> null }, checked = prefs.agent == a) {
                        prefs.agent = a; close(); open = false
                    }
                }
            })
            PopItem("Plan mode", Ic.Sections, sub = "Reads and plans, changes nothing", checked = prefs.agent == "plan") {
                app.cl0udly.data.AgentSettings.toggleMode(); open = false
            }
            PopItem("Orchestra", value = helpersLabel(), submenu = { close -> SubAgentsMenu { close(); open = false } })

            if (variants.isNotEmpty() || pick?.model?.reasoning == true) PopItem("Effort", value = Levels.title(prefs.variant), submenu = { close ->
                EffortMenu(pick) { close(); open = false }
            })
            PopItem("Manage models…", Ic.Settings) { open = false; Nav.settings = "models" }
        }
    }
}

/** Reasoning levels with what each is for, and the tester that asks the model at each level and keeps the ones it answers. */
@Composable
private fun EffortMenu(pick: app.cl0udly.data.Pick?, done: () -> Unit) {
    val prefs = Graph.prefs
    val scope = rememberCoroutineScope()
    val pid = pick?.provider?.id ?: return
    val mid = pick.model.id
    val testing = Levels.running == "$pid/$mid"
    PopHeader("Reasoning level")
    PopItem("Auto", sub = "Let the model decide", checked = prefs.variant.isBlank()) { prefs.variant = ""; app.cl0udly.data.ChatModels.picked(); done() }
    val names = Levels.ordered(pick.model)
    val shown = if (testing) (names + Levels.TESTED).distinct().sortedBy { n -> Levels.ALL.indexOfFirst { it.id == n } } else names
    shown.forEach { n ->
        val lv = Levels.of(n)
        val r = Levels.result(pid, mid, n)
        PopItem(
            lv.title, sub = (r as? Levels.Result.Failed)?.why ?: lv.sub.ifBlank { null },
            value = when (r) { is Levels.Result.Running -> "…"; is Levels.Result.Works -> "Works"; is Levels.Result.Failed -> "Refused"; null -> null },
            checked = prefs.variant == n, danger = r is Levels.Result.Failed,
        ) { if (!testing) { prefs.variant = n; app.cl0udly.data.ChatModels.picked(); done() } }
    }
    PopDivider()
    PopItem(if (testing) "Testing levels…" else "Test levels", sub = "Asks the model once at each level and keeps the ones it answers", enabled = !testing) {
        Graph.scope.launch { Levels.test(pid, mid) }
    }
}

/** Manual / Auto, like Claude's permission mode under the field. */
@Composable
private fun PermissionChip() {
    val prefs = Graph.prefs
    var open by remember { mutableStateOf(false) }
    Box {
        Row(Modifier.hoverTap(Oc.round(8.dp), open) { open = true }.padding(horizontal = 9.dp, vertical = 6.dp)) {
            Txt(if (prefs.permMode == "auto") "Auto" else "Manual", size = 15.sp)
        }
        Pop(open, { open = false }, Side.Above, width = 290.dp) {
            PopHeader("Permission mode")
            PopItem("Manual", sub = "cl0udly asks before running commands or editing files.", checked = prefs.permMode != "auto") { prefs.permMode = "manual"; open = false }
            PopItem("Auto", sub = "cl0udly goes on by itself and never stops to ask.", checked = prefs.permMode == "auto") { prefs.permMode = "auto"; open = false }
        }
    }
}

/** Build or Plan: one click switches what the agent may do, like the chip on the phone's field. */
@Composable
private fun PlanChip() {
    val c = Oc.c
    val prefs = Graph.prefs
    val plan = prefs.agent == "plan"
    Row(
        Modifier.hoverTap(Oc.round(8.dp)) { app.cl0udly.data.AgentSettings.toggleMode() }.padding(horizontal = 9.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(Ic.Sections, 14.dp, if (plan) c.link else c.textDim)
        Spacer(Modifier.width(5.dp))
        Txt(prefs.agent.replaceFirstChar { it.uppercase() }, size = 15.sp, color = if (plan) c.link else c.text)
    }
}

/** A small ring of how full the context window is; a click opens the Context panel. */
@Composable
private fun ContextRing(sessionId: String) {
    val c = Oc.c
    val ctx = contextOf(sessionId)
    Box(Modifier.size(30.dp).hoverTap(Oc.round(8.dp)) { Nav.toggle("context") }, contentAlignment = Alignment.Center) {
        Canvas(Modifier.size(16.dp)) {
            val sw = 2.4.dp.toPx()
            drawArc(c.border, 0f, 360f, false, Offset(sw / 2, sw / 2), Size(size.width - sw, size.height - sw), style = Stroke(sw))
            drawArc(if (ctx.share > 0.85f) c.warn else c.link, -90f, 360f * ctx.share, false, Offset(sw / 2, sw / 2), Size(size.width - sw, size.height - sw), style = Stroke(sw, cap = StrokeCap.Round))
        }
    }
}

/** How full a session's context is: the last reply's input tokens against the model's window. */
data class ContextUse(val used: Long, val limit: Long) {
    val share get() = if (limit > 0) (used.toFloat() / limit).coerceIn(0f, 1f) else 0f
}

fun contextOf(sessionId: String): ContextUse {
    val hub = Graph.hub
    val last = hub.chat(sessionId).messages.lastOrNull { !it.info.isUser && it.info.tokens != null }?.info
    val t = last?.tokens
    val used = t?.let { it.input + it.cache.read + it.cache.write + it.output } ?: 0
    val limit = hub.picks.firstOrNull { it.model.id == last?.modelName && it.provider.id == last.providerName }?.model?.limit?.context
        ?: hub.pick?.model?.limit?.context ?: 0
    return ContextUse(used, limit)
}

/** A suggestion for chats only starts the sentence: it goes into the field, not straight to the model. */
object ComposerPrefill { var text by mutableStateOf<String?>(null) }

/** Files waiting to go with the next message: picked with +, pasted, or dropped anywhere on the window. */
object Draft {
    val files = androidx.compose.runtime.mutableStateListOf<String>()
    fun add(paths: List<String>) { paths.filter { it !in files }.forEach { files.add(it) } }
    /** Text picked out of the chat ("Attach selection as context"): sent as quotes before your message. */
    val quotes = androidx.compose.runtime.mutableStateListOf<String>()
    /** Text to put in the input (editing a sent message); the input takes it and clears this. */
    var setText by androidx.compose.runtime.mutableStateOf<String?>(null)
    fun quote(s: String) { if (s !in quotes) quotes.add(s) }
    fun withQuotes(text: String): String =
        if (quotes.isEmpty()) text else (quotes.joinToString("\n\n") { q -> q.lines().joinToString("\n") { "> $it" } } + "\n\n" + text).trim()
}

/** Files dropped on this area join the next message. */
@OptIn(androidx.compose.ui.ExperimentalComposeUiApi::class, androidx.compose.foundation.ExperimentalFoundationApi::class)
fun Modifier.fileDrop(): Modifier = this.then(
    Modifier.dragAndDropTarget(shouldStartDragAndDrop = { true }, target = object : androidx.compose.ui.draganddrop.DragAndDropTarget {
        override fun onDrop(event: androidx.compose.ui.draganddrop.DragAndDropEvent): Boolean {
            val t = (event.nativeEvent as? java.awt.dnd.DropTargetDropEvent)?.transferable ?: return false
            val paths = app.cl0udly.data.Attachments.from(t)
            Draft.add(paths)
            return paths.isNotEmpty()
        }
    }),
)

/** Quotes from the chat above the field: a line on the left, two lines of the text, × removes one. */
@Composable
private fun QuoteRow() {
    val c = Oc.c
    Column(Modifier.fillMaxWidth(), verticalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(6.dp)) {
        Draft.quotes.toList().forEach { q ->
            key(q) {
                Row(Modifier.fillMaxWidth().height(androidx.compose.foundation.layout.IntrinsicSize.Min), verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.width(2.dp).fillMaxHeight().clip(Oc.pill).background(c.accent.copy(alpha = 0.7f)))
                    Spacer(Modifier.width(10.dp))
                    Txt(q, size = 13.sp, color = c.textDim, maxLines = 2, raw = true, modifier = Modifier.weight(1f))
                    Box(Modifier.size(22.dp).hoverTap(Oc.pill) { Draft.quotes.remove(q) }, contentAlignment = Alignment.Center) { Icon(Ic.Close, 11.dp, c.textDim) }
                }
            }
        }
    }
}

/** The files above the field: pictures as small previews, the rest as a name with an icon; × removes one. */
@Composable
private fun AttachRow() {
    val c = Oc.c
    if (Draft.files.isEmpty()) return
    androidx.compose.foundation.layout.FlowRow(
        Modifier.fillMaxWidth().padding(bottom = 10.dp),
        horizontalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(8.dp),
        verticalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(8.dp),
    ) {
        Draft.files.toList().forEach { path ->
            key(path) {
                val a = remember { androidx.compose.animation.core.Animatable(0f) }
                LaunchedEffect(Unit) { a.animateTo(1f, tween(Mo.SMALL, easing = Mo.Out)) }
                val f = java.io.File(path)
                Box(Modifier.graphicsLayer { alpha = a.value; val s = 0.9f + 0.1f * a.value; scaleX = s; scaleY = s }) {
                    if (app.cl0udly.data.Attachments.isImage(path)) {
                        val img = rememberImage(path)
                        Box(Modifier.size(64.dp).clip(Oc.round(10.dp)).background(c.surfaceHigh).border(1.dp, c.border, Oc.round(10.dp)).hoverTap(Oc.round(10.dp)) { Lightbox.src = path }) {
                            if (img != null) androidx.compose.foundation.Image(img, f.name, Modifier.matchParentSize(), contentScale = androidx.compose.ui.layout.ContentScale.Crop)
                        }
                    } else Row(
                        Modifier.height(44.dp).clip(Oc.round(10.dp)).background(c.surfaceHigh).border(1.dp, c.border, Oc.round(10.dp)).padding(start = 10.dp, end = 30.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(if (f.isDirectory) Ic.Folder else iconFor(f.name), 16.dp, c.textDim)
                        Spacer(Modifier.width(8.dp))
                        Column {
                            Txt(f.name, size = 13.sp, maxLines = 1, modifier = Modifier.widthIn(max = 200.dp))
                            Txt(if (f.isDirectory) "Folder" else size(f.length()), size = 11.sp, color = c.textDim)
                        }
                    }
                    Box(
                        Modifier.align(Alignment.TopEnd).padding(3.dp).size(20.dp).clip(Oc.pill).background(c.bg.copy(alpha = 0.85f))
                            .hoverTap(Oc.pill) { Draft.files.remove(path) },
                        contentAlignment = Alignment.Center,
                    ) { Icon(Ic.Close, 11.dp, c.text) }
                    // a pencil beside the cross: draw on the picture to show what you mean, or crop it, before it goes
                    if (app.cl0udly.data.Attachments.isImage(path)) Box(
                        Modifier.align(Alignment.BottomEnd).padding(3.dp).size(20.dp).clip(Oc.pill).background(c.bg.copy(alpha = 0.85f))
                            .hoverTap(Oc.pill) {
                                PhotoEdit.onDone = { n -> Draft.files.indexOf(path).takeIf { it >= 0 }?.let { Draft.files[it] = n } }
                                PhotoEdit.path = path
                            },
                        contentAlignment = Alignment.Center,
                    ) { Icon(Ic.Edit, 11.dp, c.text) }
                }
            }
        }
    }
}

/** What the orchestra row says: solo, or how many players there are. */
private fun helpersLabel(): String = (Helpers.chosen().size + Helpers.ready().size).let { if (it == 0) "Solo" else if (it == 1) "1 player" else "$it players" }

/**
 * The sub-agents, in the model picker and in +: each one switched on or off with a click, "Add a
 * sub-agent" lists the models that aren't helpers yet (a click adds it and opens its name and role).
 */
@Composable
private fun SubAgentsMenu(done: () -> Unit) {
    val prefs = Graph.prefs
    val scope = rememberCoroutineScope()
    val known = Helpers.known()
    PopItem("Orchestra", sub = "Scout, Builder and Checker on the chat's model", checked = prefs.orchestra) { prefs.orchestra = !prefs.orchestra; Graph.scope.launch { Helpers.sync() } }
    if (known.isNotEmpty()) PopDivider()
    known.forEach { p ->
        val (n, r) = Helpers.meta(p.key)
        PopItem(n.ifBlank { p.label }, sub = listOf(r, if (n.isNotBlank()) p.label else "").filter { it.isNotBlank() }.joinToString(", ").ifBlank { p.provider.name },
            checked = p.key in prefs.helperModelList) { prefs.toggleHelper(p.key); Graph.scope.launch { Helpers.sync() } }
    }
    PopDivider()
    PopItem("Add a player", Ic.Plus, submenu = { _ ->
        var q by remember { mutableStateOf("") }
        Field(q, { q = it }, "Search models", Modifier.width(300.dp).padding(horizontal = 10.dp, vertical = 8.dp), size = 14)
        Graph.hub.picks.filter { it.key !in prefs.hiddenModelSet && it.key !in known.map { k -> k.key } && (q.isBlank() || it.label.contains(q, true)) }.take(30).forEach { p ->
            PopItem(p.label, sub = p.provider.name + ", " + Helpers.cost(p)) {
                prefs.toggleHelper(p.key); Helpers.justAdded = p.key; Graph.scope.launch { Helpers.sync() }; done()
            }
        }
    })
    PopItem("Names, roles and settings…", Ic.Settings) { done(); Nav.settings = "capabilities" }
}


/** Above the input in Code: the folder and, in a git repo, its branch. A click opens the Git panel. */
@Composable
private fun ComposerChips(dir: String, sessionId: String?, folder: Boolean) {
    val c = Oc.c
    val branch by androidx.compose.runtime.produceState<String?>(null, dir) {
        value = runCatching { app.cl0udly.data.Git.status(dir).takeIf { it.repo }?.branch }.getOrNull()
    }
    fun open() { if (sessionId != null) GitUi.id = sessionId else GitUi.dir = dir }
    Row(Modifier.padding(bottom = 8.dp), horizontalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(8.dp)) {
        // on the home screen the folder already has its switcher under the field: only the branch here
        listOfNotNull((Ic.Folder to java.io.File(dir).name.ifBlank { dir }).takeIf { folder }, branch?.let { Ic.Fork to it }).forEach { (ic, t) ->
            Row(
                Modifier.clip(Oc.pill).border(1.dp, c.border, Oc.pill).hoverTap(Oc.pill) { open() }.padding(horizontal = 12.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(ic, 14.dp, c.textDim); Spacer(Modifier.width(7.dp))
                Txt(t, size = 13.sp, maxLines = 1, raw = true)
            }
        }
    }
}
