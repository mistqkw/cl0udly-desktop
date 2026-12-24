package app.cl0udly.ui

import app.cl0udly.ui.theme.Mo

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.LinkAnnotation
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.draw.drawBehind
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.text.TextLinkStyles
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withLink
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.cl0udly.Graph
import app.cl0udly.ui.kit.Ic
import app.cl0udly.ui.kit.Icon
import app.cl0udly.ui.kit.Txt
import app.cl0udly.ui.kit.hoverTap
import app.cl0udly.ui.theme.Oc

private sealed interface Block {
    data class Para(val text: String) : Block
    data class Head(val level: Int, val text: String) : Block
    data class Code(val lang: String, val text: String, val closed: Boolean = true) : Block
    data class Item(val mark: String, val depth: Int, val text: String) : Block
    data class Quote(val text: String) : Block
    data class Table(val rows: List<List<String>>) : Block
    data object Rule : Block
}

private val tableSep = Regex("^\\s*\\|?\\s*:?-{2,}:?\\s*(\\|\\s*:?-{2,}:?\\s*)*\\|?\\s*$")

private fun parse(src: String): List<Block> {
    val out = ArrayList<Block>()
    val lines = src.replace("\r", "").split('\n')
    var i = 0
    val para = StringBuilder()
    fun flush() { if (para.isNotBlank()) out.add(Block.Para(para.toString().trim())); para.setLength(0) }
    while (i < lines.size) {
        val l = lines[i]
        val t = l.trimStart()
        when {
            t.startsWith("```") -> {
                flush()
                val lang = t.removePrefix("```").trim()
                val sb = StringBuilder()
                i++
                while (i < lines.size && !lines[i].trimStart().startsWith("```")) { sb.appendLine(lines[i]); i++ }
                out.add(Block.Code(lang, sb.toString().trimEnd('\n'), closed = i < lines.size))
            }
            Regex("^#{1,6} ").containsMatchIn(t) -> { flush(); out.add(Block.Head(t.takeWhile { it == '#' }.length, t.dropWhile { it == '#' }.trim())) }
            Regex("^([-*+]|\\d+[.)]) ").containsMatchIn(t) -> {
                flush()
                val mark = t.substringBefore(' ')
                out.add(Block.Item(if (mark[0].isDigit()) mark else "•", (l.length - t.length) / 2, t.substringAfter(' ')))
            }
            t.startsWith(">") -> {
                // the lines of one quote are one quote
                flush()
                val q = StringBuilder()
                while (i < lines.size && lines[i].trimStart().startsWith(">")) { q.appendLine(lines[i].trimStart().removePrefix(">").trimStart()); i++ }
                out.add(Block.Quote(q.toString().trimEnd())); continue
            }
            l.contains('|') && i + 1 < lines.size && lines[i + 1].contains('-') && tableSep.matches(lines[i + 1]) -> {
                flush()
                fun cells(x: String) = x.trim().removePrefix("|").removeSuffix("|").split('|').map { it.trim() }
                val rows = arrayListOf(cells(l)); i += 2
                while (i < lines.size && lines[i].contains('|') && lines[i].isNotBlank()) { rows.add(cells(lines[i])); i++ }
                out.add(Block.Table(rows)); continue
            }
            Regex("^(-{3,}|\\*{3,}|_{3,})$").matches(t.trim()) -> { flush(); out.add(Block.Rule) }
            t.isBlank() -> flush()
            else -> { if (para.isNotEmpty()) para.append('\n'); para.append(l) }
        }
        i++
    }
    flush()
    return out
}

/**
 * While a reply types out the text changes every frame. A blank line outside a code block always ends a block
 * here, so everything before the last such line parses to the same blocks every time: it is parsed once, and
 * only the tail is parsed per frame.
 */
@Composable
private fun rememberBlocks(text: String): List<Block> {
    val cut = stableCut(text)
    val head = text.substring(0, cut)
    val headBlocks = remember(head) { parse(head) }
    val tail = text.substring(cut)
    return remember(headBlocks, tail) { if (tail.isBlank()) headBlocks else headBlocks + parse(tail) }
}

