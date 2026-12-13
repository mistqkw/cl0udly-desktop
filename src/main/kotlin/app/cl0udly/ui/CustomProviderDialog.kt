package app.cl0udly.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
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
import app.cl0udly.data.CustomProviders
import app.cl0udly.data.CustomProviders.Kind
import app.cl0udly.ui.kit.Ic
import app.cl0udly.ui.kit.Icon
import app.cl0udly.ui.kit.Txt
import app.cl0udly.ui.kit.hoverTap
import app.cl0udly.ui.theme.Oc
import kotlinx.coroutines.launch

/** Pollinations models that are cheap and call tools, ticked first when the list comes back. */
private val POLLINATIONS_PICKS = listOf("openai/gpt-5.4-nano", "deepseek/deepseek-v4.1-flash-1017", "tencent/hy4-flash", "minimax/minimax-m3.1-flash")

/** Your own server (issue #8) or Pollinations with a key, as on the phone. [pollinations] fixes the address. */
@Composable
fun CustomProviderDialog(pollinations: Boolean, onDone: () -> Unit) {
    val c = Oc.c
    var kind by remember { mutableStateOf(Kind.OpenAI) }
    var name by remember { mutableStateOf(if (pollinations) "Pollinations" else "") } // i18n-ignore
    var url by remember { mutableStateOf("") }
    var key by remember { mutableStateOf("") }
    var manual by remember { mutableStateOf("") }
    var filter by remember { mutableStateOf("") }
    val found = remember { mutableStateListOf<CustomProviders.Model>() }
    val picked = remember { mutableStateListOf<String>() }
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var looked by remember { mutableStateOf(false) }
    val base = if (pollinations) CustomProviders.POLLINATIONS_BASE else CustomProviders.normalize(kind, url)
    val box = Modifier.fillMaxWidth().clip(Oc.round(10.dp)).border(1.dp, c.border, Oc.round(10.dp)).padding(12.dp)
    androidx.compose.ui.window.Dialog(onDismissRequest = onDone) {
        Column(
            Modifier.width(520.dp).heightIn(max = 680.dp).clip(Oc.round(16.dp)).background(c.surface).border(1.dp, c.border, Oc.round(16.dp))
                .verticalScroll(rememberScrollState()).padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Txt(if (pollinations) "Pollinations key" else "Your own server", size = 18.sp, weight = FontWeight.SemiBold, family = Oc.heading)
            if (pollinations) {
                Txt("Without a key Pollinations now takes only short prompts, shorter than OpenCode's own. With a key from enter.pollinations.ai it works again; requests are paid from your Pollinations balance.", size = 14.sp, color = c.textDim, lineHeight = 20.sp)
                Txt("Get a key", Modifier.hoverTap(Oc.round(6.dp)) { Nav.openUrl("https://enter.pollinations.ai/keys") }.padding(4.dp), size = 14.sp, color = c.link)
            } else {
                Segmented(Kind.entries.map { it.name to it.title.substringBefore('-') }, kind.name) { kind = Kind.valueOf(it); looked = false; found.clear() }
                Txt(kind.hint, size = 13.sp, color = c.textDim)
                Field(name, { name = it }, "Name, e.g. Home server", box, size = 14)
                Field(url, { url = it; looked = false }, if (kind == Kind.Ollama) "localhost:11434" else "https://my-server.example/v1", box, size = 14)
            }
            Field(key, { key = it; looked = false }, if (pollinations) "sk_…" else "API key (leave empty if none)", box, size = 14, mask = true)
            Button(if (busy) "Asking the server…" else "Find models", primary = false) {
                if (busy || (pollinations && key.isBlank()) || (!pollinations && url.isBlank())) return@Button
                busy = true; error = null
                Graph.scope.launch {
                    runCatching { CustomProviders.fetchModels(kind, base, key.trim()) }
                        .onSuccess { list ->
                            found.clear(); found.addAll(list); picked.clear()
                            // nothing ticked by itself (as on the phone): a server lists every model, also ones the key
                            // can't use, and hundreds at once made the provider fail to save. A short list is ticked whole.
                            val wanted = if (pollinations) list.filter { it.id in POLLINATIONS_PICKS }.ifEmpty { list.take(4) } else if (list.size <= 8) list else emptyList()
                            picked.addAll(wanted.map { it.id })
                            if (list.isEmpty()) error = "The server didn't list its models. Type a model name below."
                        }
                        .onFailure { error = it.message ?: "Couldn't reach $base" }
                    looked = true; busy = false
                }
            }
            if (found.isNotEmpty()) {
                Txt("Show in the model menu: tick the ones your key can use (${picked.size} of ${found.size})", size = 13.sp, color = c.textDim)
                if (found.size > 8) Field(filter, { filter = it }, "Search models", box, size = 14)
                found.filter { filter.isBlank() || it.id.contains(filter.trim(), true) || it.name.contains(filter.trim(), true) }.forEach { m ->
                    val on = m.id in picked
                    Row(Modifier.fillMaxWidth().hoverTap(Oc.round(8.dp)) { if (on) picked.remove(m.id) else picked.add(m.id) }.padding(horizontal = 6.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                        Icon(if (on) Ic.Check else Ic.Plus, 15.dp, if (on) c.accent else c.textDim)
                        Spacer(Modifier.width(10.dp))
                        Txt(m.name, size = 14.sp, maxLines = 1, raw = true)
                    }
                }
            }
            // your own model ids, always: the server's list may lack the one you need (or not list any)
            if (looked || pollinations) {
                Txt("Your own model IDs, separated by commas", size = 13.sp, color = c.textDim)
                Field(manual, { manual = it }, "e.g. llama3.1:8b, gpt-4.1-mini", box, size = 14)
            }
            error?.let { Txt(it, size = 13.sp, color = c.danger) }
            val typed = manual.split(',', '\n').map { it.trim() }.filter { it.isNotEmpty() && found.none { f -> f.id == it } }
            val models = found.filter { it.id in picked } + typed.distinct().map { CustomProviders.Model(it, it) }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End)) {
                Button("Cancel", primary = false) { onDone() }
                Button("Save") {
                    if (busy || models.isEmpty()) return@Button
                    busy = true
                    val id = if (pollinations) CustomProviders.POLLINATIONS_KEY_ID else CustomProviders.slug(name.ifBlank { base.substringAfter("://").substringBefore('/') })
                    Graph.scope.launch {
                        runCatching { CustomProviders.save(id, name.ifBlank { id }, kind, base, key.trim(), models, priced = pollinations) }
                            .onSuccess { Graph.hub.toasts.tryEmit("${name.ifBlank { id }} added: ${models.size} models in the model menu"); onDone() }
                            .onFailure { error = app.cl0udly.data.I18n.t("Couldn't save the provider") + ": " + (it.message ?: it.javaClass.simpleName) }
                        busy = false
                    }
                }
            }
        }
    }
}
