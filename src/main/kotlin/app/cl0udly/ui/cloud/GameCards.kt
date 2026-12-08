package app.cl0udly.ui.cloud

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.cl0udly.data.Chess
import app.cl0udly.ui.kit.Txt
import app.cl0udly.ui.kit.tap
import app.cl0udly.ui.theme.Oc

/** The games with the cloud (ping-pong is the phone's, it needs a finger): id, name and one line on what you do. */
internal val GAME_CARDS = listOf(
    Triple("chess", "Chess", "Play against cl0udly or an AI model"),
    Triple("rain", "Catch the rain", "Catch the drops in a cup"),
    Triple("cups", "Cups", "Find the cloud under a cup"),
    Triple("echo", "Echo", "Repeat the pattern of lights"),
)

/** A game's card: a small flat picture of the game on top, its name and what you do under it. */
@Composable
internal fun GameCard(id: String, name: String, what: String, modifier: Modifier, onClick: () -> Unit) {
    val c = Oc.c
    Column(modifier.clip(Oc.round(16.dp)).background(c.surface).border(1.dp, c.border, Oc.round(16.dp)).tap(scale = 0.97f, onClick = onClick)) {
        Box(Modifier.fillMaxWidth().height(84.dp).background(c.surfaceHigh)) {
            val ink = c.text; val dim = c.textDim; val accent = c.accent; val surface = c.surface; val dark = c.isDark
            Canvas(Modifier.fillMaxSize()) { drawGamePreview(id, ink, dim, accent, surface, dark) }
        }
        // room for two lines of text, so cards side by side end level
        Column(Modifier.height(66.dp).padding(horizontal = 12.dp, vertical = 10.dp)) {
            Txt(name, size = 15.sp, weight = FontWeight.SemiBold, maxLines = 1)
            Txt(what, size = 12.sp, color = c.textDim, lineHeight = 16.sp, maxLines = 2)
        }
    }
}

private fun DrawScope.drawGamePreview(id: String, ink: Color, dim: Color, accent: Color, surface: Color, dark: Boolean) {
    val w = size.width; val h = size.height
    val u = 1.dp.toPx()
    when (id) {
        // two paddles, the ball between them, a dashed net
        "pong" -> {
            var x = 0f
            while (x < w) { drawLine(dim.copy(alpha = 0.35f), Offset(x, h / 2), Offset(x + 6 * u, h / 2), 1.5f * u); x += 12 * u }
            drawRoundRect(ink, Offset(w * 0.3f, h * 0.2f), Size(w * 0.2f, 5 * u), CornerRadius(3 * u))
            drawRoundRect(ink, Offset(w * 0.5f, h * 0.78f - 5 * u), Size(w * 0.2f, 5 * u), CornerRadius(3 * u))
            drawCircle(accent, 5 * u, Offset(w * 0.6f, h * 0.42f))
        }
        // the cloud lets drops fall into a cup
        "rain" -> {
            val cw = minOf(w * 0.3f, 64 * u)
            drawIconCloud(w / 2 - cw / 2, h * 0.1f, cw, CloudMood.Idle, 0f, 0f, INK, outline = if (dark) null else INK)
            listOf(0.4f to 0.55f, 0.55f to 0.66f, 0.64f to 0.5f).forEach { (fx, fy) ->
                drawLine(accent, Offset(w * fx, h * fy), Offset(w * fx, h * fy + 8 * u), 3 * u, cap = StrokeCap.Round)
            }
            val cx = w * 0.52f; val top = h * 0.74f
            drawPath(Path().apply { moveTo(cx - 14 * u, top); lineTo(cx - 11 * u, top + 13 * u); lineTo(cx + 11 * u, top + 13 * u); lineTo(cx + 14 * u, top) }, ink, style = Stroke(2.5f * u, cap = StrokeCap.Round))
        }
        // three cups upside down, the ball peeking from under the middle one
        "cups" -> {
            val base = h * 0.74f
            drawLine(dim.copy(alpha = 0.35f), Offset(w * 0.15f, base), Offset(w * 0.85f, base), 1.5f * u)
            drawCircle(accent, 5 * u, Offset(w * 0.5f + 13 * u, base - 5 * u))
            listOf(0.28f, 0.5f, 0.72f).forEach { fx ->
                val cx = w * fx
                drawPath(Path().apply {
                    moveTo(cx - 9 * u, base - 28 * u); lineTo(cx + 9 * u, base - 28 * u); lineTo(cx + 13 * u, base); lineTo(cx - 13 * u, base); close()
                }, ink)
            }
        }
        // four pads, one lit
        "echo" -> {
            val s = 20 * u; val gap = 6 * u
            val x0 = w / 2 - s - gap / 2; val y0 = h / 2 - s - gap / 2
            for (i in 0 until 4) {
                val tl = Offset(x0 + (i % 2) * (s + gap), y0 + (i / 2) * (s + gap))
                if (i == 1) drawRoundRect(accent, tl, Size(s, s), CornerRadius(5 * u))
                else drawRoundRect(dim.copy(alpha = 0.6f), tl, Size(s, s), CornerRadius(5 * u), style = Stroke(1.5f * u))
            }
        }
        // a corner of the board with a knight and a pawn on it
        "chess" -> {
            val sq = h * 0.36f
            val light = lerp(surface, accent, 0.14f); val darkSq = lerp(surface, accent, 0.42f)
            val x0 = w / 2 - sq * 2; val y0 = h / 2 - sq
            for (r in 0 until 2) for (f in 0 until 4) drawRect(if ((r + f) % 2 == 0) light else darkSq, Offset(x0 + f * sq, y0 + r * sq), Size(sq, sq))
            drawPiece(Chess.KNIGHT, Offset(x0 + sq, y0 + sq), sq)
            drawPiece(Chess.PAWN or Chess.BLACK, Offset(x0 + 2 * sq, y0), sq)
        }
    }
}