/** Where the last blank line outside a code fence ends; 0 when there is none. */
private fun stableCut(text: String): Int {
    var cut = 0
    var fenced = false
    var start = 0
    while (start < text.length) {
        val end = text.indexOf('\n', start).let { if (it < 0) text.length else it }
        val line = text.substring(start, end)
        if (line.trimStart().startsWith("```")) fenced = !fenced
        else if (!fenced && line.isBlank() && end < text.length) cut = end + 1
        start = end + 1
    }
    return cut
}

private const val CODE = "md-code"

/** Inline code is blue, like in Claude's app: a light blue on dark, a deeper one on light. */
private fun codeBlue(dark: Boolean) = if (dark) androidx.compose.ui.graphics.Color(0xFF7FA8F5) else androidx.compose.ui.graphics.Color(0xFF2F64CC)

/** Text with `inline code` drawn in a rounded frame with a faint fill, line by line when it wraps (as on the phone). */
@Composable
private fun MdText(text: AnnotatedString, style: TextStyle, modifier: Modifier = Modifier, end: Boolean = false) {
    val c = Oc.c
    val codes = remember(text) { text.getStringAnnotations(CODE, 0, text.length) }
    var layout by remember { androidx.compose.runtime.mutableStateOf<androidx.compose.ui.text.TextLayoutResult?>(null) }
    val draw = if (codes.isEmpty()) modifier else modifier.drawBehind {
        val l = layout ?: return@drawBehind
        val fs = style.fontSize.toPx()
        val h = fs * 0.88f * 1.45f
        val r = androidx.compose.ui.geometry.CornerRadius(6.dp.toPx())
        val stroke = androidx.compose.ui.graphics.drawscope.Stroke(1.dp.toPx())
        codes.forEach { a ->
            if (a.end <= a.start || a.end > l.layoutInput.text.length) return@forEach
            for (line in l.getLineForOffset(a.start)..l.getLineForOffset(a.end - 1)) {
                val s = maxOf(a.start, l.getLineStart(line)); val e = minOf(a.end, l.getLineEnd(line, visibleEnd = true))
                if (e <= s) continue
                val x0 = l.getHorizontalPosition(s, usePrimaryDirection = true)
                val x1 = if (e >= l.getLineEnd(line, visibleEnd = true)) l.getLineRight(line) else l.getHorizontalPosition(e, usePrimaryDirection = true)
                val mid = l.getLineBaseline(line) - fs * 0.33f
                val tl = androidx.compose.ui.geometry.Offset(minOf(x0, x1), mid - h / 2)
                val sz = androidx.compose.ui.geometry.Size(kotlin.math.abs(x1 - x0), h)
                drawRoundRect(c.surfaceHigh, tl, sz, r)
                drawRoundRect(c.border, tl, sz, r, style = stroke)
            }
        }
    }
    // RTL (issue #23): a paragraph mostly in Arabic, Hebrew or Persian reads from the right, as on the phone
    val dir = remember(text) { if (isRtl(text.text)) androidx.compose.ui.text.style.TextDirection.Rtl else androidx.compose.ui.text.style.TextDirection.Ltr }
    Text(marked(if (end) text.fadingEnd(style.color) else text), style = style.copy(textDirection = dir), modifier = draw, onTextLayout = { layout = it })
}

/**
 * How a reply on its way is shown: [going] while more of it is to come (an unfinished code block stays a window on its
 * last lines), [fresh] is 1 while words flow and sinks to 0 when they stop: the last words of the text are that much paler.
 */
class Typing(val going: Boolean, val fresh: androidx.compose.runtime.State<Float>)
val LocalTyping = androidx.compose.runtime.compositionLocalOf<Typing?> { null }

