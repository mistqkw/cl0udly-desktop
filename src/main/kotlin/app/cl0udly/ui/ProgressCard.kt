package app.cl0udly.ui

import app.cl0udly.ui.theme.Mo

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.cl0udly.data.Todo
import app.cl0udly.ui.kit.Ic
import app.cl0udly.ui.kit.Icon
import app.cl0udly.ui.kit.Txt
import app.cl0udly.ui.kit.hoverTap
import app.cl0udly.ui.theme.Oc

/**
 * The agent's plan over the input while it works, as on the phone: one line with the step in hand and "2/4", and on
 * a click every step. It follows OpenCode's todo list live; a finished plan goes when the agent is done.
 */
@Composable
fun ProgressCard(todos: List<Todo>, working: Boolean, sessionId: String, fresh: Boolean) {
    val c = Oc.c
    val steps = todos.filter { it.status != "cancelled" }
    val done = steps.count { it.status == "completed" }
    // a finished plan stays while it belongs to the last reply
    // the cross puts this plan away; a new plan (other steps) shows again
    val key = "plan:$sessionId:" + steps.joinToString("\n") { it.content }.hashCode()
    // a finished one has nothing more to say once the agent is done: it stays among the steps of the reply
    val show = steps.size >= 2 && (done < steps.size || working && fresh) && !Dismissed.has(key)
    // one line with the step in hand, as on the phone; a click opens the whole plan
    var userOpen by remember(sessionId) { mutableStateOf<Boolean?>(null) }
    val open = userOpen == true
    AnimatedVisibility(show, enter = fadeIn(tween(Mo.SMALL, easing = Mo.Out)) + expandVertically(tween(Mo.SMALL, easing = Mo.Out)), exit = fadeOut(tween(Mo.TAP, easing = Mo.Out)) + shrinkVertically(tween(Mo.SMALL, easing = Mo.Out))) {
        val current = steps.firstOrNull { it.status == "in_progress" } ?: steps.firstOrNull { it.status == "pending" }
        val turn by animateFloatAsState(if (open) 0f else -90f, tween(Mo.SMALL, easing = Mo.Out), label = "progressChevron")
        val shape = Oc.round(14.dp)
        Column(
            // the page's own colour with a hairline, as on the phone: the reply under it must not show through
            Modifier.padding(bottom = 8.dp).fillMaxWidth().clip(shape)
                .background(c.bg).border(1.dp, c.border, shape).animateContentSize(tween(Mo.SMALL, easing = Mo.Out)),
        ) {
            Row(
                Modifier.fillMaxWidth().hoverTap(shape) { userOpen = !open }.padding(start = 14.dp, end = 4.dp, top = 4.dp, bottom = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                ProgressRing(done, steps.size)
                Spacer(Modifier.width(10.dp))
                if (current != null && !open) Txt(current.content, Modifier.weight(1f), size = 14.sp, maxLines = 1, raw = true)
                else Txt("Progress", Modifier.weight(1f), size = 14.sp, weight = FontWeight.Medium)
                Txt("$done/${steps.size}", Modifier.padding(start = 10.dp, end = 8.dp), size = 14.sp, color = c.textDim, raw = true)
                Icon(Ic.Chevron, 16.dp, c.textDim, Modifier.rotate(turn))
                if (open) Box(Modifier.size(32.dp).hoverTap(Oc.round(16.dp)) { Dismissed.add(key) }, contentAlignment = Alignment.Center) { Icon(Ic.Close, 14.dp, c.textDim) }
                else Spacer(Modifier.size(10.dp, 32.dp))
            }
            if (open) Column(Modifier.padding(start = 14.dp, end = 14.dp, bottom = 10.dp, top = 2.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                steps.forEach { t ->
                    Row(verticalAlignment = Alignment.Top) {
                        Box(Modifier.padding(top = 1.dp)) { StepMark(t.status) }
                        Spacer(Modifier.width(10.dp))
                        // the agent's own words, never translated; a done step is struck through
                        Text(
                            t.content, Modifier.weight(1f), fontSize = 14.sp, lineHeight = 19.sp, maxLines = 2, overflow = TextOverflow.Ellipsis,
                            fontFamily = Oc.body,
                            color = when (t.status) { "completed" -> c.textDim; "in_progress" -> c.text; else -> c.text.copy(alpha = 0.82f) },
                            fontWeight = if (t.status == "in_progress") FontWeight.Medium else null,
                            textDecoration = if (t.status == "completed") TextDecoration.LineThrough else null,
                        )
                    }
                }
            }
        }
    }
}

/** The plan in the chat while the agent works: done steps checked and dim, the cloud at the one in hand, the rest waiting. */
@Composable
internal fun PlanList(todos: List<Todo>, work: app.cl0udly.ui.kit.Work, modifier: Modifier = Modifier) {
    val c = Oc.c
    Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        todos.filter { it.status != "cancelled" }.forEach { t ->
            val now = t.status == "in_progress"
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(32.dp, 24.dp), contentAlignment = Alignment.CenterStart) {
                    if (now && Oc.look.clouds) app.cl0udly.ui.cloud.CloudWorkGlyph(work, 24.dp)
                    else if (now) StepMark(t.status)
                    else if (t.status == "completed") Icon(Ic.Check, 16.dp, c.textDim)
                }
                Spacer(Modifier.width(12.dp))
                Txt(t.content, Modifier.weight(1f), size = 15.sp, maxLines = 2, raw = true, color = if (now) c.text else c.textDim, weight = if (now) FontWeight.SemiBold else null)
            }
        }
    }
}

@Composable
private fun ProgressRing(done: Int, total: Int) {
    val c = Oc.c
    val part by animateFloatAsState(if (total == 0) 0f else done.toFloat() / total, tween(Mo.SCREEN, easing = Mo.Out), label = "progressRing")
    Box(Modifier.size(16.dp).drawBehind {
        val sw = 2.dp.toPx(); val inset = sw / 2
        val tl = androidx.compose.ui.geometry.Offset(inset, inset)
        val sz = androidx.compose.ui.geometry.Size(size.width - sw, size.height - sw)
        drawArc(c.text.copy(alpha = 0.16f), 0f, 360f, false, tl, sz, style = Stroke(sw))
        if (part > 0f) drawArc(c.text, -90f, 360f * part, false, tl, sz, style = Stroke(sw, cap = androidx.compose.ui.graphics.StrokeCap.Round))
    })
}

@Composable
internal fun StepMark(status: String) {
    val c = Oc.c
    when (status) {
        // ink only: a done step is a filled dot with a check cut out of it
        "completed" -> Box(Modifier.size(16.dp).clip(CircleShape).background(c.text.copy(alpha = 0.78f)), contentAlignment = Alignment.Center) { Icon(Ic.Check, 11.dp, c.bg) }
        "in_progress" -> Box(Modifier.size(16.dp).clip(CircleShape).border(1.5.dp, c.text, CircleShape).drawBehind {
            drawArc(c.text, -90f, 180f, true, androidx.compose.ui.geometry.Offset(4.dp.toPx(), 4.dp.toPx()),
                androidx.compose.ui.geometry.Size(size.width - 8.dp.toPx(), size.height - 8.dp.toPx()))
        })
        else -> Box(Modifier.size(16.dp).clip(CircleShape).border(1.5.dp, c.textDim.copy(alpha = 0.6f), CircleShape))
    }
}

/** What the user closed over the input, per chat, so it doesn't come back with the next frame. */
object Dismissed {
    val keys = androidx.compose.runtime.mutableStateMapOf<String, Boolean>()
    fun has(k: String) = keys[k] == true
    fun add(k: String) { keys[k] = true }
}
