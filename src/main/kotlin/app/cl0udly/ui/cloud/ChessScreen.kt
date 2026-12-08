package app.cl0udly.ui.cloud

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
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
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.roundToInt
import androidx.compose.ui.graphics.toComposeImageBitmap
import app.cl0udly.Graph
import app.cl0udly.data.Chess
import app.cl0udly.data.ChessGame
import app.cl0udly.data.I18n
import app.cl0udly.ui.Switch
import app.cl0udly.ui.kit.Ic
import app.cl0udly.ui.kit.Icon
import app.cl0udly.ui.kit.Txt
import app.cl0udly.ui.kit.tap
import app.cl0udly.ui.theme.Oc

/**
 * Chess against cl0udly, the same game as on the phone: the built-in engine at a level, or a model you pick, who can trash talk or stay quiet.
 * The board takes its colors from the app's accent. Click a piece and then a square, or drag it. A narrow window gets the phone layout. The game in
 * progress is saved after every move and comes back when you return.
 */
@Composable
fun ChessScreen() {
    val c = Oc.c
    LaunchedEffect(Unit) { ChessGame.load() }
    var setup by remember { mutableStateOf(Graph.prefs.chessGame.isEmpty()) }
    var banner by remember { mutableStateOf(true) }
    val v = ChessGame.version
    val finished = ChessGame.finished
    LaunchedEffect(finished) { if (finished) banner = true }

    BoxWithConstraints(Modifier.fillMaxSize()) {
        if (maxWidth < 560.dp) Column(Modifier.fillMaxSize().padding(bottom = 8.dp)) {
            PlayerStrip(you = false)
            Box(Modifier.fillMaxWidth()) {
                Board()
                if (finished && banner) ResultCard({ banner = false }) { setup = true }
                SpeechBubble()
            }
            PlayerStrip(you = true)
            MoveList(v)
            Spacer(Modifier.weight(1f))
            Controls(narrow = true) { setup = true }
        } else {
            // the board takes most of the width and leaves the side column room for its buttons
            val boardSide = minOf(maxHeight - 32.dp, (maxWidth - 32.dp) * 0.62f)
            Row(Modifier.fillMaxSize().padding(16.dp)) {
                Box(Modifier.size(boardSide).clip(Oc.round(6.dp))) {
                    Board()
                    if (finished && banner) ResultCard({ banner = false }) { setup = true }
                }
                Spacer(Modifier.width(16.dp))
                Column(Modifier.weight(1f).fillMaxHeight()) {
                    PlayerStrip(you = false)
                    Box(Modifier.fillMaxWidth()) { SpeechBubble() }
                    PlayerStrip(you = true)
                    Spacer(Modifier.height(8.dp))
                    MoveList(v, Modifier.weight(1f))
                    Spacer(Modifier.height(10.dp))
                    Controls(narrow = false) { setup = true }
                }
            }
        }
        AnimatedVisibility(setup, enter = fadeIn(tween(120)), exit = fadeOut(tween(100))) {
            NewGamePage { setup = false }
        }
    }
}

// ---------- board ----------