/** The last words of a text that is being typed, paler toward its end; code in the line keeps its own colour. */
@Composable
private fun AnnotatedString.fadingEnd(color: androidx.compose.ui.graphics.Color): AnnotatedString {
    val fresh = LocalTyping.current?.fresh?.value ?: return this
    if (fresh <= 0.01f || text.isEmpty()) return this
    val codes = getStringAnnotations(CODE, 0, text.length)
    val step = 5; val steps = 7
    return AnnotatedString.Builder(this).apply {
        for (k in 0 until steps) {
            val b = text.length - k * step; val a = maxOf(0, b - step)
            if (b <= 0) break
            if (codes.any { it.start < b && it.end > a }) continue
            addStyle(SpanStyle(color = color.copy(alpha = color.alpha * (1f - fresh * 0.85f * (steps - k) / steps))), a, b)
        }
    }.toAnnotatedString()
}

/** What "Find in chat" looks for, for the texts under it to mark; [here]: in the message being shown the marks are stronger. */
data class FindMark(val q: String, val here: Boolean)
val LocalFind = androidx.compose.runtime.compositionLocalOf<FindMark?> { null }

/** The text with every place of the words marked as with a highlighter; the letters stay as they are. */
@Composable
fun marked(text: AnnotatedString): AnnotatedString {
    val m = LocalFind.current ?: return text
    val ink = Oc.c.text
    return remember(text, m, ink) {
        val needle = app.cl0udly.data.Search.fold(m.q.trim())
        if (needle.length < 2) return@remember text
        val folded = app.cl0udly.data.Search.fold(text.text)
        val style = androidx.compose.ui.text.SpanStyle(background = ink.copy(alpha = if (m.here) 0.26f else 0.13f))
        AnnotatedString.Builder(text).apply {
            var i = folded.indexOf(needle)
            while (i >= 0) { addStyle(style, i, i + needle.length); i = folded.indexOf(needle, i + needle.length) }
        }.toAnnotatedString()
    }
}

/**
 * In a right-to-left paragraph every left-to-right run ("API v2.5", "GPT-6", "12 + 34 = 46") is isolated, so
 * the Unicode rules can't read its spaces and signs as Arabic and turn "12 + 34 = 46" into "46 = 34 + 12".
 * A run starts and ends on a Latin letter or a digit: the sentence's own full stop stays outside it.
 */
private val ltrRun = Regex("[A-Za-z0-9](?:[^\\u0590-\\u08FF\\uFB1D-\\uFDFF\\uFE70-\\uFEFF\\n\\u2066-\\u2069]*[A-Za-z0-9%)\\]])?")

/** Inline marks: **bold**, *italic*, `code`, [links](url). */
@Composable
private fun inline(s: String): AnnotatedString {
    val c = Oc.c
    val mono = Oc.mono
    val rtl = isRtl(s)
    return buildAnnotatedString {
        val plain = StringBuilder()
        fun flush() {
            if (plain.isEmpty()) return
            append(if (rtl) ltrRun.replace(plain) { "\u2066" + it.value + "\u2069" } else plain.toString())
            plain.setLength(0)
        }
        fun ltr(t: String) = if (rtl) "\u2066" + t + "\u2069" else t
        var i = 0
        while (i < s.length) {
            val rest = s.substring(i)
            if (!(rest.startsWith("**") || rest.startsWith("`") || rest.startsWith("[") || rest.startsWith("*") || rest.startsWith("_"))) { plain.append(s[i]); i++; continue }
            flush()
            when {
                rest.startsWith("**") && rest.indexOf("**", 2) > 2 -> {
                    val e = rest.indexOf("**", 2)
                    withStyle(SpanStyle(fontWeight = FontWeight.SemiBold)) { append(if (rtl) ltrRun.replace(rest.substring(2, e)) { "\u2066" + it.value + "\u2069" } else rest.substring(2, e)) }
                    i += e + 2
                }
                rest.startsWith("`") && rest.indexOf('`', 1) > 1 -> {
                    val e = rest.indexOf('`', 1)
                    // a blue word in a rounded frame, like Claude's app (MdText draws the frame); thin spaces give it room
                    withStyle(SpanStyle(fontFamily = mono, color = codeBlue(c.isDark), fontSize = 0.88.em())) {
                        pushStringAnnotation(CODE, ""); append(ltr("\u2009" + rest.substring(1, e) + "\u2009")); pop()
                    }
                    i += e + 1
                }
                rest.startsWith("[") && Regex("^\\[([^]]+)]\\(([^)\\s]+)\\)").find(rest) != null -> {
                    val m = Regex("^\\[([^]]+)]\\(([^)\\s]+)\\)").find(rest)!!
                    withLink(LinkAnnotation.Url(m.groupValues[2], TextLinkStyles(SpanStyle(color = c.link)))) { append(m.groupValues[1]) }
                    i += m.value.length
                }
                (rest.startsWith("*") || rest.startsWith("_")) && rest.length > 2 && !rest[1].isWhitespace() && rest.indexOf(rest[0], 1) > 1 -> {
                    val e = rest.indexOf(rest[0], 1)
                    withStyle(SpanStyle(fontStyle = FontStyle.Italic)) { append(if (rtl) ltrRun.replace(rest.substring(1, e)) { "\u2066" + it.value + "\u2069" } else rest.substring(1, e)) }
                    i += e + 1
                }
                else -> { plain.append(s[i]); i++ }
            }
        }
        flush()
    }
}

