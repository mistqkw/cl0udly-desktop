package app.cl0udly.ui

import almost.ears.Ears
import almost.ears.Packs
import almost.ears.Words
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import app.cl0udly.Graph
import app.cl0udly.data.Voice
import app.cl0udly.ui.kit.Ic
import app.cl0udly.ui.kit.Icon
import app.cl0udly.ui.kit.IconButton
import app.cl0udly.ui.kit.Pop
import app.cl0udly.ui.kit.PopItem
import app.cl0udly.ui.kit.Txt
import app.cl0udly.ui.kit.hoverTap
import app.cl0udly.ui.theme.Mo
import app.cl0udly.ui.theme.Oc

@Composable
private fun Sheet(title: String, width: Int, onDismiss: () -> Unit, content: @Composable () -> Unit) {
    val c = Oc.c
    Dialog(onDismissRequest = onDismiss) {
        Column(Modifier.width(width.dp).clip(Oc.round(16.dp)).background(c.surface).border(1.dp, c.border, Oc.round(16.dp)).padding(24.dp)) {
            Txt(title, size = 20.sp, weight = FontWeight.SemiBold, family = Oc.heading)
            Spacer(Modifier.height(10.dp))
            content()
        }
    }
}

/** The first click on the mic: the language file dictation needs, and how big it is. */
@Composable
fun VoiceOfferHost() {
    if (!Voice.offer) return
    val c = Oc.c
    val pack = remember(Voice.code()) { Voice.best() }
    val busy = Voice.getting
    Sheet("Dictation right on your computer", 440, { if (busy != null) Voice.stopGetting(); Voice.offer = false }) {
        if (pack == null) {
            Txt("tinyasr doesn't know this language yet. Choose another one in Settings, General, Dictation.", size = 14.sp, color = c.textDim, lineHeight = 21.sp)
            Spacer(Modifier.height(18.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) { Button("Close", primary = false) { Voice.offer = false } }
            return@Sheet
        }
        Txt("Your speech becomes text on the computer itself. It is never sent anywhere and works without the internet.", size = 14.sp, color = c.textDim, lineHeight = 21.sp)
        Spacer(Modifier.height(12.dp))
        Txt(Packs.title(pack), size = 14.sp, raw = true)
        Spacer(Modifier.height(18.dp))
        if (busy != null) {
            val p by animateFloatAsState(Voice.progress, tween(Mo.MEDIUM, easing = Mo.Out), label = "voiceGet")
            Canvas(Modifier.fillMaxWidth().height(6.dp)) {
                drawRoundRect(c.surfaceHigh, size = size, cornerRadius = CornerRadius(size.height / 2))
                drawRoundRect(c.text, size = Size(size.width * p.coerceAtLeast(0.02f), size.height), cornerRadius = CornerRadius(size.height / 2))
            }
            Spacer(Modifier.height(14.dp))
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End)) {
            Button(if (busy != null) "Stop" else "Not now", primary = false) { if (busy != null) Voice.stopGetting(); Voice.offer = false }
            if (busy == null) Button("Download, ${pack.mb} MB") { Voice.get(pack) { ok -> if (ok) Voice.offer = false } }
        }
    }
}