@Composable
private fun Board() {
    val c = Oc.c
    val measurer = rememberTextMeasurer()
    var selected by remember { mutableIntStateOf(-1) }
    var dragFrom by remember { mutableIntStateOf(-1) }
    var dragAt by remember { mutableStateOf(Offset.Zero) }
    var promo by remember { mutableStateOf<Pair<Int, Int>?>(null) }
    var dropped by remember { mutableStateOf(false) }
    val slide = remember { Animatable(1f) }
    var seen by remember { mutableIntStateOf(-1) }

    val v = ChessGame.version
    val flip = ChessGame.youBlack
    val legal = remember(v, ChessGame.thinking) { if (ChessGame.yourTurn) ChessGame.pos.legal() else emptyList() }
    val targets = remember(legal, selected) { legal.filter { Chess.from(it) == selected }.map { Chess.dest(it) }.toSet() }

    // the rival's move (and a tapped one) slides in; a dropped piece is already where it goes
    val count = ChessGame.moves.size
    LaunchedEffect(count) {
        val grew = seen >= 0 && count == seen + 1
        seen = count
        if (!grew || dropped) { dropped = false; slide.snapTo(1f); return@LaunchedEffect }
        slide.snapTo(0f); slide.animateTo(1f, tween(140, easing = FastOutSlowInEasing))
    }
    LaunchedEffect(v) { if (!ChessGame.yourTurn) selected = -1 }

    val base = if (c.isDark) Color(0xFFDCDCD5) else Color(0xFFF0F0EA)
    // a grey or black-and-white accent gives a slate board, a colored one tints it
    val hsv = FloatArray(3).also { java.awt.Color.RGBtoHSB((c.accent.red * 255).toInt(), (c.accent.green * 255).toInt(), (c.accent.blue * 255).toInt(), it) }
    val tint = if (hsv[1] < 0.2f) Color(0xFF6F7886) else c.accent
    val light = lerp(base, tint, 0.13f)
    val dark = lerp(base, tint, 0.56f).let { if (c.isDark) lerp(it, Color.Black, 0.08f) else it }
    val mark = Color(0xFFFFE066)
    val danger = c.danger

    fun squareAt(o: Offset, side: Float): Int {
        val col = (o.x / side).toInt(); val row = (o.y / side).toInt()
        if (col !in 0..7 || row !in 0..7) return -1
        return if (flip) row * 8 + (7 - col) else (7 - row) * 8 + col
    }
    fun topLeft(sq: Int, side: Float): Offset {
        val col = if (flip) 7 - Chess.file(sq) else Chess.file(sq)
        val row = if (flip) Chess.rank(sq) else 7 - Chess.rank(sq)
        return Offset(col * side, row * side)
    }
    // the gesture handler outlives recompositions: read the moves now, not the list from when it started
    fun tryMove(from: Int, to: Int, byDrag: Boolean): Boolean {
        val now = if (ChessGame.yourTurn) ChessGame.pos.legal() else emptyList()
        val m = now.filter { Chess.from(it) == from && Chess.dest(it) == to }
        if (m.isEmpty()) return false
        selected = -1
        if (m.size > 1) { promo = from to to; return true }
        dropped = byDrag
        ChessGame.play(m.first())
        return true
    }

    Box(Modifier.fillMaxWidth().aspectRatio(1f)) {
        Canvas(
            Modifier.fillMaxSize().pointerInput(flip) {
                awaitEachGesture {
                    val down = awaitFirstDown()
                    val side = size.width / 8f
                    val sq = squareAt(down.position, side)
                    if (sq < 0 || promo != null) return@awaitEachGesture
                    val piece = ChessGame.pos.board[sq]
                    val mine = piece != 0 && Chess.isBlack(piece) == ChessGame.youBlack && ChessGame.yourTurn
                    if (!mine) {
                        if (selected >= 0 && !tryMove(selected, sq, false)) selected = -1
                        return@awaitEachGesture
                    }
                    val again = selected == sq
                    selected = sq; dragAt = down.position
                    var moved = false
                    while (true) {
                        val e = awaitPointerEvent()
                        val ch = e.changes.firstOrNull { it.id == down.id } ?: break
                        if (!ch.pressed) break
                        if (!moved && (ch.position - down.position).getDistance() > viewConfiguration.touchSlop) { moved = true; dragFrom = sq }
                        if (moved) { dragAt = ch.position; ch.consume() }
                    }
                    dragFrom = -1
                    val to = squareAt(dragAt, side)
                    if (moved) { if (to != sq) tryMove(sq, to, true) }
                    else if (again) selected = -1
                }
            },
        ) {
            ChessGame.version  // redraw on every change of the game
            val side = size.width / 8f
            val pos = ChessGame.pos
            val last = ChessGame.lastMove()
            for (sq in 0 until 64) {
                val tl = topLeft(sq, side)
                val isLight = (Chess.file(sq) + Chess.rank(sq)) % 2 == 1
                drawRect(if (isLight) light else dark, tl, Size(side, side))
                if (last != null && (sq == Chess.from(last) || sq == Chess.dest(last))) drawRect(mark.copy(alpha = 0.42f), tl, Size(side, side))
                if (sq == selected) drawRect(mark.copy(alpha = 0.6f), tl, Size(side, side))
            }
            if (pos.inCheck()) {
                val k = pos.king(pos.black)
                if (k >= 0) {
                    val tl = topLeft(k, side)
                    drawCircle(danger.copy(alpha = 0.55f), side * 0.48f, tl + Offset(side / 2, side / 2))
                }
            }
            // coordinates in the corner squares, in the other square color, like on a real board
            val style = TextStyle(fontSize = (side * 0.16f / density).sp, fontWeight = FontWeight.SemiBold)
            for (i in 0 until 8) {
                val fileSq = if (flip) 63 - i else i          // bottom row, left to right
                val f = Chess.file(fileSq)
                val fileTl = Offset(i * side, 7 * side)
                val fileLight = (Chess.file(fileSq) + Chess.rank(fileSq)) % 2 == 1
                val t = measurer.measure("${'a' + f}", style.copy(color = if (fileLight) dark else light))
                drawText(t, topLeft = fileTl + Offset(side - t.size.width - side * 0.06f, side - t.size.height - side * 0.02f))
                val r = if (flip) i else 7 - i                 // left column, top to bottom
                val leftSq = r * 8 + (if (flip) 7 else 0)
                val leftLight = (Chess.file(leftSq) + Chess.rank(leftSq)) % 2 == 1
                val tr = measurer.measure("${r + 1}", style.copy(color = if (leftLight) dark else light))
                drawText(tr, topLeft = Offset(side * 0.06f, i * side + side * 0.03f))
            }
            // pieces; the one being dragged and the one sliding in are drawn last, over the rest
            val sliding = if (last != null && slide.value < 1f) Chess.dest(last) else -1
            for (sq in 0 until 64) {
                val p = pos.board[sq]
                if (p == 0 || sq == dragFrom || sq == sliding) continue
                drawPiece(p, topLeft(sq, side), side)
            }
            // where it can go: dots on empty squares, rings around pieces it can take
            for (t in targets) {
                val ctr = topLeft(t, side) + Offset(side / 2, side / 2)
                if (pos.board[t] != 0) drawCircle(Color.Black.copy(alpha = 0.16f), side * 0.44f, ctr, style = Stroke(side * 0.08f))
                else drawCircle(Color.Black.copy(alpha = 0.16f), side * 0.16f, ctr)
            }
            if (sliding >= 0 && last != null) {
                val a = topLeft(Chess.from(last), side); val b = topLeft(sliding, side)
                drawPiece(pos.board[sliding], a + (b - a) * slide.value, side)
            }
            if (dragFrom >= 0) {
                val p = pos.board[dragFrom]
                if (p != 0) {
                    val s = side * 1.15f
                    drawPiece(p, dragAt - Offset(s / 2, s * 0.75f), s)
                }
            }
        }
        promo?.let { (from, to) ->
            PromoPicker(ChessGame.youBlack, onPick = { kind ->
                promo = null
                ChessGame.pos.legal().firstOrNull { Chess.from(it) == from && Chess.dest(it) == to && Chess.promo(it) == kind }?.let { ChessGame.play(it) }
            }, onCancel = { promo = null })
        }
    }
}

