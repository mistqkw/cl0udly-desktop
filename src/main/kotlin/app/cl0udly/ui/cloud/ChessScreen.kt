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
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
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
import app.cl0udly.Graph
import app.cl0udly.data.Chess
import app.cl0udly.data.ChessGame
import app.cl0udly.ui.Switch
import app.cl0udly.ui.kit.Ic
import app.cl0udly.ui.kit.Icon
import app.cl0udly.ui.kit.Txt
import app.cl0udly.ui.kit.tap
import app.cl0udly.ui.theme.Oc

/**
 * Chess against cl0udly, the same game as on the phone: the built-in engine at a level, or a model you pick, who can trash talk or stay quiet.
 * The board takes its colors from the app's accent. Click a piece and then a square, or drag it. The game in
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

    Box(Modifier.fillMaxSize()) {
        BoxWithConstraints(Modifier.fillMaxSize().padding(16.dp)) {
        // the board takes most of the width and leaves the side column room for its buttons
        val boardSide = minOf(maxHeight, maxWidth * 0.62f)
        Row(Modifier.fillMaxSize()) {
            Box(Modifier.size(boardSide)) {
                Board()
                if (finished && banner) ResultCard({ banner = false }) { setup = true }
            }
            Spacer(Modifier.width(16.dp))
            Column(Modifier.weight(1f).fillMaxHeight()) {
                RivalRow()
                Spacer(Modifier.height(12.dp))
                SideRow(you = true)
                Spacer(Modifier.height(12.dp))
                MoveList(v, Modifier.weight(1f))
                Spacer(Modifier.height(10.dp))
                Controls { setup = true }
            }
        }
        }
        AnimatedVisibility(setup, enter = fadeIn(tween(120)), exit = fadeOut(tween(100))) {
            NewGamePanel { setup = false }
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
    val hsb = FloatArray(3).also { java.awt.Color.RGBtoHSB((c.accent.red * 255).toInt(), (c.accent.green * 255).toInt(), (c.accent.blue * 255).toInt(), it) }
    val tint = if (hsb[1] < 0.2f) Color(0xFF6F7886) else c.accent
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
    fun tryMove(from: Int, to: Int, byDrag: Boolean): Boolean {
        val m = legal.filter { Chess.from(it) == from && Chess.dest(it) == to }
        if (m.isEmpty()) return false
        selected = -1
        if (m.size > 1) { promo = from to to; return true }
        dropped = byDrag
        ChessGame.play(m.first())
        return true
    }

    Box(Modifier.fillMaxWidth().aspectRatio(1f).clip(Oc.round(10.dp))) {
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
                legal.firstOrNull { Chess.from(it) == from && Chess.dest(it) == to && Chess.promo(it) == kind }?.let { ChessGame.play(it) }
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

@Composable
private fun RivalRow() {
    val c = Oc.c
    ChessGame.version
    val talk = ChessGame.talk
    val line = ChessGame.line
    Column(Modifier.fillMaxWidth().padding(horizontal = 2.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            val mood = when (ChessGame.mood) {
                "happy" -> CloudMood.Happy; "angry" -> CloudMood.Angry; "surprised" -> CloudMood.Surprised
                else -> if (ChessGame.thinking) CloudMood.Drowsy else CloudMood.Idle
            }
            Canvas(Modifier.size(width = 48.dp, height = 28.dp)) {
                drawIconCloud(0f, 0f, size.width, mood, 0f, 0f, INK, outline = if (c.isDark) null else INK)
            }
            Spacer(Modifier.width(10.dp))
            Column(Modifier.weight(1f)) {
                Txt(rivalName(), size = 15.sp, weight = FontWeight.Medium, maxLines = 1, raw = true)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (ChessGame.rival == "engine") {
                        Txt(LEVELS[(ChessGame.level - 1).coerceIn(0, 4)], size = 12.sp, color = c.textDim, maxLines = 1)
                        Spacer(Modifier.width(8.dp))
                    }
                    if (ChessGame.thinking) {
                        Txt("Thinking…", size = 12.sp, color = c.textDim)
                    } else Captured(byYou = false)
                }
            }
        }
        if (talk && line.isNotEmpty()) {
            Spacer(Modifier.height(8.dp))
            AnimatedContent(line, label = "chess-say", transitionSpec = { (fadeIn(tween(90)) + scaleIn(tween(120), initialScale = 0.94f)) togetherWith fadeOut(tween(60)) }) { t ->
                Box(
                    Modifier.fillMaxWidth().clip(Oc.round(14.dp)).background(c.surface).border(1.dp, c.border, Oc.round(14.dp))
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                ) { Txt(t, size = 14.sp, lineHeight = 19.sp, raw = true) }
            }
        }
    }
}

@Composable
private fun SideRow(you: Boolean) {
    Row(Modifier.fillMaxWidth().padding(horizontal = 2.dp), verticalAlignment = Alignment.CenterVertically) {
        Txt("You", size = 15.sp, weight = FontWeight.Medium)
        Spacer(Modifier.width(10.dp))
        Captured(byYou = you)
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
            // on a dark screen black pieces get a light edge, or they vanish
            val edge = if (c.isDark && takenColor) c.textDim else PIECE_LINE
            taken.forEachIndexed { i, k -> drawPiece(k or (if (takenColor) Chess.BLACK else 0), Offset(i * 11.dp.toPx(), 0f), s, edge) }
        }
        if (lead > 0) Txt("+$lead", size = 12.sp, color = c.textDim, raw = true, modifier = Modifier.padding(start = 4.dp))
    }
}

@Composable
private fun MoveList(v: Int, modifier: Modifier) {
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
private fun Controls(onNew: () -> Unit) {
    val c = Oc.c
    ChessGame.version
    val talk = ChessGame.talk
    // two rows of two: the side column is narrow on the computer
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            ControlBtn(Ic.Undo, "Undo", enabled = ChessGame.moves.isNotEmpty(), modifier = Modifier.weight(1f)) { ChessGame.takeBack() }
            ControlBtn(Ic.Flag, "Resign", enabled = !ChessGame.finished && ChessGame.moves.isNotEmpty(), modifier = Modifier.weight(1f)) { ChessGame.resign() }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            ControlBtn(if (talk) Ic.Chat else Ic.ChatOff, if (talk) "Talk on" else "Quiet", enabled = true, modifier = Modifier.weight(1f)) { ChessGame.talkOn(!talk) }
            ControlBtn(Ic.Plus, "New game", enabled = true, primary = true, modifier = Modifier.weight(1f)) { onNew() }
        }
    }
}

@Composable
private fun ControlBtn(icon: Ic, label: String, enabled: Boolean, modifier: Modifier, primary: Boolean = false, onClick: () -> Unit) {
    val c = Oc.c
    val fg = when { primary -> c.bg; enabled -> c.text; else -> c.textDim.copy(alpha = 0.5f) }
    Row(
        modifier.clip(Oc.round(12.dp)).background(if (primary) c.accent else c.bg).border(1.dp, if (primary) c.accent else c.border, Oc.round(12.dp))
            .tap(enabled = enabled, onClick = onClick).padding(horizontal = 10.dp, vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Center,
    ) {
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

private val LEVELS = listOf("Beginner", "Casual", "Club player", "Strong", "Max")

private fun rivalName(): String {
    val r = ChessGame.rival
    if (r == "engine") return "cl0udly"
    val (pid, mid) = r.split('/', limit = 2).let { (it.getOrNull(0) ?: "") to (it.getOrNull(1) ?: "") }
    return Graph.hub.picks.firstOrNull { it.key == r }?.label ?: mid
}

// ---------- a new game ----------

@Composable
private fun NewGamePanel(onDone: () -> Unit) {
    val c = Oc.c
    val picks = Graph.hub.picks
    var side by remember { mutableStateOf(if (ChessGame.youBlack) "black" else "white") }
    var engine by remember { mutableStateOf(ChessGame.rival == "engine") }
    var level by remember { mutableIntStateOf(ChessGame.level) }
    var model by remember { mutableStateOf(ChessGame.rival.takeIf { it != "engine" }) }
    var talk by remember { mutableStateOf(ChessGame.talk) }
    val started = Graph.prefs.chessGame.isNotEmpty()

    Box(Modifier.fillMaxSize().background(c.scrim).tap(scale = 1f) { if (started) onDone() }, contentAlignment = Alignment.Center) {
        Column(
            Modifier.widthIn(max = 380.dp).fillMaxWidth().clip(Oc.round(22.dp)).background(c.bg).border(1.dp, c.border, Oc.round(22.dp))
                .tap(scale = 1f) {}.padding(18.dp).verticalScroll(rememberScrollState()),
        ) {
            Txt("New game", size = 20.sp, weight = FontWeight.SemiBold)
            Spacer(Modifier.height(16.dp))
            Txt("Play as", size = 13.sp, color = c.textDim)
            Spacer(Modifier.height(6.dp))
            Segments(listOf("white" to "White", "random" to "Random", "black" to "Black"), side) { side = it }
            Spacer(Modifier.height(16.dp))
            Txt("Rival", size = 13.sp, color = c.textDim)
            Spacer(Modifier.height(6.dp))
            Segments(listOf("engine" to "cl0udly", "model" to "A model"), if (engine) "engine" else "model") { engine = it == "engine" }
            Spacer(Modifier.height(10.dp))
            if (engine) {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    (1..5).forEach { n ->
                        val on = n == level
                        Box(
                            Modifier.weight(1f).clip(Oc.round(12.dp)).background(if (on) c.text else c.surface).border(1.dp, if (on) c.text else c.border, Oc.round(12.dp))
                                .tap { level = n }.padding(vertical = 10.dp),
                            contentAlignment = Alignment.Center,
                        ) { Txt("$n", size = 15.sp, color = if (on) c.bg else c.text, weight = FontWeight.Medium, raw = true) }
                    }
                }
                Spacer(Modifier.height(6.dp))
                Txt(LEVELS[level - 1], size = 13.sp, color = c.textDim)
            } else {
                val all = picks.map { it.key to it.label }
                if (all.isEmpty()) Txt("No models yet: connect a provider in Models.", size = 13.sp, color = c.textDim)
                else Column(
                    Modifier.fillMaxWidth().heightIn(max = 220.dp).clip(Oc.round(14.dp)).border(1.dp, c.border, Oc.round(14.dp)).verticalScroll(rememberScrollState()),
                ) {
                    all.forEach { (key, name) ->
                        val on = key == model
                        Row(
                            Modifier.fillMaxWidth().background(if (on) c.surfaceHigh else Color.Transparent).tap(scale = 1f) { model = key }.padding(horizontal = 14.dp, vertical = 11.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Txt(name, size = 14.sp, maxLines = 1, raw = true, modifier = Modifier.weight(1f))
                            if (on) Icon(Ic.Check, 18.dp, c.accent)
                        }
                    }
                }
                Spacer(Modifier.height(6.dp))
                Txt("The model picks its moves itself. It is slower and plays worse than it talks.", size = 12.sp, color = c.textDim, lineHeight = 16.sp)
            }
            Spacer(Modifier.height(16.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Txt("Talk during the game", size = 15.sp)
                    Txt("Off: the rival plays in silence", size = 12.sp, color = c.textDim)
                }
                Switch(talk) { talk = it }
            }
            Spacer(Modifier.height(18.dp))
            val ready = engine || model != null
            Box(
                Modifier.fillMaxWidth().clip(Oc.round(14.dp)).background(if (ready) c.accent else c.surfaceHigh).tap(enabled = ready) {
                    val black = when (side) { "black" -> true; "white" -> false; else -> Math.random() < 0.5 }
                    ChessGame.talkOn(talk)
                    ChessGame.newGame(black, if (engine) "engine" else model!!, level)
                    onDone()
                }.padding(vertical = 13.dp),
                contentAlignment = Alignment.Center,
            ) { Txt("Start", size = 15.sp, color = if (ready) c.bg else c.textDim, weight = FontWeight.Medium) }
        }
    }
}

@Composable
private fun Segments(items: List<Pair<String, String>>, value: String, onPick: (String) -> Unit) {
    val c = Oc.c
    Row(Modifier.fillMaxWidth().clip(Oc.round(14.dp)).background(c.surface).border(1.dp, c.border, Oc.round(14.dp)).padding(3.dp)) {
        items.forEach { (id, label) ->
            val on = id == value
            Box(
                Modifier.weight(1f).clip(Oc.round(11.dp)).background(if (on) c.text else Color.Transparent).tap(scale = 0.98f) { onPick(id) }.padding(vertical = 9.dp),
                contentAlignment = Alignment.Center,
            ) { Txt(label, size = 14.sp, color = if (on) c.bg else c.text, weight = if (on) FontWeight.Medium else null) }
        }
    }
}

// ---------- the pieces ----------

private val PIECE_LIGHT = Color(0xFFF6F6F3)
private val PIECE_DARK = Color(0xFF2B2B30)
private val PIECE_LINE = Color(0xFF1A1A1D)

/** A flat piece drawn in a 100-unit box, [s] pixels wide, top left corner at [at]. */
internal fun DrawScope.drawPiece(p: Int, at: Offset, s: Float, edge: Color = PIECE_LINE) {
    if (p == 0) return
    val black = Chess.isBlack(p)
    val fill = if (black) PIECE_DARK else PIECE_LIGHT
    val detail = if (black) PIECE_LIGHT else PIECE_LINE
    val k = s / 100f
    val line = Stroke(width = 3.2f * k, join = StrokeJoin.Round)
    fun path(vararg pts: Float, close: Boolean = true) = Path().apply {
        moveTo(pts[0] * k, pts[1] * k)
        var i = 2
        while (i < pts.size) { lineTo(pts[i] * k, pts[i + 1] * k); i += 2 }
        if (close) close()
    }
    fun shape(path: Path) { drawPath(path, fill); drawPath(path, edge, style = line) }
    fun ball(x: Float, y: Float, r: Float) { drawCircle(fill, r * k, Offset(x * k, y * k)); drawCircle(edge, r * k, Offset(x * k, y * k), style = line) }
    fun bar(x0: Float, y0: Float, x1: Float, y1: Float) {
        drawRoundRect(fill, Offset(x0 * k, y0 * k), Size((x1 - x0) * k, (y1 - y0) * k), CornerRadius(2.5f * k))
        drawRoundRect(edge, Offset(x0 * k, y0 * k), Size((x1 - x0) * k, (y1 - y0) * k), CornerRadius(2.5f * k), style = line)
    }
    translate(at.x, at.y) {
        when (Chess.kind(p)) {
            Chess.PAWN -> {
                shape(Path().apply {
                    moveTo(34 * k, 82 * k); cubicTo(36 * k, 66 * k, 42 * k, 58 * k, 43 * k, 50 * k)
                    lineTo(57 * k, 50 * k); cubicTo(58 * k, 58 * k, 64 * k, 66 * k, 66 * k, 82 * k); close()
                })
                bar(38f, 46f, 62f, 53f)
                ball(50f, 34f, 13f)
            }
            Chess.ROOK -> {
                shape(path(33f, 82f, 37f, 46f, 63f, 46f, 67f, 82f))
                shape(path(28f, 46f, 28f, 20f, 37f, 20f, 37f, 28f, 45.5f, 28f, 45.5f, 20f, 54.5f, 20f, 54.5f, 28f, 63f, 28f, 63f, 20f, 72f, 20f, 72f, 46f))
                bar(31f, 44f, 69f, 51f)
            }
            Chess.BISHOP -> {
                shape(Path().apply {
                    moveTo(33 * k, 82 * k); cubicTo(39 * k, 70 * k, 42 * k, 64 * k, 43 * k, 58 * k)
                    lineTo(57 * k, 58 * k); cubicTo(58 * k, 64 * k, 61 * k, 70 * k, 67 * k, 82 * k); close()
                })
                shape(Path().apply {
                    moveTo(50 * k, 18 * k); cubicTo(63 * k, 27 * k, 67 * k, 40 * k, 61 * k, 52 * k)
                    lineTo(39 * k, 52 * k); cubicTo(33 * k, 40 * k, 37 * k, 27 * k, 50 * k, 18 * k); close()
                })
                bar(38f, 51f, 62f, 58f)
                ball(50f, 14f, 5f)
                drawLine(detail, Offset(55 * k, 28 * k), Offset(46 * k, 40 * k), 3.2f * k)
            }
            Chess.KNIGHT -> {
                shape(Path().apply {
                    moveTo(30 * k, 82 * k); lineTo(33 * k, 66 * k)
                    cubicTo(35 * k, 56 * k, 43 * k, 50 * k, 47 * k, 44 * k)
                    lineTo(37 * k, 47 * k); cubicTo(30 * k, 49 * k, 23 * k, 47 * k, 22 * k, 41 * k)
                    lineTo(25 * k, 33 * k); cubicTo(31 * k, 25 * k, 37 * k, 19 * k, 43 * k, 17 * k)
                    lineTo(45 * k, 9 * k); lineTo(52 * k, 15 * k)
                    cubicTo(65 * k, 16 * k, 73 * k, 31 * k, 73 * k, 47 * k)
                    cubicTo(73 * k, 61 * k, 69 * k, 70 * k, 70 * k, 82 * k); close()
                })
                drawCircle(detail, 3f * k, Offset(41 * k, 27 * k))
                drawLine(detail, Offset(56 * k, 24 * k), Offset(62 * k, 46 * k), 2.6f * k)
            }
            Chess.QUEEN -> {
                shape(path(32f, 82f, 38f, 50f, 62f, 50f, 68f, 82f))
                shape(path(30f, 50f, 24f, 26f, 32f, 38f, 37f, 20f, 44f, 36f, 50f, 16f, 56f, 36f, 63f, 20f, 68f, 38f, 76f, 26f, 70f, 50f))
                bar(33f, 48f, 67f, 55f)
                listOf(24f to 24f, 37f to 18f, 50f to 13f, 63f to 18f, 76f to 24f).forEach { (x, y) -> ball(x, y, 4f) }
            }
            Chess.KING -> {
                shape(path(32f, 82f, 38f, 48f, 62f, 48f, 68f, 82f))
                shape(path(46.5f, 34f, 46.5f, 20f, 41f, 20f, 41f, 13f, 46.5f, 13f, 46.5f, 7f, 53.5f, 7f, 53.5f, 13f, 59f, 13f, 59f, 20f, 53.5f, 20f, 53.5f, 34f))
                shape(Path().apply {
                    moveTo(31 * k, 48 * k); cubicTo(24 * k, 34 * k, 36 * k, 26 * k, 50 * k, 33 * k)
                    cubicTo(64 * k, 26 * k, 76 * k, 34 * k, 69 * k, 48 * k); close()
                })
                bar(33f, 46f, 67f, 53f)
            }
        }
        bar(22f, 80f, 78f, 90f)
    }
}