private fun Double.em() = androidx.compose.ui.unit.TextUnit(this.toFloat(), androidx.compose.ui.unit.TextUnitType.Em)

@Composable
fun Markdown(text: String, modifier: Modifier = Modifier, cards: Boolean = false) {
    val c = Oc.c
    val blocks = rememberBlocks(text)
    val body = TextStyle(color = c.text, fontSize = M.body, lineHeight = M.bodyLine * Oc.lineK, fontFamily = Oc.reply)
    // models often mark parts with a bold line ("**Setup**", "**Step 2:**") instead of a heading: count it as one
    val headed = remember(blocks, cards) { if (cards) blocks.map { it.asHead() } else blocks }
    if (cards && headed.any { it is Block.Head }) {
        // like in Claude: what comes before the first heading stays plain, each heading starts a card of its own
        val sections = remember(headed) { sections(headed) }
        Column(modifier, verticalArrangement = Arrangement.spacedBy(12.dp)) {
            sections.forEachIndexed { i, sec ->
                val boxed = sec.first() is Block.Head
                Column(
                    if (boxed) Modifier.fillMaxWidth().clip(Oc.round(20.dp)).border(1.dp, c.border, Oc.round(20.dp)).padding(horizontal = 18.dp, vertical = 16.dp) else Modifier.fillMaxWidth(),
                ) { sec.forEachIndexed { j, b -> Box(Modifier.padding(top = gap(sec.getOrNull(j - 1), b))) { MdBlock(b, body, end = i == sections.lastIndex && j == sec.lastIndex) } } }
            }
        }
        return
    }
    Column(modifier) {
        blocks.forEachIndexed { i, b -> Box(Modifier.padding(top = gap(blocks.getOrNull(i - 1), b))) { MdBlock(b, body, end = i == blocks.lastIndex) } }
    }
}

/** The room over a block: a list stays together, a paragraph after it stands apart, a heading holds to its own text. */
private fun gap(before: Block?, b: Block): androidx.compose.ui.unit.Dp = when {
    before == null -> 0.dp
    before is Block.Item && b is Block.Item -> 7.dp
    b is Block.Head -> M.paragraphGap + 8.dp
    before is Block.Head -> 8.dp
    else -> M.paragraphGap
}

/** A paragraph that is one bold phrase and nothing else, as a level 3 heading. */
private fun Block.asHead(): Block {
    if (this !is Block.Para) return this
    val m = BOLD_LINE.matchEntire(text.trim()) ?: return this
    return Block.Head(3, m.groupValues[1].trim().removeSuffix(":"))
}
private val BOLD_LINE = Regex("""\*\*([^*\n]{2,80})\*\*:?""")