@Composable
private fun PromoPicker(black: Boolean, onPick: (Int) -> Unit, onCancel: () -> Unit) {
    val c = Oc.c
    Box(Modifier.fillMaxSize().background(c.scrim.copy(alpha = 0.45f)).tap(scale = 1f) { onCancel() }, contentAlignment = Alignment.Center) {
        Row(
            Modifier.clip(Oc.round(16.dp)).background(c.surface).border(1.dp, c.border, Oc.round(16.dp)).padding(8.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            listOf(Chess.QUEEN, Chess.ROOK, Chess.BISHOP, Chess.KNIGHT).forEach { k ->
                Box(Modifier.size(60.dp).clip(Oc.round(12.dp)).background(c.surfaceHigh).tap { onPick(k) }) {
                    Canvas(Modifier.fillMaxSize()) { drawPiece(k or (if (black) Chess.BLACK else 0), Offset.Zero, size.width) }
                }
            }
        }
    }
}

// ---------- the rows around the board ----------

/** A player's strip above or below the board, as on chess.com: a picture, the name, what they took. */
@Composable
private fun PlayerStrip(you: Boolean) {
    val c = Oc.c
    ChessGame.version
    Row(Modifier.fillMaxWidth().height(56.dp).padding(horizontal = 12.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(40.dp).clip(Oc.round(8.dp)).background(c.surfaceHigh), contentAlignment = Alignment.Center) {
            if (you) {
                val photo = remember { Graph.prefs.avatarPath.takeIf { it.isNotBlank() }?.let { runCatching { org.jetbrains.skia.Image.makeFromEncoded(java.io.File(it).readBytes()).toComposeImageBitmap() }.getOrNull() } }
                if (photo != null) androidx.compose.foundation.Image(photo, null, Modifier.fillMaxSize(), contentScale = androidx.compose.ui.layout.ContentScale.Crop)
                else Icon(Ic.User, 24.dp, c.textDim)
            } else {
                val mood = when (ChessGame.mood) {
                    "happy" -> CloudMood.Happy; "angry" -> CloudMood.Angry; "surprised" -> CloudMood.Surprised
                    else -> if (ChessGame.thinking) CloudMood.Drowsy else CloudMood.Idle
                }
                Canvas(Modifier.size(width = 32.dp, height = 19.dp)) { drawIconCloud(0f, 0f, size.width, mood, 0f, 0f, INK, outline = if (c.isDark) null else INK) }
            }
        }
        Spacer(Modifier.width(10.dp))
        Column(Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                val name = if (you) Graph.prefs.name.ifBlank { I18n.t("You") } else rivalName()
                Txt(name, size = 15.sp, weight = FontWeight.SemiBold, maxLines = 1, raw = true, modifier = Modifier.weight(1f, fill = false))
                if (!you && ChessGame.rival == "engine") {
                    Spacer(Modifier.width(6.dp))
                    Txt(LEVELS[(ChessGame.level - 1).coerceIn(0, 4)].first, size = 13.sp, color = c.textDim, maxLines = 1)
                }
            }
            Captured(byYou = you)
        }
        if (!you && ChessGame.thinking) Txt("Thinking…", size = 12.sp, color = c.textDim)
        // whose turn it is: a small dot by the one to move
        if (!ChessGame.finished && !(!you && ChessGame.thinking) && (ChessGame.pos.black == ChessGame.youBlack) == you)
            Box(Modifier.size(8.dp).clip(androidx.compose.foundation.shape.CircleShape).background(c.accent))
    }
}

