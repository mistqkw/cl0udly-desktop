package app.cl0udly.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.cl0udly.Graph
import app.cl0udly.api.Part
import app.cl0udly.api.obj
import app.cl0udly.api.str
import app.cl0udly.ui.kit.Ic
import app.cl0udly.ui.kit.Icon
import app.cl0udly.ui.kit.Txt
import app.cl0udly.ui.kit.hoverTap
import app.cl0udly.ui.theme.Mo
import app.cl0udly.ui.theme.Oc
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.longOrNull

/** How long a step took, in seconds. */
private fun took(p: Part): Double? {
    val t = p.raw.obj("time") ?: p.raw.obj("state")?.obj("time") ?: return null
    val a = (t["start"] as? JsonPrimitive)?.longOrNull ?: return null; val b = (t["end"] as? JsonPrimitive)?.longOrNull ?: return null
    return (b - a) / 1000.0
}

/**
 * One step of the agent's work on a thin line, as on the phone: its icon, plain words for what was done, a chevron;
 * a click opens what is behind it: the command with its output, the file, the change, the thought.
 */
@Composable
internal fun StepRow(p: Part, first: Boolean, last: Boolean, running: Boolean) {
    val c = Oc.c
    val view = Graph.prefs.transcriptView
    val thought = p.type == "reasoning"
    val tool = p.raw.str("tool").orEmpty()
    val st = p.raw.obj("state")
    val status = if (thought) (if (p.raw.obj("time")?.get("end") != null) "completed" else "running") else st?.str("status") ?: "pending"
    val live = running && (status == "running" || status == "pending")
    var open by remember(view) { mutableStateOf(view == "verbose" || view == "thinking" && thought) }
    val rot by animateFloatAsState(if (open) 90f else 0f, tween(Mo.TAP, easing = Mo.Out), label = "row")
    val line = c.border
    Column(
        Modifier.fillMaxWidth().drawBehind {
            val x = 9.dp.toPx(); val mid = 18.dp.toPx(); val gap = 13.dp.toPx(); val w = 1.dp.toPx()
            if (!first) drawLine(line, Offset(x, 0f), Offset(x, mid - gap), w)
            if (!last) drawLine(line, Offset(x, mid + gap), Offset(x, size.height), w)
        }.animateContentSize(tween(Mo.SMALL, easing = Mo.Out)),
    ) {
        Row(Modifier.hoverTap(Oc.round(8.dp)) { open = !open }.height(36.dp).padding(end = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(18.dp), contentAlignment = Alignment.Center) {
                Icon(if (thought) Ic.Cloud else icon(tool), 16.dp, if (status == "error") c.danger else c.textDim)
            }
            Spacer(Modifier.width(12.dp))
            val sec = took(p)?.takeIf { !live && it >= 1 }?.toInt()
            Txt(if (thought) (if (live) "Thinking" else if (sec != null) "Thought for $sec s" else "Thought") else p.title(), size = 14.sp, color = c.text.copy(alpha = 0.85f), maxLines = 1, modifier = Modifier.weight(1f, fill = false))
            if (sec != null && !thought) Txt("$sec s", size = 13.sp, color = c.textDim, modifier = Modifier.padding(start = 10.dp))
            if (live) { Spacer(Modifier.width(8.dp)); Dots() }
            Spacer(Modifier.width(6.dp)); Icon(Ic.ChevronRight, 14.dp, c.textDim, modifier = Modifier.rotate(rot))
        }
        AnimatedVisibility(open, enter = fadeIn(tween(Mo.TAP, easing = Mo.Out)) + expandVertically(tween(Mo.SMALL, easing = Mo.Out)), exit = fadeOut(tween(Mo.TAP, easing = Mo.Out)) + shrinkVertically(tween(Mo.TAP, easing = Mo.Out))) {
            Box(Modifier.fillMaxWidth().padding(start = 30.dp, top = 2.dp, bottom = 10.dp)) {
                val path = st?.obj("input")?.str("filePath"); val ext = path?.substringAfterLast('/')?.substringAfterLast('.', "").orEmpty()
                val diff = st?.obj("metadata")?.str("diff")
                val out = st?.str("output") ?: st?.str("error") ?: ""
                when {
                    thought -> Thoughts(p.text.trim(), live)
                    tool == "todowrite" -> Column(verticalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(8.dp)) {
                        (st?.obj("input")?.get("todos") as? kotlinx.serialization.json.JsonArray).orEmpty().forEach { t ->
                            val o = t as? kotlinx.serialization.json.JsonObject ?: return@forEach
                            val how = o.str("status") ?: "pending"
                            if (how != "cancelled") Row {
                                Box(Modifier.padding(top = 2.dp)) { StepMark(how) }; Spacer(Modifier.width(10.dp))
                                Txt(o.str("content").orEmpty(), size = 14.sp, lineHeight = 20.sp, color = if (how == "completed") c.textDim else c.text, raw = true)
                            }
                        }
                    }
                    tool == "bash" -> CommandView(p, live)
                    status == "error" -> OutputBox(out, bad = true)
                    !diff.isNullOrBlank() && tool != "write" -> DiffView(diff, path)
                    tool == "write" -> CodeBlock(ext, st?.obj("input")?.str("content").orEmpty().take(40_000), file = path)
                    tool == "read" -> remember(p.id, status) { readLines(out.take(40_000)) }?.let { (from, text) -> CodeBlock(ext, text, file = path, start = from) } ?: OutputBox(out)
                    else -> OutputBox(out)
                }
            }
        }
    }
}

