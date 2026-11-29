package app.cl0udly.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.cl0udly.Graph
import app.cl0udly.data.ChatKind
import app.cl0udly.data.Reflect
import app.cl0udly.ui.kit.Pop
import app.cl0udly.ui.kit.PopItem
import app.cl0udly.ui.kit.Side
import app.cl0udly.ui.kit.Txt
import app.cl0udly.ui.theme.Oc
import kotlinx.coroutines.launch

private val WEEKDAYS = mapOf(1 to "Sunday", 2 to "Monday", 3 to "Tuesday", 4 to "Wednesday", 5 to "Thursday", 6 to "Friday", 7 to "Saturday")
private val PERIODS = listOf("week" to "Past week", "month" to "Past month", "year" to "Past year")

/** Reflect: your time with cl0udly over a week, a month or a year, from the chat list (as on the phone). */
@Composable
fun ReflectScreen() {
    val c = Oc.c
    val prefs = Graph.prefs
    val hub = Graph.hub
    val scope = rememberCoroutineScope()
    val period = prefs.reflectPeriod
    val all = hub.sessions + hub.archived
    val s = remember(all.size, all.maxOfOrNull { it.time.updated }, period) { Reflect.of(all, period) }
    var pick by remember { mutableStateOf(false) }
    var asking by remember { mutableStateOf(false) }
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        Column(Modifier.widthIn(max = 760.dp).fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = 32.dp, vertical = 28.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Txt("Reflect", size = 28.sp, family = Oc.heading, modifier = Modifier.weight(1f))
                Box {
                    Button(PERIODS.first { it.first == period }.second, primary = false) { pick = true }
                    Pop(pick, { pick = false }, Side.Below, minWidth = 200.dp) {
                        PERIODS.forEach { (k, l) -> PopItem(l, checked = k == period) { prefs.reflectPeriod = k; pick = false } }
                    }
                }
            }
            if (s.total == 0) {
                Txt("No chats in this time yet. Come back after a few.", size = 16.sp, color = c.textDim, modifier = Modifier.padding(top = 24.dp))
                return@Column
            }
            Label("Your time with cl0udly")
            Row(horizontalArrangement = Arrangement.spacedBy(24.dp)) {
                Stat(s.topWeekday?.let { WEEKDAYS[it] } ?: "—", "Most active day", Modifier.weight(1f))
                Stat(s.peakHour?.let { "%02d:00".format(it) } ?: "—", "Peak hour", Modifier.weight(1f))
                Stat("${s.total}", "Chats", Modifier.weight(1f))
            }
            Spacer(Modifier.height(18.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(24.dp)) {
                Stat("${s.activeDays} / ${s.days}", "Days with cl0udly", Modifier.weight(1f))
                Stat("${s.longestStreak}", "Longest streak", Modifier.weight(1f))
                Spacer(Modifier.weight(1f))
            }
            Label("Chats per day")
            Chart(s.perDay, Modifier.fillMaxWidth().height(140.dp))
            Row(Modifier.padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(40.dp)) {
                if (s.kinds.isNotEmpty()) Column(Modifier.weight(1f)) {
                    Label("What about")
                    val max = s.kinds.maxOf { it.second }.coerceAtLeast(1)
                    s.kinds.forEach { (k, n) -> Bar(kindLabel(k), n, n.toFloat() / max) }
                }
                if (s.projects.isNotEmpty()) Column(Modifier.weight(1f)) {
                    Label("Folders")
                    val max = s.projects.maxOf { it.second }.coerceAtLeast(1)
                    s.projects.forEach { (name, n) -> Bar(name, n, n.toFloat() / max) }
                }
            }
            Spacer(Modifier.height(28.dp))
            Txt("cl0udly can put this into words: it starts a chat with these numbers and your chat names.", size = 14.sp, color = c.textDim)
            Spacer(Modifier.height(12.dp))
            Button(if (asking) "Starting…" else "Write my summary") {
                if (asking) return@Button
                asking = true
                scope.launch {
                    hub.startAndSend(app.cl0udly.data.CHAT_DIR, Reflect.prompt(s, period))?.let { Nav.go(Screen.Chat(it)) }
                    asking = false
                }
            }
        }
    }
}

private fun kindLabel(k: ChatKind) = when (k) {
    ChatKind.Code -> "Code"; ChatKind.Task -> "Tasks"; ChatKind.Research -> "Research"; ChatKind.Writing -> "Writing"; ChatKind.Talk -> "Talk"
}

@Composable
private fun Label(text: String) = Txt(text, size = 14.sp, color = Oc.c.textDim, family = Oc.label, modifier = Modifier.padding(top = 26.dp, bottom = 12.dp))

@Composable
private fun Stat(value: String, label: String, modifier: Modifier) {
    Column(modifier) {
        Txt(value, size = 20.sp, weight = FontWeight.Medium, maxLines = 1)
        Txt(label, size = 13.sp, color = Oc.c.textDim, maxLines = 2)
    }
}

@Composable
private fun Bar(label: String, n: Int, k: Float) {
    val c = Oc.c
    Column(Modifier.padding(bottom = 10.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Txt(label, size = 15.sp, maxLines = 1, raw = true, modifier = Modifier.weight(1f))
            Txt("$n", size = 14.sp, color = c.textDim)
        }
        Spacer(Modifier.height(6.dp))
        Box(Modifier.fillMaxWidth().height(2.dp).background(c.border)) {
            Box(Modifier.fillMaxWidth(k.coerceIn(0.02f, 1f)).height(2.dp).background(c.text))
        }
    }
}

/** A plain line over the days (a year is drawn by weeks), with the baseline; no fill, no glow. */
@Composable
private fun Chart(perDay: IntArray, modifier: Modifier) {
    val c = Oc.c
    val pts = if (perDay.size > 60) perDay.toList().chunked(7).map { it.sum() } else perDay.toList()
    Canvas(modifier) {
        val max = (pts.maxOrNull() ?: 0).coerceAtLeast(1)
        val step = if (pts.size > 1) size.width / (pts.size - 1) else size.width
        drawLine(c.border, Offset(0f, size.height), Offset(size.width, size.height), 1.dp.toPx())
        val path = Path()
        pts.forEachIndexed { i, v ->
            val x = i * step; val y = size.height - size.height * v / max
            if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
        }
        drawPath(path, c.text, style = Stroke(1.5.dp.toPx()))
    }
}
