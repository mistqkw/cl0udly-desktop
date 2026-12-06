package app.cl0udly.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.isCtrlPressed
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.cl0udly.data.Attachments
import app.cl0udly.ui.kit.Ic
import app.cl0udly.ui.kit.Icon
import app.cl0udly.ui.theme.Oc
import app.cl0udly.ui.kit.Txt
import app.cl0udly.ui.kit.hoverTap
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

/** The attached picture being edited before it is sent; drawn over everything by [PhotoEditorHost]. */
object PhotoEdit {
    var path by mutableStateOf<String?>(null)
    /** Called with the edited copy's path; the composer swaps it in for the original. */
    var onDone: (String) -> Unit = {}
}

private val INKS = listOf(Color(0xFFFF3B30), Color(0xFFFFFFFF), Color(0xFF141413), Color(0xFF4A7DFB), Color(0xFFFFCC00))

private class Line(val color: Color, val width: Float, val points: List<Offset>)

/**
 * Before a picture is sent: draw on it with a pencil to show what you mean, or crop it. Opens from the
 * pencil on the picture above the field; Done saves an edited copy and puts it in the original's place.
 * Ctrl+Z takes back the last line, Esc closes without saving.
 */
@Composable
fun PhotoEditorHost() {
    val path = PhotoEdit.path ?: return
    val img = rememberImage(path)
    val scope = rememberCoroutineScope()
    val strokes = remember(path) { mutableStateListOf<Line>() }
    var crop by remember(path) { mutableStateOf<Rect?>(null) }
    var mode by remember(path) { mutableStateOf("draw") }
    var color by remember(path) { mutableStateOf(INKS[0]) }
    var saving by remember(path) { mutableStateOf(false) }
    val focus = remember { FocusRequester() }
    LaunchedEffect(path) { runCatching { focus.requestFocus() } }
    fun close() { PhotoEdit.path = null }
    fun undo() { if (mode == "draw" && strokes.isNotEmpty()) strokes.removeAt(strokes.lastIndex) else if (mode == "crop") crop = null }
    fun done() {
        if (saving) return
        saving = true
        scope.launch {
            val out = withContext(Dispatchers.IO) { runCatching { save(path, strokes.toList(), crop) }.getOrNull() }
            saving = false
            if (out != null) PhotoEdit.onDone(out)
            close()
        }
    }
    Column(
        Modifier.fillMaxSize().background(Color(0xF2101010)).clickable(remember { MutableInteractionSource() }, null) {}
            .focusRequester(focus).focusable()
            .onPreviewKeyEvent {
                if (it.type != KeyEventType.KeyDown) false
                else when {
                    it.key == Key.Escape -> { close(); true }
                    it.key == Key.Z && it.isCtrlPressed -> { undo(); true }
                    it.key == Key.Enter -> { done(); true }
                    else -> false
                }
            },
    ) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
            Btn("Cancel") { close() }
            Spacer(Modifier.weight(1f))
            ToolBtn(Ic.Edit, mode == "draw") { mode = "draw" }
            Spacer(Modifier.width(8.dp))
            ToolBtn(Ic.Crop, mode == "crop") { mode = "crop"; if (crop == null) img?.let { crop = Rect(0f, 0f, it.width.toFloat(), it.height.toFloat()) } }
            Spacer(Modifier.width(8.dp))
            ToolBtn(Ic.Undo, false) { undo() }
            Spacer(Modifier.width(18.dp))
            if (mode == "draw") Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                INKS.forEach { k ->
                    Box(Modifier.size(22.dp).clip(Oc.pill).background(k).border(if (k == color) 2.5.dp else 1.dp, if (k == color) Color.White else Color.White.copy(alpha = .4f), Oc.pill).clickable { color = k })
                }
            } else Txt("Drag the corners", size = 13.sp, color = Color.White.copy(alpha = .7f))
            Spacer(Modifier.weight(1f))
            Btn(if (saving) "Saving…" else "Done", bold = true) { done() }
        }
        BoxWithConstraints(Modifier.weight(1f).fillMaxWidth().padding(24.dp), contentAlignment = Alignment.Center) {
            val b = img ?: return@BoxWithConstraints
            val bw = constraints.maxWidth.toFloat()
            val bh = constraints.maxHeight.toFloat()
            val s = minOf(bw / b.width, bh / b.height)
            val ox = (bw - b.width * s) / 2
            val oy = (bh - b.height * s) / 2
            var live by remember(path) { mutableStateOf<List<Offset>>(emptyList()) }
            var grab by remember(path) { mutableStateOf(-1) }
            val pen = 3f / s * 1.4f
            fun toImg(p: Offset) = Offset((p.x - ox) / s, (p.y - oy) / s)
            Canvas(
                Modifier.fillMaxSize().pointerInput(mode, s, crop) {
                    detectDragGestures(
                        onDragStart = { p ->
                            if (mode == "draw") live = listOf(toImg(p))
                            else crop?.let { r ->
                                val q = toImg(p)
                                val near = listOf(r.topLeft, r.topRight, r.bottomLeft, r.bottomRight).indexOfFirst { (it - q).getDistance() < 24f / s }
                                grab = if (near >= 0) near else if (r.contains(q)) 4 else -1
                            }
                        },
                        onDrag = { ch, d ->
                            ch.consume()
                            if (mode == "draw") live = live + toImg(ch.position)
                            else crop?.let { r ->
                                val dx = d.x / s
                                val dy = d.y / s
                                val w = b.width.toFloat()
                                val h = b.height.toFloat()
                                val min = 40f / s
                                crop = when (grab) {
                                    0 -> Rect((r.left + dx).coerceIn(0f, r.right - min), (r.top + dy).coerceIn(0f, r.bottom - min), r.right, r.bottom)
                                    1 -> Rect(r.left, (r.top + dy).coerceIn(0f, r.bottom - min), (r.right + dx).coerceIn(r.left + min, w), r.bottom)
                                    2 -> Rect((r.left + dx).coerceIn(0f, r.right - min), r.top, r.right, (r.bottom + dy).coerceIn(r.top + min, h))
                                    3 -> Rect(r.left, r.top, (r.right + dx).coerceIn(r.left + min, w), (r.bottom + dy).coerceIn(r.top + min, h))
                                    4 -> r.translate(dx.coerceIn(-r.left, w - r.right), dy.coerceIn(-r.top, h - r.bottom))
                                    else -> r
                                }
                            }
                        },
                        onDragEnd = { if (mode == "draw" && live.size > 1) strokes.add(Line(color, pen, live)); live = emptyList(); grab = -1 },
                        onDragCancel = { live = emptyList(); grab = -1 },
                    )
                },
            ) {
                drawImage(b, dstOffset = IntOffset(ox.toInt(), oy.toInt()), dstSize = IntSize((b.width * s).toInt(), (b.height * s).toInt()))
                fun line(l: List<Offset>, c: Color, w: Float) {
                    if (l.size < 2) return
                    val p = Path().apply { moveTo(ox + l[0].x * s, oy + l[0].y * s); l.drop(1).forEach { lineTo(ox + it.x * s, oy + it.y * s) } }
                    drawPath(p, c, style = Stroke(w * s, cap = StrokeCap.Round, join = StrokeJoin.Round))
                }
                strokes.forEach { line(it.points, it.color, it.width) }
                line(live, color, pen)
                val cr = crop
                if (cr != null && mode == "crop") {
                    val r = Rect(ox + cr.left * s, oy + cr.top * s, ox + cr.right * s, oy + cr.bottom * s)
                    val dim = Color.Black.copy(alpha = .55f)
                    val full = Rect(ox, oy, ox + b.width * s, oy + b.height * s)
                    drawRect(dim, full.topLeft, Size(full.width, r.top - full.top))
                    drawRect(dim, Offset(full.left, r.bottom), Size(full.width, full.bottom - r.bottom))
                    drawRect(dim, Offset(full.left, r.top), Size(r.left - full.left, r.height))
                    drawRect(dim, Offset(r.right, r.top), Size(full.right - r.right, r.height))
                    drawRect(Color.White, r.topLeft, r.size, style = Stroke(1.5f))
                    val k = 18f
                    listOf(r.topLeft to Offset(1f, 1f), r.topRight to Offset(-1f, 1f), r.bottomLeft to Offset(1f, -1f), r.bottomRight to Offset(-1f, -1f)).forEach { (c, d) ->
                        drawLine(Color.White, c, c + Offset(k * d.x, 0f), 3.5f, StrokeCap.Round)
                        drawLine(Color.White, c, c + Offset(0f, k * d.y), 3.5f, StrokeCap.Round)
                    }
                }
            }
        }
    }
}