/** What the rival says: a small bubble from its picture over the top of the board, gone after a few seconds. */
@Composable
private fun SpeechBubble() {
    val c = Oc.c
    val line = ChessGame.line
    var shown by remember { mutableStateOf("") }
    LaunchedEffect(line, ChessGame.talk) {
        if (!ChessGame.talk || line.isEmpty()) { shown = ""; return@LaunchedEffect }
        shown = line
        kotlinx.coroutines.delay(5500)
        shown = ""
    }
    AnimatedVisibility(shown.isNotEmpty(), enter = fadeIn(tween(110)) + scaleIn(tween(130), initialScale = 0.92f), exit = fadeOut(tween(100))) {
        Column(Modifier.padding(start = 20.dp, end = 40.dp).tap(scale = 1f) { shown = "" }) {
            // the tail points up at the rival's picture
            Canvas(Modifier.padding(start = 12.dp).size(width = 14.dp, height = 7.dp)) {
                val path = Path().apply { moveTo(0f, size.height); lineTo(size.width / 2, 0f); lineTo(size.width, size.height); close() }
                drawPath(path, c.text)
            }
            Box(Modifier.widthIn(max = 280.dp).clip(Oc.round(14.dp)).background(c.text).padding(horizontal = 14.dp, vertical = 10.dp)) {
                Txt(shown, size = 14.sp, color = c.bg, lineHeight = 19.sp, raw = true)
            }
        }
    }
}

/** The pieces one side took, smallest first, and how much material it is ahead. */
@Composable
private fun Captured(byYou: Boolean) {
    val c = Oc.c
    ChessGame.version
    val board = ChessGame.pos.board
    val takenColor = if (byYou) !ChessGame.youBlack else ChessGame.youBlack   // whose pieces this side took
    val full = mapOf(Chess.PAWN to 8, Chess.KNIGHT to 2, Chess.BISHOP to 2, Chess.ROOK to 2, Chess.QUEEN to 1)
    fun left(black: Boolean, k: Int) = board.count { it != 0 && Chess.kind(it) == k && Chess.isBlack(it) == black }
    val taken = full.flatMap { (k, n) -> List((n - left(takenColor, k)).coerceAtLeast(0)) { k } }
    fun material(black: Boolean) = board.sumOf { if (it != 0 && Chess.isBlack(it) == black) Chess.worth(Chess.kind(it)) else 0 }
    val lead = material(!takenColor) - material(takenColor)
    Row(verticalAlignment = Alignment.CenterVertically) {
        if (taken.isNotEmpty()) Canvas(Modifier.size(width = (taken.size * 11 + 8).dp, height = 18.dp)) {
            val s = size.height
            taken.forEachIndexed { i, k -> drawPiece(k or (if (takenColor) Chess.BLACK else 0), Offset(i * 11.dp.toPx(), 0f), s) }
        }
        if (lead > 0) Txt("+$lead", size = 12.sp, color = c.textDim, raw = true, modifier = Modifier.padding(start = 4.dp))
    }
}