/** A heading starts a new section; a rule only ends one (it is not drawn between cards). */
private fun sections(blocks: List<Block>): List<List<Block>> {
    val out = ArrayList<MutableList<Block>>()
    blocks.forEach { b ->
        when {
            b is Block.Head -> out += mutableListOf<Block>(b)
            b == Block.Rule -> out += mutableListOf<Block>()
            out.isEmpty() -> out += mutableListOf(b)
            else -> out.last() += b
        }
    }
    return out.filter { it.isNotEmpty() }
}

@Composable
private fun MdBlock(b: Block, body: TextStyle, end: Boolean = false) {
    val c = Oc.c
    when (b) {
        is Block.Para -> MdText(inline(b.text), body, end = end)
        is Block.Head -> MdText(
            inline(b.text),
            body.copy(fontSize = when (b.level) { 1 -> 24.sp; 2 -> 21.sp; else -> 18.sp }, lineHeight = 30.sp, fontWeight = FontWeight.SemiBold, fontFamily = Oc.heading), end = end,
        )
        is Block.Item -> Row(Modifier.padding(start = (b.depth * 18 + 4).dp)) {
            Text(b.mark, style = body.copy(color = c.text), modifier = Modifier.width(if (b.mark == "•") 18.dp else 26.dp))
            MdText(inline(b.text), body, end = end)
        }
        is Block.Quote -> Row(Modifier.height(androidx.compose.foundation.layout.IntrinsicSize.Min)) {
            // as tall as the quote: it used to stand beside the first line only
            Box(Modifier.width(2.dp).fillMaxHeight().background(c.border))
            Spacer(Modifier.width(12.dp))
            MdText(inline(b.text), body.copy(color = c.textDim), end = end)
        }
        is Block.Code -> when (b.lang.lowercase()) {
            "next" -> Unit // offered as buttons at the end of the chat (NextSteps)
            "plot" -> PlotBlock(b.text)
            "chart" -> ChartBlock(b.text, b.closed)
            "svg" -> SvgBlock(b.text, b.closed && b.text.contains("</svg>"))
            else -> CodeBlock(b.lang, b.text, live = end && !b.closed && LocalTyping.current?.going == true)
        }
        is Block.Table -> TableBlock(b.rows)
        Block.Rule -> Box(Modifier.fillMaxWidth().height(1.dp).background(c.border))
    }
}

/**
 * A table takes the width its words need: columns that fit stand side by side across the block, wide ones wrap inside
 * their share, and only a table too wide even for that scrolls. Numbers stand under one another at the right.
 */