/** Settings, General: the language of the speech, its file, the dictionary, and whisper.cpp for those who have it. */
@Composable
internal fun DictationGroup() {
    val prefs = Graph.prefs
    val c = Oc.c
    var words by remember { mutableStateOf(false) }
    val changed = Voice.changed
    val own = Ears.available
    Group("Dictation") {
        if (own && remember { Voice.whisper }) SettingRow("What recognizes speech", "tinyasr writes while you speak. whisper.cpp is slower and answers when you stop.") {
            Segmented(listOf("" to "tinyasr", "whisper" to "whisper.cpp"), prefs.voiceEngine) { prefs.voiceEngine = it }
        }
        SettingRow("Language", "Your voice isn't sent anywhere, and it works offline") {
            var open by remember { mutableStateOf(false) }
            fun title(l: String) = if (l == "auto" || l.isBlank()) "Auto" else Packs.title(l)
            Box {
                Row(Modifier.clip(Oc.round(8.dp)).border(1.dp, c.border, Oc.round(8.dp)).hoverTap(Oc.round(8.dp)) { open = true }.padding(horizontal = 12.dp, vertical = 7.dp), verticalAlignment = Alignment.CenterVertically) {
                    Txt(title(prefs.voiceLang), size = 14.sp)
                    Spacer(Modifier.width(6.dp)); Icon(Ic.Chevron, 14.dp, c.textDim)
                }
                Pop(open, { open = false }, width = 240.dp) {
                    PopItem("Auto", sub = "Follows the computer's language", checked = prefs.voiceLang == "auto") { prefs.voiceLang = "auto"; open = false }
                    remember { Packs.codes.map { it to Packs.title(it) }.sortedBy { it.second } }.forEach { (id, name) ->
                        PopItem(name, checked = prefs.voiceLang == id) { prefs.voiceLang = id; open = false }
                    }
                }
            }
        }
        if (own) remember(changed) { Voice.packs.installed() }.forEach { p ->
            SettingRow(Packs.title(p), "Downloaded, ${Voice.packs.file(p).length() / 1_000_000} MB") { IconButton(Ic.Trash, { Voice.remove(p) }, tint = c.textDim) }
        }
        if (own && remember(changed, prefs.voiceLang) { Voice.here() } == null) SettingRow("This language isn't downloaded yet") { Button("Download", primary = false) { Voice.offer = true } }
        SettingRow("Dictionary", "Names and terms, written the way you want", last = true) { Button("Open", primary = false) { words = true } }
    }
    if (words) DictionaryDialog { words = false }
}

/** "heard = written": a click on a line takes it into the fields, the same button saves it. */
@Composable
fun DictionaryDialog(onDismiss: () -> Unit) {
    val c = Oc.c
    var lines by remember { mutableStateOf(Words.lines(Voice.dictionary)) }
    var heard by remember { mutableStateOf("") }
    var write by remember { mutableStateOf("") }
    var editing by remember { mutableStateOf<Int?>(null) }
    fun save(l: List<Pair<String, String>>) { lines = l; Voice.dictionary = Words.text(l) }
    Sheet("Dictionary", 520, onDismiss) {
        Txt("How a word sounds and how to write it. Several ways go through a comma, a star at the end takes any ending.", size = 14.sp, color = c.textDim, lineHeight = 21.sp)
        Spacer(Modifier.height(12.dp))
        LazyColumn(Modifier.fillMaxWidth().heightIn(max = 300.dp)) {
            itemsIndexed(lines) { i, (h, w) ->
                Row(Modifier.fillMaxWidth().clip(Oc.round(8.dp)).hoverTap(Oc.round(8.dp), selected = editing == i) { editing = i; heard = h; write = w }.padding(start = 10.dp, top = 5.dp, bottom = 5.dp), verticalAlignment = Alignment.CenterVertically) {
                    Txt(w, Modifier.width(140.dp), size = 15.sp, maxLines = 1, raw = true)
                    Txt(h, Modifier.weight(1f), size = 14.sp, color = c.textDim, maxLines = 1, raw = true)
                    IconButton(Ic.Close, { save(lines.filterIndexed { k, _ -> k != i }); editing = null }, tint = c.textDim)
                }
            }
        }
        Spacer(Modifier.height(14.dp))
        val box = Modifier.clip(Oc.round(10.dp)).border(1.dp, c.border, Oc.round(10.dp)).padding(11.dp)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Field(heard, { heard = it }, "How it sounds", Modifier.weight(1f).then(box), size = 14)
            Field(write, { write = it }, "How to write it", Modifier.weight(1f).then(box), size = 14)
        }
        Spacer(Modifier.height(16.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End)) {
            Button("Close", primary = false, onClick = onDismiss)
            Button(if (editing == null) "Add" else "Save") {
                if (heard.isBlank() || write.isBlank()) return@Button
                val pair = heard.trim() to write.trim()
                val at = editing
                save(if (at == null) listOf(pair) + lines else lines.mapIndexed { k, l -> if (k == at) pair else l })
                heard = ""; write = ""; editing = null
            }
        }
    }
}
