package app.cl0udly.ui

import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.StartOffset
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.cl0udly.Graph
import app.cl0udly.api.Part
import app.cl0udly.api.arr
import app.cl0udly.api.obj
import app.cl0udly.api.str
import app.cl0udly.data.I18n
import app.cl0udly.ui.kit.Ic
import app.cl0udly.ui.kit.Icon
import app.cl0udly.ui.kit.Txt
import app.cl0udly.ui.kit.hoverTap
import app.cl0udly.ui.theme.Mo
import app.cl0udly.ui.theme.Oc
import kotlinx.coroutines.delay
import kotlinx.serialization.json.JsonObject

/** A line that goes on past the edge melts into it, so it reads as "there is more" and not as cut off. */
internal fun Modifier.fadeSides(s: ScrollState, bg: Color): Modifier = drawWithContent {
    drawContent()
    val w = 28.dp.toPx()
    val right = ((s.maxValue - s.value) / w).coerceIn(0f, 1f); val left = (s.value / w).coerceIn(0f, 1f)
    if (s.maxValue != Int.MAX_VALUE && right > 0f) drawRect(Brush.horizontalGradient(listOf(bg.copy(alpha = 0f), bg.copy(alpha = right)), size.width - w, size.width), Offset(size.width - w, 0f), Size(w, size.height))
    if (left > 0f) drawRect(Brush.horizontalGradient(listOf(bg.copy(alpha = left), bg.copy(alpha = 0f)), 0f, w), size = Size(w, size.height))
}

/** The lines above the window go up into the block's own colour. */
internal fun Modifier.fadeTop(bg: Color): Modifier = drawWithContent {
    drawContent()
    val h = 34.dp.toPx()
    drawRect(Brush.verticalGradient(listOf(bg, bg.copy(alpha = 0f)), 0f, h), size = Size(size.width, h))
}

/** One line of a unified diff: '+', '-', ' ' or '@' (a gap between hunks), with the line number in the new file (old for removed). */
internal class DiffRow(val kind: Char, val text: String, val num: Int?, val file: String? = null)

internal fun parseDiff(diff: String): List<DiffRow> {
    val out = ArrayList<DiffRow>()
    var old = 0; var new = 0
    var file: String? = null
    val hunk = Regex("""^@@ -(\d+)(?:,\d+)? \+(\d+)(?:,\d+)? @@""")
    diff.lineSequence().take(2000).forEach { l ->
        when {
            l.startsWith("+++ ") -> file = l.removePrefix("+++ ").removePrefix("b/").trim().takeIf { it != "/dev/null" } ?: file
            l.startsWith("--- ") || l.startsWith("diff ") || l.startsWith("index ") || l.startsWith("Index:") || l.startsWith("====") -> {} // i18n-ignore
            l.startsWith("@@") -> {
                hunk.find(l)?.let { old = it.groupValues[1].toInt(); new = it.groupValues[2].toInt() }
                if (out.isNotEmpty()) out.add(DiffRow('@', "", null))
            }
            l.startsWith("+") -> out.add(DiffRow('+', l.drop(1), new++, file))
            l.startsWith("-") -> out.add(DiffRow('-', l.drop(1), old++, file))
            l.startsWith("\\") -> {}
            else -> { out.add(DiffRow(' ', l.removePrefix(" "), new++, file)); old++ }
        }
    }
    return out
}

@Composable
private fun rowStyle(color: Color, end: Boolean = false) = TextStyle(color = color, fontFamily = Oc.mono, fontSize = codeSp(13f), lineHeight = codeLh(), textAlign = if (end) TextAlign.End else TextAlign.Unspecified)

@Composable
private fun DiffLine(r: DiffRow, lang: String, tint: Boolean, signs: Boolean) {
    val c = Oc.c
    val bg = if (!tint) Color.Transparent else when (r.kind) { '+' -> c.ok.copy(alpha = .13f); '-' -> c.danger.copy(alpha = .13f); else -> Color.Transparent }
    Row(Modifier.fillMaxWidth().background(bg)) {
        Text(r.num?.toString().orEmpty(), style = rowStyle(c.textDim.copy(alpha = 0.45f), end = true), softWrap = false, modifier = Modifier.width(46.dp).padding(end = 12.dp))
        if (signs) Text(when (r.kind) { '+' -> "+"; '-' -> "−"; else -> " " }, style = rowStyle(if (r.kind == '+') c.ok else c.danger), softWrap = false, modifier = Modifier.width(16.dp))
        Text(remember(r, lang, c) { highlight(r.text.take(600), lang.ifBlank { "code" }, c) }, style = rowStyle(c.text), softWrap = false, maxLines = 1, modifier = Modifier.padding(end = 16.dp))
    }
}