@Composable
private fun TableBlock(rows: List<List<String>>) {
    val c = Oc.c
    val n = rows.maxOf { it.size }
    val cells = rows.map { row -> List(n) { i -> inline(row.getOrNull(i).orEmpty()) } }
    val numeric = remember(rows) { List(n) { i -> i > 0 && rows.size > 1 && rows.drop(1).all { r -> r.getOrNull(i).orEmpty().trim('*', '`', ' ').let { v -> v.isEmpty() || NUMBER.matches(v) } } && rows.drop(1).any { !it.getOrNull(i).isNullOrBlank() } } }
    val style = TextStyle(color = c.text, fontSize = 15.sp, lineHeight = 22.sp, fontFamily = Oc.body)
    val measurer = androidx.compose.ui.text.rememberTextMeasurer(0)
    val density = androidx.compose.ui.platform.LocalDensity.current
    // the word that can't be broken, and the whole cell in one line, per column
    val need = remember(rows, style, density) {
        List(n) { i ->
            val col = cells.map { it[i] }
            fun w(t: AnnotatedString) = measurer.measure(t, style.copy(fontWeight = FontWeight.Medium), softWrap = false).size.width
            (col.maxOf { t -> t.text.split(' ', '\n').maxByOrNull { it.length }?.let { w(AnnotatedString(it)) } ?: 0 }) to col.maxOf { w(it) }
        }
    }
    androidx.compose.foundation.layout.BoxWithConstraints(Modifier.fillMaxWidth().clip(Oc.round(14.dp)).background(c.codeBg)) {
        val pad = with(density) { 18.dp.roundToPx() }; val between = with(density) { 24.dp.roundToPx() }
        val room = constraints.maxWidth - pad * 2 - between * (n - 1)
        val cap = with(density) { 320.dp.roundToPx() }
        val widths = remember(need, room) {
            val low = need.map { minOf(it.first, cap) }; val full = need.map { it.second }
            when {
                full.sum() <= room -> { val spare = (room - full.sum()) / n; full.map { it + spare } }
                low.sum() <= room -> { val extra = full.zip(low) { f, l -> (f - l).toLong() }; val all = extra.sum().coerceAtLeast(1); low.mapIndexed { i, l -> l + ((room - low.sum()) * extra[i] / all).toInt() } }
                else -> full.zip(low) { f, l -> f.coerceIn(l, cap) }
            }
        }
        val side = rememberScrollState()
        val whole = maxWidth
        val wide = with(density) { (widths.sum() + pad * 2 + between * (n - 1)).toDp() }
        Box(Modifier.fadeSides(side, c.codeBg).horizontalScroll(side)) {
            Column(Modifier.width(maxOf(wide, whole))) {
                cells.forEachIndexed { r, row ->
                    if (r > 0) Box(Modifier.fillMaxWidth().height(1.dp).background(c.border.copy(alpha = if (r == 1) 1f else 0.55f)))
                    Row(Modifier.padding(horizontal = 18.dp, vertical = 10.dp), horizontalArrangement = Arrangement.spacedBy(24.dp)) {
                        row.forEachIndexed { i, cell ->
                            Box(Modifier.width(with(density) { widths[i].toDp() }), contentAlignment = if (numeric[i]) Alignment.TopEnd else Alignment.TopStart) {
                                MdText(cell, if (r == 0) style.copy(color = c.textDim, fontWeight = FontWeight.Medium) else style)
                            }
                        }
                    }
                }
            }
        }
    }
}

/** "240 ₽", "−12%", "$1,200.50", "3.5 GB": a column of these lines up at the right. */
private val NUMBER = Regex("[−+~≈<>-]?\\s*[$€£₽¥]?\\s*\\d[\\d\\s.,]*\\s*(?:[$€£₽¥%°×x]|[A-Za-zА-Яа-я]{1,4}\\.?)?")

/** Long code opens folded; while it is typed a long block is a window on its last lines (as on the phone). */
private const val FOLD_AT = 60
private const val FOLD_KEEP = 36
private const val LIVE_LINES = 18

