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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.size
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

internal fun DrawScope.drawGamePreview(id: String, ink: Color, dim: Color, accent: Color, surface: Color, dark: Boolean) {
    val w = size.width; val h = size.height
    val u = 1.dp.toPx()
    when (id) {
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

/** Chess in full on the computer: the board of the game in progress beside what stands and the way in. */
@Composable
internal fun ChessShowcase(onPlay: () -> Unit, onHistory: () -> Unit) {
    val c = Oc.c
    val g = app.cl0udly.data.ChessGame
    androidx.compose.runtime.remember { g.load(); 0 }
    val v = g.version
    val board = androidx.compose.runtime.remember(v, g.current) { g.pos.board.copyOf() }
    val going = g.hasGame && !g.finished
    androidx.compose.foundation.layout.Row(
        Modifier.fillMaxWidth().clip(Oc.round(22.dp)).background(c.surface).border(1.dp, c.border, Oc.round(22.dp)).padding(14.dp),
        verticalAlignment = androidx.compose.ui.Alignment.CenterVertically,
    ) {
        Box(Modifier.size(220.dp).clip(Oc.round(12.dp)).tap(scale = 0.99f) { onPlay() }) {
            val surface = c.surface; val accent = c.accent
            Canvas(Modifier.fillMaxSize()) { drawMiniBoard(board, g.hasGame && g.youBlack, surface, accent) }
        }
        androidx.compose.foundation.layout.Spacer(Modifier.width(20.dp))
        Column(Modifier.weight(1f)) {
            Txt("Chess", size = 26.sp, weight = FontWeight.SemiBold)
            Txt(
                if (g.hasGame) rivalLabel(g.rival, g.level) + ", " + app.cl0udly.data.I18n.t("%d moves").format((g.moves.size + 1) / 2)
                else app.cl0udly.data.I18n.t("Play against cl0udly or an AI model"),
                size = 13.sp, color = c.textDim, raw = true, maxLines = 2,
            )
            androidx.compose.foundation.layout.Spacer(Modifier.height(18.dp))
            Box(Modifier.fillMaxWidth().clip(Oc.round(14.dp)).background(c.accent).tap { onPlay() }.padding(vertical = 12.dp), contentAlignment = androidx.compose.ui.Alignment.Center) {
                Txt(if (going) "Continue" else "Play", size = 15.sp, color = c.bg, weight = FontWeight.SemiBold)
            }
            androidx.compose.foundation.layout.Spacer(Modifier.height(8.dp))
            androidx.compose.foundation.layout.Row(
                Modifier.fillMaxWidth().clip(Oc.round(14.dp)).border(1.dp, c.border, Oc.round(14.dp)).tap { onHistory() }.padding(vertical = 11.dp),
                verticalAlignment = androidx.compose.ui.Alignment.CenterVertically, horizontalArrangement = androidx.compose.foundation.layout.Arrangement.Center,
            ) {
                app.cl0udly.ui.kit.Icon(app.cl0udly.ui.kit.Ic.Clock, 16.dp, c.text)
                androidx.compose.foundation.layout.Spacer(Modifier.width(6.dp))
                Txt("History", size = 14.sp)
            }
        }
    }
}

/** A row under "Show more": a small picture, a name and a line, and the way in. */
@Composable
internal fun MoreRow(title: String, sub: String, onClick: () -> Unit, icon: @Composable () -> Unit) {
    val c = Oc.c
    androidx.compose.foundation.layout.Row(Modifier.fillMaxWidth().tap(scale = 0.99f, onClick = onClick).padding(12.dp), verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
        Box(Modifier.size(width = 56.dp, height = 44.dp).clip(Oc.round(10.dp)).background(c.surfaceHigh), contentAlignment = androidx.compose.ui.Alignment.Center) { icon() }
        androidx.compose.foundation.layout.Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Txt(title, size = 15.sp, weight = FontWeight.Medium)
            Txt(sub, size = 12.sp, color = c.textDim, maxLines = 1)
        }
        app.cl0udly.ui.kit.Icon(app.cl0udly.ui.kit.Ic.ChevronRight, 16.dp, c.textDim)
    }
}