@Composable
private fun Btn(label: String, bold: Boolean = false, onClick: () -> Unit) {
    Box(Modifier.hoverTap(Oc.round(8.dp), onClick = onClick).padding(horizontal = 12.dp, vertical = 7.dp)) {
        Txt(label, size = 15.sp, color = Color.White, weight = if (bold) androidx.compose.ui.text.font.FontWeight.SemiBold else null)
    }
}

@Composable
private fun ToolBtn(ic: Ic, on: Boolean, onClick: () -> Unit) {
    Box(
        Modifier.size(34.dp).clip(Oc.pill).background(if (on) Color.White else Color.White.copy(alpha = .12f)).clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) { Icon(ic, 17.dp, if (on) Color.Black else Color.White) }
}

/** The edited copy next to the other pasted pictures; the original file is left as it was. */
private fun save(path: String, strokes: List<Line>, crop: Rect?): String {
    val src = javax.imageio.ImageIO.read(File(path)) ?: error("not a picture")
    val r = crop ?: Rect(0f, 0f, src.width.toFloat(), src.height.toFloat())
    val out = java.awt.image.BufferedImage(r.width.toInt().coerceAtLeast(1), r.height.toInt().coerceAtLeast(1), java.awt.image.BufferedImage.TYPE_INT_RGB)
    val g = out.createGraphics()
    g.setRenderingHint(java.awt.RenderingHints.KEY_ANTIALIASING, java.awt.RenderingHints.VALUE_ANTIALIAS_ON)
    g.translate(-r.left.toDouble(), -r.top.toDouble())
    g.drawImage(src, 0, 0, null)
    strokes.forEach { l ->
        g.color = java.awt.Color(l.color.red, l.color.green, l.color.blue, l.color.alpha)
        g.stroke = java.awt.BasicStroke(l.width, java.awt.BasicStroke.CAP_ROUND, java.awt.BasicStroke.JOIN_ROUND)
        val p = java.awt.geom.Path2D.Float()
        l.points.forEachIndexed { i, o -> if (i == 0) p.moveTo(o.x, o.y) else p.lineTo(o.x, o.y) }
        g.draw(p)
    }
    g.dispose()
    val f = File(Attachments.dir, File(path).nameWithoutExtension + "-edited-${System.currentTimeMillis()}.png")
    javax.imageio.ImageIO.write(out, "png", f)
    return f.absolutePath
}