@Composable
fun CodeBlock(lang: String, code: String, live: Boolean = false, file: String? = null, start: Int = 1) {
    val c = Oc.c
    var copied by remember { mutableStateOf(false) }
    LaunchedEffect(copied) { if (copied) { kotlinx.coroutines.delay(1400); copied = false } }
    val text = code.trimEnd('\n')
    val lines = remember(text) { text.lines() }
    // opened by hand it stays open while it grows
    var opened by remember { mutableStateOf(false) }
    val all = opened || lines.size <= FOLD_AT
    // prose (a prompt, a list) in a code block: no numbers, no colors on "1." and quotes, and it wraps
    val prose = file == null && lang.lowercase() in PROSE
    // a Markdown document (a cheat sheet, a README): shown laid out, the way it will read; copy still gives the source
    // an unlabelled fence holding a whole Markdown page is one too: the models often forget to write "md" on it
    val doc = lang.lowercase() in DOC || (lang.isBlank() && remember(text) { looksLikeMarkdown(text) })
    val window = live && !prose && !doc && lines.size > LIVE_LINES
    val from = if (window) lines.size - LIVE_LINES else 0
    val shown = when { window -> lines.drop(from).joinToString("\n"); all || live -> text; else -> lines.take(FOLD_KEEP).joinToString("\n") }
    val styled = remember(shown, lang, c) { if (prose) AnnotatedString(shown) else highlight(shown, lang, c) }
    val numbers = !prose && lines.size > 1
    Column(Modifier.fillMaxWidth().clip(Oc.round(14.dp)).background(c.codeBg)) {
        Row(Modifier.fillMaxWidth().height(42.dp).padding(start = 16.dp, end = 6.dp), verticalAlignment = Alignment.CenterVertically) {
            if (file != null || lang.isNotBlank()) Txt(file?.substringAfterLast('/') ?: languageName(lang), size = 13.sp, color = c.textDim, weight = FontWeight.Medium, maxLines = 1, raw = true, modifier = Modifier.weight(1f))
            else Txt("Code", size = 13.sp, color = c.textDim, weight = FontWeight.Medium, modifier = Modifier.weight(1f))
            if (live) { if (numbers) Txt("${lines.size} lines", size = 13.sp, color = c.textDim, modifier = Modifier.padding(end = 10.dp)) } else {
                Row(Modifier.hoverTap(Oc.round(6.dp)) { copyText(code); copied = true }.padding(horizontal = 8.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                    // the icon turns into a check in place, without the row jumping
                    androidx.compose.animation.AnimatedContent(copied, label = "copy", transitionSpec = {
                        (androidx.compose.animation.fadeIn(androidx.compose.animation.core.tween(Mo.TAP, easing = Mo.Out)) + androidx.compose.animation.scaleIn(androidx.compose.animation.core.tween(Mo.SMALL, easing = Mo.Out), initialScale = 0.6f)) togetherWith
                            androidx.compose.animation.fadeOut(androidx.compose.animation.core.tween(Mo.TAP, easing = Mo.Out))
                    }) { d -> Icon(if (d) Ic.Check else Ic.Copy, 14.dp, if (d) c.ok else c.textDim) }
                    Spacer(Modifier.width(6.dp))
                    Txt(if (copied) "Copied" else "Copy", size = 12.sp, color = if (copied) c.ok else c.textDim, maxLines = 1)
                }
                // save the snippet as a file, named by its language
                Row(Modifier.hoverTap(Oc.round(6.dp)) { saveCode(code, lang) }.padding(horizontal = 8.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                    Icon(Ic.Download, 14.dp, c.textDim)
                    Spacer(Modifier.width(6.dp))
                    Txt("Save", size = 12.sp, color = c.textDim)
                }
            }
        }
        if (doc) Box(Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 16.dp)) { Markdown(shown) }
        else Row(Modifier.padding(top = 2.dp, bottom = if (all || live) 16.dp else 4.dp).then(if (window) Modifier.fadeTop(c.codeBg) else Modifier)) {
            // numbers stay put while the code scrolls sideways
            if (numbers) Text(
                (from + start..from + start + shown.count { it == '\n' }).joinToString("\n"), modifier = Modifier.padding(start = 14.dp, end = 14.dp),
                style = TextStyle(color = c.textDim.copy(alpha = 0.45f), fontFamily = Oc.mono, fontSize = codeSp(13f), lineHeight = codeLh() * 1.1f, textAlign = androidx.compose.ui.text.style.TextAlign.End), softWrap = false,
            )
            // Settings → Layout → Code: wrap long lines instead of scrolling sideways, and the text size
            val wrap = Graph.prefs.wrapLines || prose
            val side = rememberScrollState()
            Text(
                styled, modifier = Modifier.weight(1f).then(if (wrap) Modifier else Modifier.fadeSides(side, c.codeBg).horizontalScroll(side)).padding(start = if (numbers) 0.dp else 16.dp, end = 16.dp),
                style = TextStyle(color = c.text, fontFamily = Oc.mono, fontSize = codeSp(15f), lineHeight = codeLh() * 1.1f), softWrap = wrap,
            )
        }
        if (!all && !live) ShowAll(lines.size) { opened = true }
    }
}

/** Fences that hold words, not code. */
private val PROSE = setOf("", "text", "txt", "plain", "plaintext", "prompt")

/** Two or more kinds of Markdown marks (a heading, a table, bold, a quote, a list, inline code): a document, not code. */
internal fun looksLikeMarkdown(t: String): Boolean {
    val lines = t.lines()
    val kinds = listOf(
        lines.any { Regex("^#{1,6} \\S").containsMatchIn(it) },
        lines.any { Regex("^\\|?\\s*:?-{3,}:?\\s*\\|").containsMatchIn(it.trim()) },
        Regex("\\*\\*[^*\\n]+\\*\\*").containsMatchIn(t),
        lines.any { it.startsWith("> ") },
        lines.count { Regex("^\\s*([-*] |\\d+\\. )\\S").containsMatchIn(it) } >= 2,
        Regex("`[^`\\n]+`").containsMatchIn(t),
    )
    return kinds.count { it } >= 2
}

/** Fences that hold a Markdown document. */
private val DOC = setOf("md", "markdown", "mdx")

private fun saveCode(code: String, lang: String) {
    val ext = mapOf("kotlin" to "kt", "python" to "py", "javascript" to "js", "typescript" to "ts", "bash" to "sh", "shell" to "sh", "ruby" to "rb", "rust" to "rs", "markdown" to "md", "yaml" to "yml")[lang.lowercase()] ?: lang.lowercase().ifBlank { "txt" }
    val d = java.awt.FileDialog(null as java.awt.Frame?, "Save code", java.awt.FileDialog.SAVE).apply { file = "snippet.$ext"; isVisible = true }
    val name = d.file ?: return
    runCatching { java.io.File(d.directory, name).writeText(code) }
        .onSuccess { app.cl0udly.Graph.hub.toasts.tryEmit("Saved $name") }.onFailure { app.cl0udly.Graph.hub.toasts.tryEmit("Couldn't save the file") }
}

/** Ctrl+C in text and fields goes through [copyText] too, so Wayland apps get it (see there). */
@OptIn(androidx.compose.ui.ExperimentalComposeUiApi::class)
@androidx.compose.runtime.Composable
fun WaylandCopy(content: @androidx.compose.runtime.Composable () -> Unit) {
    val base = androidx.compose.ui.platform.LocalClipboard.current
    if (System.getenv("WAYLAND_DISPLAY") == null) return content()
    val clip = androidx.compose.runtime.remember(base) {
        object : androidx.compose.ui.platform.Clipboard by base {
            override suspend fun setClipEntry(clipEntry: androidx.compose.ui.platform.ClipEntry?) {
                val t = (clipEntry?.nativeClipEntry as? java.awt.datatransfer.Transferable)
                    ?.let { runCatching { it.getTransferData(java.awt.datatransfer.DataFlavor.stringFlavor) as? String }.getOrNull() }
                if (t != null) copyText(t) else base.setClipEntry(clipEntry)
            }
        }
    }
    androidx.compose.runtime.CompositionLocalProvider(androidx.compose.ui.platform.LocalClipboard provides clip, content = content)
}

fun copyText(s: String) {
    runCatching { java.awt.Toolkit.getDefaultToolkit().systemClipboard.setContents(java.awt.datatransfer.StringSelection(s), null) }
    // under Xwayland, Wayland apps get AWT's text as empty utf-8 when it is not ASCII; wl-copy hands it over as is
    if (System.getenv("WAYLAND_DISPLAY") != null) runCatching {
        ProcessBuilder("wl-copy").redirectErrorStream(true).start().outputStream.use { it.write(s.toByteArray()) }
    }
}

/** Code and diff text follows Settings → Layout → Code text size: [base] is its size at "Normal". */
fun codeSp(base: Float) = (base + ((Graph.prefs.codeSize.toIntOrNull() ?: 12) - 12)).sp
fun codeLh() = ((Graph.prefs.codeSize.toIntOrNull() ?: 12) * 21 / 12).sp

/** Right to left when most of the letters are, not only the first one. */
internal fun isRtl(s: String): Boolean {
    var rtl = 0; var ltr = 0
    for (ch in s) {
        when (Character.getDirectionality(ch)) {
            Character.DIRECTIONALITY_RIGHT_TO_LEFT, Character.DIRECTIONALITY_RIGHT_TO_LEFT_ARABIC -> rtl++
            Character.DIRECTIONALITY_LEFT_TO_RIGHT -> ltr++
        }
    }
    return rtl > 0 && rtl >= ltr
}