private fun icon(tool: String) = when {
    tool == "bash" -> Ic.Terminal
    tool == "read" -> Ic.File
    tool in setOf("edit", "write", "patch", "multiedit", "apply_patch") -> Ic.Edit // i18n-ignore
    tool in setOf("grep", "glob", "list", "codesearch") -> Ic.Search // i18n-ignore
    tool.startsWith("web") -> Ic.Globe
    tool == "todowrite" -> Ic.Check
    tool == "skill" -> Ic.Layers
    tool == "task" -> Ic.Fork
    appTool(tool) != null -> Ic.Sliders
    else -> Ic.Box
}

private val NUMBERED = Regex("""\s*(\d+)[:|] ?(.*)""")

/** What the read tool gave back without the server's wrapping: the number of the first line, and the lines. */
internal fun readLines(out: String): Pair<Int, String>? {
    val rows = out.lineSequence().mapNotNull { NUMBERED.matchEntire(it) }.toList()
    if (rows.isEmpty()) return null
    return (rows[0].groupValues[1].toIntOrNull() ?: 1) to rows.joinToString("\n") { it.groupValues[2] }
}

/** A thought: while it goes on, a small window on its last lines; afterwards the beginning, and the rest on a click. */
@Composable
private fun Thoughts(text: String, live: Boolean) {
    val c = Oc.c
    if (live) {
        val v = rememberScrollState()
        LaunchedEffect(v.maxValue) { v.animateScrollTo(v.maxValue, tween(Mo.SMALL, easing = Mo.Out)) }
        Box(Modifier.fillMaxWidth().heightIn(max = 132.dp).then(if (v.maxValue in 1 until Int.MAX_VALUE) Modifier.fadeTop(c.bg) else Modifier).verticalScroll(v, enabled = false)) {
            Txt(text, size = 14.sp, color = c.textDim, lineHeight = 22.sp, raw = true)
        }
        return
    }
    var all by remember { mutableStateOf(false) }
    var more by remember { mutableStateOf(false) }
    Column(Modifier.fillMaxWidth()) {
        SelectionContainer {
            Text(text, style = TextStyle(color = c.textDim, fontSize = 14.sp, lineHeight = 22.sp, fontFamily = Oc.body), maxLines = if (all) Int.MAX_VALUE else 10, overflow = TextOverflow.Ellipsis, onTextLayout = { if (it.hasVisualOverflow) more = true })
        }
        if (more) Txt(if (all) "Show less" else "Show all", size = 14.sp, color = c.text, modifier = Modifier.padding(top = 4.dp).hoverTap(Oc.round(8.dp)) { all = !all }.padding(vertical = 4.dp))
    }
}

/** A command as in a terminal, in one block: the command in its colours, what it printed under it, and why it failed. */
@Composable
private fun CommandView(p: Part, live: Boolean) {
    val c = Oc.c
    val st = p.raw.obj("state")
    val command = st?.obj("input")?.str("command").orEmpty()
    val out = (st?.obj("metadata")?.str("output") ?: st?.str("output") ?: st?.str("error")).orEmpty().trimEnd().takeUnless { it == "(no output)" }.orEmpty() // i18n-ignore
    val exit = st?.obj("metadata")?.str("exit")?.toIntOrNull()
    Column(Modifier.fillMaxWidth().clip(Oc.round(14.dp)).background(c.codeBg)) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp)) {
            Text("$", style = TextStyle(color = c.textDim, fontFamily = Oc.mono, fontSize = 13.sp, lineHeight = 20.sp))
            Spacer(Modifier.width(10.dp))
            SelectionContainer { Text(remember(command, c) { highlight(command.take(4000), "bash", c) }, style = TextStyle(color = c.text, fontFamily = Oc.mono, fontSize = 13.sp, lineHeight = 20.sp)) }
        }
        if (out.isNotEmpty()) {
            Box(Modifier.fillMaxWidth().height(1.dp).background(c.border.copy(alpha = 0.6f)))
            OutputBox(out, live = live, inset = false)
        }
        if (exit != null && exit != 0) Txt("Exit code $exit", size = 13.sp, color = c.danger, modifier = Modifier.padding(start = 16.dp, end = 16.dp, bottom = 12.dp))
    }
}

/** What a tool printed: scrolls on its own; while the command runs it stays on the last lines. [inset] false: inside the command's block. */
@Composable
private fun OutputBox(text: String, live: Boolean = false, bad: Boolean = false, inset: Boolean = true) {
    val c = Oc.c
    val v = rememberScrollState(); val side = rememberScrollState()
    val shown = remember(text) { text.trim('\n').let { if (it.length > 20_000) it.take(20_000) + "\n…" else it } }
    LaunchedEffect(v.maxValue, live) { if (live && v.maxValue < Int.MAX_VALUE) v.animateScrollTo(v.maxValue) }
    Box(
        Modifier.fillMaxWidth().then(if (inset) Modifier.clip(Oc.round(14.dp)).background(c.codeBg) else Modifier).heightIn(max = 300.dp).fadeSides(side, c.codeBg)
            .verticalScroll(v).horizontalScroll(side).padding(horizontal = 16.dp, vertical = 12.dp),
    ) {
        if (shown.isNotEmpty()) SelectionContainer { Text(shown, style = TextStyle(color = if (bad) c.danger else c.textDim, fontFamily = Oc.mono, fontSize = 13.sp, lineHeight = 19.sp), softWrap = false) }
        else Txt("Nothing printed", size = 13.sp, color = c.textDim)
    }
}
