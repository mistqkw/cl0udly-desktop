package app.cl0udly.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.cl0udly.data.Paths
import app.cl0udly.data.ScheduledTask
import app.cl0udly.data.Scheduler
import app.cl0udly.ui.kit.Txt
import app.cl0udly.ui.kit.hoverTap
import app.cl0udly.ui.theme.Oc

/** Settings → Scheduled, as on the phone: a prompt sent at a time, once, daily or weekly. */
@Composable
internal fun ScheduledPage() {
    val c = Oc.c
    val fmt = remember { java.text.SimpleDateFormat("EEE HH:mm", java.util.Locale.getDefault()) }
    Head("Scheduled", "A prompt sent at a set time, in a new chat: \"check the repo and tell me what failed\", \"summarize today's news\". It runs while cl0udly is open, in the tray too.")
    Group("Tasks") {
        if (Scheduler.tasks.isEmpty()) SettingRow("No tasks yet", last = true) { }
        Scheduler.tasks.forEachIndexed { i, t ->
            val sub = "%02d:%02d, ".format(t.hour, t.minute) + app.cl0udly.data.I18n.t(when (t.repeat) { "daily" -> "every day"; "weekly" -> "every week"; else -> "once" }) + (if (t.repeat == "weekly" && t.day in 1..7) ", " + Scheduler.dayName(t.day, false) else "") + (if (t.enabled && t.nextAt > 0) ", " + app.cl0udly.data.I18n.t("next") + " " + fmt.format(java.util.Date(t.nextAt)) else if (!t.enabled) ", " + app.cl0udly.data.I18n.t("off") else "")
            SettingRow(t.title, sub, last = i == Scheduler.tasks.lastIndex) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    Toggle(t.enabled) { Scheduler.upsert(t.copy(enabled = it)) }
                    Button("Delete", primary = false) { Scheduler.remove(t.id) }
                }
            }
        }
    }
    var title by remember { mutableStateOf("") }
    var prompt by remember { mutableStateOf("") }
    var time by remember { mutableStateOf("09:00") }
    var repeat by remember { mutableStateOf("daily") }
    var dir by remember { mutableStateOf("") }
    var day by remember { mutableStateOf(Scheduler.dayOf(System.currentTimeMillis())) }
    val box = Modifier.fillMaxWidth().clip(Oc.round(8.dp)).border(1.dp, c.border, Oc.round(8.dp)).padding(10.dp)
    Group("New task") {
        Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Field(title, { title = it }, "Name, e.g. Morning check", box, size = 14)
            Field(prompt, { prompt = it }, "What to ask", box.heightIn(min = 70.dp), size = 14, singleLine = false)
            Field(dir, { dir = it }, "Folder (empty: plain chats, ${Paths.chats.absolutePath})", box, size = 14)
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                Field(time, { time = it.filter { ch -> ch.isDigit() || ch == ':' }.take(5) }, "09:00", Modifier.width(90.dp).clip(Oc.round(8.dp)).border(1.dp, c.border, Oc.round(8.dp)).padding(10.dp), size = 14)
                Segmented(listOf("once" to "Once", "daily" to "Daily", "weekly" to "Weekly"), repeat) { repeat = it }
            }
            androidx.compose.animation.AnimatedVisibility(repeat == "weekly") {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Scheduler.weekDays().forEach { d ->
                        val sel = d == day
                        androidx.compose.foundation.layout.Box(
                            Modifier.size(38.dp).clip(androidx.compose.foundation.shape.CircleShape).background(if (sel) c.text else androidx.compose.ui.graphics.Color.Transparent)
                                .border(1.dp, if (sel) c.text else c.border, androidx.compose.foundation.shape.CircleShape).hoverTap(androidx.compose.foundation.shape.CircleShape) { day = d },
                            contentAlignment = Alignment.Center,
                        ) { Txt(Scheduler.dayName(d, true), size = 13.sp, color = if (sel) c.bg else c.text) }
                    }
                }
            }
            val hm = time.split(':').mapNotNull { it.toIntOrNull() }
            val ok = title.isNotBlank() && prompt.isNotBlank() && hm.size == 2 && hm[0] in 0..23 && hm[1] in 0..59
            Button("Add", primary = ok) {
                if (!ok) return@Button
                Scheduler.upsert(ScheduledTask(System.currentTimeMillis().toString(36), title.trim(), prompt.trim(), dir.trim(), hm[0], hm[1], repeat, day = if (repeat == "weekly") day else 0))
                title = ""; prompt = ""
            }
            if (!ok && time.isNotBlank() && hm.size != 2) Txt("Time as HH:MM", size = 12.sp, color = c.warn)
        }
    }
}