/** A file edit as in a code review: the file and +added −removed on top, line numbers, the code coloured, changed lines tinted across. */
@Composable
fun DiffView(diff: String, file: String? = null) {
    val c = Oc.c
    val rows = remember(diff) { parseDiff(diff) }
    val name = file ?: rows.firstNotNullOfOrNull { it.file }
    val lang = name?.substringAfterLast('.', "").orEmpty()
    var all by remember(diff) { mutableStateOf(rows.size <= 80) }
    Column(Modifier.fillMaxWidth().clip(Oc.round(14.dp)).background(c.codeBg).padding(bottom = 10.dp)) {
        Row(Modifier.fillMaxWidth().height(40.dp).padding(horizontal = 16.dp), verticalAlignment = Alignment.CenterVertically) {
            Txt(name?.substringAfterLast('/') ?: "changes", size = 13.sp, color = c.textDim, weight = FontWeight.Medium, maxLines = 1, raw = name != null, modifier = Modifier.weight(1f))
            Counts(rows)
        }
        val side = rememberScrollState()
        BoxWithConstraints(Modifier.fillMaxWidth().fadeSides(side, c.codeBg)) {
            val full = maxWidth
            Box(Modifier.horizontalScroll(side)) { Column(Modifier.width(IntrinsicSize.Max).widthIn(min = full)) {
                (if (all) rows else rows.take(60)).forEach { r ->
                    if (r.kind == '@') Text("⋯", style = rowStyle(c.textDim.copy(alpha = 0.6f)), modifier = Modifier.padding(start = 24.dp))
                    else DiffLine(r, lang, tint = true, signs = Graph.prefs.diffSigns)
                }
            } }
        }
        if (!all) ShowAll(rows.size) { all = true }
    }
}

@Composable
private fun Counts(rows: List<DiffRow>) {
    val c = Oc.c
    val plus = rows.count { it.kind == '+' }; val minus = rows.count { it.kind == '-' }
    if (plus > 0) Txt("+$plus", size = 13.sp, color = c.ok, family = Oc.mono, raw = true)
    if (minus > 0) { Spacer(Modifier.width(6.dp)); Txt("−$minus", size = 13.sp, color = c.danger, family = Oc.mono, raw = true) }
}

