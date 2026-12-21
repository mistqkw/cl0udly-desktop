package app.cl0udly.ui

import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.cl0udly.Graph
import app.cl0udly.data.Integrations
import app.cl0udly.ui.kit.Txt
import app.cl0udly.ui.theme.Oc

/** Settings → Integrations (issue #7), as on the phone: bots and bridges started and stopped here. */
@Composable
internal fun IntegrationsPage() {
    val c = Oc.c
    var list by remember { mutableStateOf(emptyList<Integrations.Integration>()) }
    LaunchedEffect(Unit) { Integrations.installSkill(); list = Integrations.all() }
    Head("Integrations", "Bots and bridges: a Telegram or Discord bot that answers with your agent, a webhook, anything. Their chats show in the chat list with the history. Ask cl0udly to \"make a Telegram bot integration\" and it appears here.")
    if (list.isEmpty()) app.cl0udly.ui.cloud.CloudEmpty("No integrations yet", "Ask cl0udly in a chat to make one.")
    if (list.isEmpty()) Group { SettingRow("Where they live", "${Integrations.root.absolutePath}", last = true) { Button("Refresh", primary = false) { list = Integrations.all() } } }
    list.forEach { i ->
        key(i.id) {
            val values = remember(i.id) { mutableStateMapOf<String, String>().apply { putAll(Integrations.values(i)) } }
            var log by remember(i.id) { mutableStateOf(Integrations.log(i)) }
            val on = Integrations.isRunning(i.id)
            LaunchedEffect(on) { while (on) { kotlinx.coroutines.delay(1500); log = Integrations.log(i) } }
            Group(i.name) {
                Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    if (i.description.isNotBlank()) Txt(i.description, size = 14.sp, color = c.textDim)
                    Txt("Runs: " + i.command, size = 12.sp, color = c.textDim, family = Oc.mono, raw = true)
                    i.settings.forEach { s ->
                        Row(verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                            Txt(s.label, size = 14.sp, modifier = Modifier.width(160.dp))
                            Field(values[s.key].orEmpty(), { values[s.key] = it }, s.key, Modifier.weight(1f).clip(Oc.round(8.dp)).border(1.dp, c.border, Oc.round(8.dp)).padding(10.dp), size = 14, mask = s.secret)
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        if (on) {
                            Button("Save and restart") {
                                Integrations.saveValues(i, values.toMap())
                                runCatching { Integrations.restart(i) }.onFailure { Graph.hub.toasts.tryEmit(it.message ?: "Couldn't start it") }
                            }
                            Button("Stop", primary = false) { Integrations.stop(i.id) }
                        }
                        else Button("Save and start") {
                            Integrations.saveValues(i, values.toMap())
                            runCatching { Integrations.start(i) }.onFailure { Graph.hub.toasts.tryEmit(it.message ?: "Couldn't start it") }
                        }
                    }
                    if (log.isNotBlank()) Txt(log.takeLast(2000), Modifier.fillMaxWidth(), size = 12.sp, color = c.textDim, family = Oc.mono, raw = true)
                }
            }
        }
    }
}