@Composable
private fun MoveRow(v: Int) {
    val c = Oc.c
    val scroll = rememberScrollState()
    val sans = remember(v) { ChessGame.sans.toList() }
    LaunchedEffect(sans.size) { scroll.animateScrollTo(scroll.maxValue) }
    if (sans.isEmpty()) {
        Txt(if (ChessGame.youBlack) "You play black" else "You play white", size = 13.sp, color = c.textDim, modifier = Modifier.padding(horizontal = 14.dp, vertical = 4.dp))
        return
    }
    Row(Modifier.fillMaxWidth().horizontalScroll(scroll).padding(horizontal = 14.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        sans.chunked(2).forEachIndexed { i, pair ->
            Txt("${i + 1}.", size = 13.sp, color = c.textDim, raw = true)
            Spacer(Modifier.width(4.dp))
            pair.forEachIndexed { j, s ->
                val lastOne = i * 2 + j == sans.size - 1
                Txt(
                    s, size = 13.sp, weight = if (lastOne) FontWeight.SemiBold else null, raw = true,
                    modifier = Modifier.clip(Oc.round(6.dp)).background(if (lastOne) c.surfaceHigh else Color.Transparent).padding(horizontal = 4.dp, vertical = 2.dp),
                )
            }
            Spacer(Modifier.width(10.dp))
        }
    }
}

@Composable
private fun MoveList(v: Int, modifier: Modifier = Modifier) {
    if (modifier == Modifier) return MoveRow(v)
    val c = Oc.c
    val scroll = rememberScrollState()
    val sans = remember(v) { ChessGame.sans.toList() }
    LaunchedEffect(sans.size) { scroll.animateScrollTo(scroll.maxValue) }
    Column(modifier.fillMaxWidth().clip(Oc.round(12.dp)).border(1.dp, c.border, Oc.round(12.dp)).verticalScroll(scroll).padding(8.dp)) {
        if (sans.isEmpty()) Txt(if (ChessGame.youBlack) "You play black" else "You play white", size = 13.sp, color = c.textDim, modifier = Modifier.padding(4.dp))
        sans.chunked(2).forEachIndexed { i, pair ->
            Row(verticalAlignment = Alignment.CenterVertically) {
                Txt("${i + 1}.", size = 13.sp, color = c.textDim, raw = true, modifier = Modifier.width(30.dp))
                pair.forEachIndexed { j, s ->
                    val lastOne = i * 2 + j == sans.size - 1
                    Txt(
                        s, size = 13.sp, weight = if (lastOne) FontWeight.SemiBold else null, raw = true,
                        modifier = Modifier.width(64.dp).clip(Oc.round(6.dp)).background(if (lastOne) c.surfaceHigh else Color.Transparent).padding(horizontal = 4.dp, vertical = 2.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun Controls(narrow: Boolean, onNew: () -> Unit) {
    ChessGame.version
    val talk = ChessGame.talk
    @Composable fun undo(m: Modifier) = ControlBtn(Ic.Undo, "Undo", ChessGame.moves.isNotEmpty(), m, narrow) { ChessGame.takeBack() }
    @Composable fun resign(m: Modifier) = ControlBtn(Ic.Flag, "Resign", !ChessGame.finished && ChessGame.moves.isNotEmpty(), m, narrow) { ChessGame.resign() }
    @Composable fun chat(m: Modifier) = ControlBtn(if (talk) Ic.Chat else Ic.ChatOff, if (talk) "Talk on" else "Quiet", true, m, narrow) { ChessGame.talkOn(!talk) }
    @Composable fun new(m: Modifier) = ControlBtn(Ic.Plus, "New game", true, m, narrow, primary = true) { onNew() }
    if (narrow) Row(Modifier.fillMaxWidth().padding(horizontal = 10.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        undo(Modifier.weight(1f)); resign(Modifier.weight(1f)); chat(Modifier.weight(1f)); new(Modifier.weight(1f))
    } else Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) { undo(Modifier.weight(1f)); resign(Modifier.weight(1f)) }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) { chat(Modifier.weight(1f)); new(Modifier.weight(1f)) }
    }
}

@Composable
private fun ControlBtn(icon: Ic, label: String, enabled: Boolean, modifier: Modifier, narrow: Boolean, primary: Boolean = false, onClick: () -> Unit) {
    val c = Oc.c
    val fg = when { primary -> c.bg; enabled -> c.text; else -> c.textDim.copy(alpha = 0.5f) }
    val m = modifier.clip(Oc.round(12.dp)).background(if (primary) c.accent else c.surface).border(1.dp, if (primary) c.accent else c.border, Oc.round(12.dp))
        .tap(enabled = enabled, onClick = onClick)
    if (narrow) Column(m.padding(vertical = 9.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Icon(icon, 18.dp, fg)
        Spacer(Modifier.height(3.dp))
        Txt(label, size = 12.sp, color = fg, maxLines = 1)
    } else Row(m.padding(horizontal = 10.dp, vertical = 9.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Center) {
        Icon(icon, 16.dp, fg)
        Spacer(Modifier.width(6.dp))
        Txt(label, size = 13.sp, color = fg, maxLines = 1)
    }
}

@Composable
private fun ResultCard(onClose: () -> Unit, onNew: () -> Unit) {
    val c = Oc.c
    val end = ChessGame.over
    val youWon = end == Chess.End.Checkmate && ChessGame.pos.black != ChessGame.youBlack
    val title = when {
        ChessGame.resigned == true -> "You resigned"
        end == Chess.End.Checkmate -> if (youWon) "You won" else "You lost"
        else -> "Draw"
    }
    val why = when (end) {
        Chess.End.Checkmate -> "Checkmate"
        Chess.End.Stalemate -> "Stalemate"
        Chess.End.FiftyMoves -> "50 moves without a capture"
        Chess.End.Repetition -> "The same position three times"
        Chess.End.Material -> "Not enough pieces to mate"
        Chess.End.None -> "The game is over"
    }
    Box(Modifier.fillMaxWidth().aspectRatio(1f), contentAlignment = Alignment.Center) {
        Column(
            Modifier.widthIn(max = 260.dp).clip(Oc.round(18.dp)).background(c.surface).border(1.dp, c.border, Oc.round(18.dp)).padding(18.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Txt(title, size = 20.sp, weight = FontWeight.SemiBold)
            Spacer(Modifier.height(4.dp))
            Txt(why, size = 13.sp, color = c.textDim, align = TextAlign.Center)
            Spacer(Modifier.height(14.dp))
            Box(Modifier.fillMaxWidth().clip(Oc.round(12.dp)).background(c.accent).tap { onNew() }.padding(vertical = 11.dp), contentAlignment = Alignment.Center) {
                Txt("New game", size = 14.sp, color = c.bg, weight = FontWeight.Medium)
            }
            Spacer(Modifier.height(6.dp))
            Box(Modifier.fillMaxWidth().clip(Oc.round(12.dp)).tap { onClose() }.padding(vertical = 9.dp), contentAlignment = Alignment.Center) {
                Txt("Look at the board", size = 14.sp, color = c.textDim)
            }
        }
    }
}

private val LEVELS = listOf(
    "Beginner" to "Makes lots of mistakes",
    "Casual" to "Plays like a hobbyist",
    "Club player" to "Spots simple traps",
    "Strong" to "Calculates a few moves ahead",
    "Max" to "No mercy",
)

private fun rivalName(): String {
    val r = ChessGame.rival
    if (r == "engine") return "cl0udly"
    val (pid, mid) = r.split('/', limit = 2).let { (it.getOrNull(0) ?: "") to (it.getOrNull(1) ?: "") }
    return Graph.hub.picks.firstOrNull { it.key == r }?.label ?: mid
}

// ---------- a new game ----------

/** A new game on its own page: who you play against, how strong, which color, talk or not. */
@Composable
private fun NewGamePage(onDone: () -> Unit) {
    val c = Oc.c
    var side by remember { mutableStateOf(if (ChessGame.youBlack) "black" else "white") }
    var engine by remember { mutableStateOf(ChessGame.rival == "engine") }
    var level by remember { mutableIntStateOf(ChessGame.level) }
    var model by remember { mutableStateOf(ChessGame.rival.takeIf { it != "engine" }) }
    var talk by remember { mutableStateOf(ChessGame.talk) }
    val ready = engine || model != null

    Column(Modifier.fillMaxSize().background(c.bg).tap(scale = 1f) {}.padding(top = 12.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Column(Modifier.widthIn(max = 520.dp).weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 16.dp)) {
            Row(Modifier.padding(top = 4.dp, bottom = 18.dp), verticalAlignment = Alignment.CenterVertically) {
                Txt("New game", size = 24.sp, weight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                if (ChessGame.moves.isNotEmpty() && !ChessGame.finished) Box(Modifier.size(40.dp).clip(Oc.round(20.dp)).tap { onDone() }, contentAlignment = Alignment.Center) {
                    Icon(Ic.Close, 22.dp, c.textDim)
                }
            }

            Label("Rival")
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                ChoiceCard("cl0udly", "Built-in engine, answers at once", engine, Modifier.weight(1f), { engine = true }) {
                    Canvas(Modifier.size(width = 34.dp, height = 20.dp)) { drawIconCloud(0f, 0f, size.width, CloudMood.Happy, 0f, 0f, INK, outline = if (c.isDark) null else INK) }
                }
                ChoiceCard("AI model", "Thinks longer, talks better", !engine, Modifier.weight(1f), { engine = false }) {
                    Icon(Ic.Chat, 24.dp, c.text)
                }
            }

            Spacer(Modifier.height(22.dp))
            if (engine) {
                Label("Difficulty")
                Column(Modifier.fillMaxWidth().clip(Oc.round(14.dp)).border(1.dp, c.border, Oc.round(14.dp))) {
                    LEVELS.forEachIndexed { i, (name, what) ->
                        val on = level == i + 1
                        Row(
                            Modifier.fillMaxWidth().background(if (on) c.surfaceHigh else Color.Transparent).tap(scale = 1f) { level = i + 1 }.padding(horizontal = 14.dp, vertical = 11.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Box(Modifier.size(26.dp).clip(androidx.compose.foundation.shape.CircleShape).background(if (on) c.text else c.surface), contentAlignment = Alignment.Center) {
                                Txt("${i + 1}", size = 13.sp, color = if (on) c.bg else c.textDim, weight = FontWeight.SemiBold, raw = true)
                            }
                            Spacer(Modifier.width(12.dp))
                            Column(Modifier.weight(1f)) {
                                Txt(name, size = 15.sp, weight = if (on) FontWeight.SemiBold else null)
                                Txt(what, size = 12.sp, color = c.textDim)
                            }
                            if (on) Icon(Ic.Check, 18.dp, c.text)
                        }
                    }
                }
            } else {
                Label("Model")
                val all = Graph.hub.picks.map { it.key to it.label }
                if (all.isEmpty()) Txt("No models yet: connect a provider in Models.", size = 13.sp, color = c.textDim)
                else Column(
                    Modifier.fillMaxWidth().heightIn(max = 260.dp).clip(Oc.round(14.dp)).border(1.dp, c.border, Oc.round(14.dp)).verticalScroll(rememberScrollState()),
                ) {
                    all.forEach { (key, name) ->
                        val on = key == model
                        Row(
                            Modifier.fillMaxWidth().background(if (on) c.surfaceHigh else Color.Transparent).tap(scale = 1f) { model = key }.padding(horizontal = 14.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Txt(name, size = 14.sp, maxLines = 1, raw = true, modifier = Modifier.weight(1f))
                            if (on) Icon(Ic.Check, 18.dp, c.text)
                        }
                    }
                }
                Spacer(Modifier.height(6.dp))
                Txt("The model picks its moves itself. It is slower and plays worse than it talks.", size = 12.sp, color = c.textDim, lineHeight = 16.sp)
            }

            Spacer(Modifier.height(22.dp))
            Label("Your color")
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                listOf("white" to "White", "random" to "Random", "black" to "Black").forEach { (id, label) ->
                    val on = side == id
                    Column(
                        Modifier.weight(1f).clip(Oc.round(14.dp)).background(if (on) c.surfaceHigh else c.surface)
                            .border(if (on) 2.dp else 1.dp, if (on) c.text else c.border, Oc.round(14.dp)).tap { side = id }.padding(vertical = 12.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Canvas(Modifier.size(44.dp)) {
                            when (id) {
                                "white" -> drawPiece(Chess.KING, Offset.Zero, size.width)
                                "black" -> drawPiece(Chess.KING or Chess.BLACK, Offset.Zero, size.width)
                                else -> {
                                    // half white, half black
                                    clipRect(right = size.width / 2) { drawPiece(Chess.KING, Offset.Zero, size.width) }
                                    clipRect(left = size.width / 2) { drawPiece(Chess.KING or Chess.BLACK, Offset.Zero, size.width) }
                                }
                            }
                        }
                        Spacer(Modifier.height(4.dp))
                        Txt(label, size = 13.sp, weight = if (on) FontWeight.SemiBold else null)
                    }
                }
            }

            Spacer(Modifier.height(22.dp))
            Row(Modifier.fillMaxWidth().clip(Oc.round(14.dp)).border(1.dp, c.border, Oc.round(14.dp)).padding(horizontal = 14.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Txt("Talk during the game", size = 15.sp)
                    Txt("cl0udly comments on your moves. You can turn it off during the game too.", size = 12.sp, color = c.textDim, lineHeight = 16.sp)
                }
                Spacer(Modifier.width(10.dp))
                Switch(talk) { talk = it }
            }
            Spacer(Modifier.height(16.dp))
        }
        Box(
            Modifier.widthIn(max = 520.dp).padding(16.dp).fillMaxWidth().clip(Oc.round(16.dp)).background(if (ready) c.accent else c.surfaceHigh).tap(enabled = ready) {
                val black = when (side) { "black" -> true; "white" -> false; else -> Math.random() < 0.5 }
                ChessGame.talkOn(talk)
                ChessGame.newGame(black, if (engine) "engine" else model!!, level)
                onDone()
            }.padding(vertical = 15.dp),
            contentAlignment = Alignment.Center,
        ) { Txt("Play", size = 16.sp, color = if (ready) c.bg else c.textDim, weight = FontWeight.SemiBold) }
    }
}

@Composable
private fun Label(text: String) {
    Txt(text, size = 13.sp, color = Oc.c.textDim, weight = FontWeight.Medium, modifier = Modifier.padding(bottom = 8.dp))
}

@Composable
private fun ChoiceCard(title: String, sub: String, on: Boolean, modifier: Modifier, onClick: () -> Unit, icon: @Composable () -> Unit) {
    val c = Oc.c
    Column(
        modifier.clip(Oc.round(16.dp)).background(if (on) c.surfaceHigh else c.surface)
            .border(if (on) 2.dp else 1.dp, if (on) c.text else c.border, Oc.round(16.dp)).tap(onClick = onClick).padding(14.dp),
    ) {
        Box(Modifier.height(28.dp), contentAlignment = Alignment.CenterStart) { icon() }
        Spacer(Modifier.height(8.dp))
        Txt(title, size = 15.sp, weight = FontWeight.SemiBold, maxLines = 1)
        Txt(sub, size = 12.sp, color = c.textDim, lineHeight = 16.sp)
    }
}

// ---------- the pieces ----------

/** The "celtic" set by Maurizio Monge (MIT, see resources/chess/LICENSE.txt), drawn from 200 px pictures. */
private object PieceArt {
    private val cache = HashMap<Int, androidx.compose.ui.graphics.ImageBitmap?>()
    fun of(p: Int): androidx.compose.ui.graphics.ImageBitmap? = cache.getOrPut(p) {
        val name = (if (Chess.isBlack(p)) "b" else "w") + " PNBRQK"[Chess.kind(p)]
        runCatching { PieceArt::class.java.getResourceAsStream("/chess/$name.png")!!.use { org.jetbrains.skia.Image.makeFromEncoded(it.readBytes()).toComposeImageBitmap() } }.getOrNull()
    }
}

/** A piece [s] pixels wide, top left corner at [at]. */
internal fun DrawScope.drawPiece(p: Int, at: Offset, s: Float) {
    if (p == 0) return
    val img = PieceArt.of(p) ?: return
    drawImage(
        img, dstOffset = androidx.compose.ui.unit.IntOffset(at.x.roundToInt(), at.y.roundToInt()),
        dstSize = androidx.compose.ui.unit.IntSize(s.roundToInt(), s.roundToInt()), filterQuality = androidx.compose.ui.graphics.FilterQuality.High,
    )
}
