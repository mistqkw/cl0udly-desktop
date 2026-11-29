package app.cl0udly.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.cl0udly.Graph
import app.cl0udly.data.AgentSettings
import app.cl0udly.ui.kit.Pop
import app.cl0udly.ui.kit.PopDivider
import app.cl0udly.ui.kit.PopItem
import app.cl0udly.ui.kit.Side
import app.cl0udly.ui.kit.Txt
import app.cl0udly.ui.kit.hoverTap
import app.cl0udly.ui.theme.Oc
import kotlinx.coroutines.launch

private val PERMS = listOf("" to "Mode", "allow" to "Allow", "ask" to "Ask", "deny" to "Never")

/** One agent's model, instructions, temperature and permissions, as on the phone; [name] null creates one. */
@Composable
fun AgentEditDialog(name: String?, onDone: () -> Unit) {
    val c = Oc.c
    var title by remember { mutableStateOf(name.orEmpty()) }
    var description by remember { mutableStateOf("") }
    var model by remember { mutableStateOf("") }
    var prompt by remember { mutableStateOf("") }
    var temperature by remember { mutableStateOf("") }
    var edit by remember { mutableStateOf("") }
    var bash by remember { mutableStateOf("") }
    var web by remember { mutableStateOf("") }
    var picking by remember { mutableStateOf(false) }
    var busy by remember { mutableStateOf(false) }
    LaunchedEffect(name) {
        if (name == null) return@LaunchedEffect
        val a = AgentSettings.read(name)
        description = a.description; model = a.model; prompt = a.prompt; temperature = a.temperature; edit = a.edit; bash = a.bash; web = a.webfetch
    }
    val box = Modifier.fillMaxWidth().clip(Oc.round(10.dp)).border(1.dp, c.border, Oc.round(10.dp)).padding(12.dp)
    androidx.compose.ui.window.Dialog(onDismissRequest = onDone) {
        Column(
            Modifier.width(560.dp).heightIn(max = 700.dp).clip(Oc.round(16.dp)).background(c.surface).border(1.dp, c.border, Oc.round(16.dp))
                .verticalScroll(rememberScrollState()).padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Txt(if (name == null) "New agent" else name.replaceFirstChar { it.uppercase() }, size = 18.sp, weight = FontWeight.SemiBold, family = Oc.heading)
            if (name == null) Field(title, { title = it }, "Name, e.g. reviewer", box, size = 14)
            Field(description, { description = it }, "What it's for (shown in the agent list)", box, size = 14)
            Row(verticalAlignment = Alignment.CenterVertically) {
                Txt("Model", size = 14.sp, modifier = Modifier.width(140.dp))
                Box {
                    val label = model.takeIf { it.contains('/') }?.let { k -> Graph.hub.picks.firstOrNull { it.key == k }?.label ?: k.substringAfter('/') } ?: "The one picked in the chat"
                    Txt(label, Modifier.hoverTap(Oc.round(8.dp)) { picking = true }.padding(horizontal = 10.dp, vertical = 6.dp), size = 14.sp, color = c.link)
                    Pop(picking, { picking = false }, Side.Below, width = 320.dp) {
                        PopItem("The one picked in the chat", checked = model.isBlank()) { model = ""; picking = false }
                        PopDivider()
                        Graph.hub.picks.filter { it.key !in Graph.prefs.hiddenModelSet }.forEach { m ->
                            PopItem(m.label, sub = m.provider.name, checked = model == m.key) { model = m.key; picking = false }
                        }
                    }
                }
            }
            Txt("Instructions", size = 13.sp, color = c.textDim)
            Field(prompt, { prompt = it }, "How it should work, added to OpenCode's own prompt", box.heightIn(min = 90.dp), size = 14, singleLine = false)
            Field(temperature, { temperature = it.filter { ch -> ch.isDigit() || ch == '.' }.take(4) }, "Temperature 0–2 (empty: the model's default)", box, size = 14)
            Txt("May do without asking (Mode follows the chat's permission mode)", size = 13.sp, color = c.textDim)
            Row(verticalAlignment = Alignment.CenterVertically) { Txt("Edit files", size = 14.sp, modifier = Modifier.width(140.dp)); Segmented(PERMS, edit) { edit = it } }
            Row(verticalAlignment = Alignment.CenterVertically) { Txt("Run commands", size = 14.sp, modifier = Modifier.width(140.dp)); Segmented(PERMS, bash) { bash = it } }
            Row(verticalAlignment = Alignment.CenterVertically) { Txt("Open web pages", size = 14.sp, modifier = Modifier.width(140.dp)); Segmented(PERMS, web) { web = it } }
            val slug = AgentSettings.slug(title)
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End)) {
                Button("Cancel", primary = false) { onDone() }
                Button(if (busy) "Saving…" else "Save", primary = slug.isNotBlank()) {
                    if (busy || slug.isBlank()) return@Button
                    busy = true
                    Graph.scope.launch {
                        runCatching { AgentSettings.save(AgentSettings.Agent(slug, description, model, prompt, temperature, edit, bash, web), new = name == null) }
                            .onSuccess { Graph.hub.toasts.tryEmit("Agent $slug saved"); onDone() }
                            .onFailure { Graph.hub.toasts.tryEmit(it.message ?: "Couldn't save the agent") }
                        busy = false
                    }
                }
            }
        }
    }
}