@Composable
internal fun ShowAll(lines: Int, onClick: () -> Unit) {
    val c = Oc.c
    Row(Modifier.fillMaxWidth().hoverTap(Oc.round(8.dp), onClick = onClick).padding(vertical = 9.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Center) {
        Txt("Show all $lines lines", size = 13.sp, color = c.textDim)
        Spacer(Modifier.width(6.dp)); Icon(Ic.Chevron, 14.dp, c.textDim)
    }
}

private const val ROWS = 10

private val WRITES = setOf("write", "edit", "multiedit", "patch", "apply_patch") // i18n-ignore

/**
 * The file to show as it is written: the latest one, until its card has folded. Not one that was finished before the
 * chat was opened ([before]), and not one a stopped or killed task left half-way: nobody is writing it any more.
 */
internal fun fileInWork(parts: List<Part>, running: Boolean, before: Set<String>, folded: Set<String>): Part? =
    parts.lastOrNull { it.raw.str("tool") in WRITES }?.takeIf { p ->
        val s = p.raw.obj("state")?.str("status")
        p.id !in before && p.id !in folded && (s == "completed" || running && s != "error")
    }

/**
 * The agent writing a file, seen while it happens. OpenCode sends nothing of a file until the model has finished it,
 * so at first there is only the fact of it: the lines to come as grey bars and the seconds, instead of a screen that
 * looks stuck. Then the text itself runs through a small window, quickly and line by line, with the count going up,
 * and the card folds into its line, which [onDone] asks for. The phone has the same card.
 */
@Composable
fun WritingCard(p: Part, file: String?, onDone: () -> Unit) {
    val c = Oc.c
    val st = p.raw.obj("state")
    val status = st?.str("status")
    val motion = Mo.enabled
    val write = p.raw.str("tool") == "write"
    val rows = remember(p.id, st?.obj("input")?.size ?: 0) { rowsOf(st, write) }
    var at by remember(p.id) { mutableIntStateOf(0) }
    // it failed, or it is done and there is nothing to show of it
    val over = status == "error" || status == "completed" && rows.isEmpty()
    LaunchedEffect(p.id, rows.isEmpty(), over) {
        if (over) { onDone(); return@LaunchedEffect }
        if (rows.isEmpty()) return@LaunchedEffect
        if (motion) {
            val took = (rows.size * 45L).coerceIn(450L, 1_700L)
            val t0 = withFrameNanos { it }
            while (at < rows.size) { val t = withFrameNanos { it }; at = (rows.size * (t - t0) / 1e6 / took).toInt().coerceIn(1, rows.size) }
        } else at = rows.size
        delay(if (motion) 900 else 1_500)
        onDone()
    }
    var sec by remember(p.id) { mutableIntStateOf(0) }
    LaunchedEffect(p.id, rows.isEmpty()) { while (rows.isEmpty()) { delay(1_000); sec++ } }

    Column(Modifier.padding(top = 4.dp, bottom = 6.dp).widthIn(max = 640.dp).fillMaxWidth().clip(Oc.round(14.dp)).background(c.codeBg).animateContentSize(tween(Mo.SMALL, easing = Mo.Out))) {
        Row(Modifier.fillMaxWidth().height(40.dp).padding(horizontal = 16.dp), verticalAlignment = Alignment.CenterVertically) {
            Txt(file ?: if (write) "Writing a file" else "Editing a file", size = 13.sp, color = if (file != null) c.text else c.textDim, weight = FontWeight.Medium, maxLines = 1, raw = file != null, modifier = Modifier.weight(1f))
            if (rows.isEmpty()) { if (sec >= 3) Txt(I18n.t("%d s").format(sec), size = 13.sp, color = c.textDim, raw = true) } else Counts(rows.take(at))
        }
        if (rows.isEmpty()) Coming(motion)
        else {
            val lang = file?.substringAfterLast('.', "").orEmpty()
            val from = (at - ROWS).coerceAtLeast(0)
            Column(Modifier.fillMaxWidth().then(if (from > 0) Modifier.fadeTop(c.codeBg) else Modifier).padding(bottom = 12.dp)) {
                rows.subList(from, at).forEach { DiffLine(it, lang, tint = !write, signs = false) }
            }
        }
    }
}

/** The lines to come: grey bars that breathe one after another. */
@Composable
private fun Coming(motion: Boolean) {
    val c = Oc.c
    val t = rememberInfiniteTransition(label = "coming")
    Column(Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 18.dp), verticalArrangement = Arrangement.spacedBy(11.dp)) {
        listOf(0.42f to 0, 0.74f to 18, 0.58f to 18, 0.30f to 0).forEachIndexed { i, (w, indent) ->
            val a by t.animateFloat(0.07f, 0.17f, infiniteRepeatable(tween(700), RepeatMode.Reverse, StartOffset(i * 160)), label = "bar$i")
            Box(Modifier.padding(start = indent.dp).fillMaxWidth(w).height(9.dp).graphicsLayer { alpha = if (motion) a else 0.12f }.clip(androidx.compose.foundation.shape.CircleShape).background(c.text))
        }
    }
}

private fun rowsOf(st: JsonObject?, write: Boolean): List<DiffRow> {
    val input = st?.obj("input") ?: return emptyList()
    if (write) return input.str("content")?.takeIf { it.isNotEmpty() }?.trimEnd('\n')?.lines()?.mapIndexed { i, l -> DiffRow('+', l, i + 1) }.orEmpty()
    st.obj("metadata")?.str("diff")?.takeIf { it.isNotBlank() }?.let { d -> return parseDiff(d).filter { it.kind != '@' } }
    val pairs = input.arr("edits")?.mapNotNull { it as? JsonObject } ?: listOf(input)
    val rows = pairs.flatMap { e ->
        e.str("oldString").orEmpty().lines().filter { it.isNotBlank() }.map { DiffRow('-', it, null) } + e.str("newString").orEmpty().lines().filter { it.isNotBlank() }.map { DiffRow('+', it, null) }
    }
    return rows.ifEmpty { input.str("patchText")?.lines()?.filter { it.startsWith("+") || it.startsWith("-") }?.map { DiffRow(it[0], it.drop(1), null) }.orEmpty() }
}
