package app.cl0udly.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.isShiftPressed
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.cl0udly.data.ChatMessage
import app.cl0udly.data.I18n
import app.cl0udly.data.Search
import app.cl0udly.ui.kit.Ic
import app.cl0udly.ui.kit.Icon
import app.cl0udly.ui.kit.IconButton
import app.cl0udly.ui.kit.Txt
import app.cl0udly.ui.theme.Oc
import app.cl0udly.api.str

/** Search inside the open chat (Ctrl+F). The newest place comes first, since the end is what you are looking at. */
object ChatFind {
    /** The words, or null while closed. */
    var q by mutableStateOf<String?>(null)
        private set
    /** Which place is shown, counted from the end, so that a reply that goes on doesn't move it. */
    var back by mutableIntStateOf(0)
        private set
    /** Grows with every Ctrl+F: the field takes the keyboard again. */
    var asked by mutableIntStateOf(0)
        private set

    fun open() { if (q == null) { q = ""; back = 0 }; asked++ }
    fun close() { q = null; back = 0 }
    fun type(t: String) { q = t; back = 0 }
    fun step(d: Int, total: Int) { if (total > 0) back = (back - d).mod(total) }
}

/** One place the words were found: its message, and how far down the message's text it is (0 the top, 1 the end). */
class Found(val messageId: String, val at: Float)

/** Every place in [texts] (message id to its text, oldest first) where [q] stands, not minding case and ё. */
fun findIn(texts: List<Pair<String, String>>, q: String, limit: Int = 500): List<Found> {
    val needle = Search.fold(q.trim())
    if (needle.length < 2) return emptyList()
    val out = ArrayList<Found>()
    for ((id, text) in texts.asReversed()) {
        val t = Search.fold(text)
        var i = t.lastIndexOf(needle)
        while (i >= 0) {
            out += Found(id, i.toFloat() / t.length)
            if (out.size >= limit) return out.asReversed()
            i = if (i == 0) -1 else t.lastIndexOf(needle, i - 1)
        }
    }
    return out.asReversed()
}

internal fun findable(m: ChatMessage): String = m.parts.filter { it.type == "text" && it.raw.str("synthetic") != "true" }.joinToString("\n") { it.text }

/** The bar itself: the words, which of the places this is, two arrows. Enter goes to the one before, Shift+Enter after. */
@Composable
fun FindBar(total: Int, modifier: Modifier = Modifier) {
    val c = Oc.c
    val q = ChatFind.q ?: return
    val focus = remember { FocusRequester() }
    LaunchedEffect(ChatFind.asked) { runCatching { focus.requestFocus() } }
    Row(
        modifier.width(380.dp).height(44.dp).clip(CircleShape).background(c.surface).border(1.dp, c.border, CircleShape).padding(start = 16.dp, end = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(Ic.Search, 15.dp, c.textDim)
        Spacer(Modifier.width(10.dp))
        androidx.compose.foundation.layout.Box(Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
            if (q.isEmpty()) Txt("Find in chat", size = 14.sp, color = c.textDim, maxLines = 1)
            BasicTextField(
                q, { ChatFind.type(it) }, singleLine = true, cursorBrush = SolidColor(c.text),
                textStyle = TextStyle(color = c.text, fontSize = 14.sp, fontFamily = Oc.body),
                modifier = Modifier.fillMaxWidth().focusRequester(focus).onPreviewKeyEvent { e ->
                    when {
                        e.type != KeyEventType.KeyDown -> false
                        e.key == Key.Enter || e.key == Key.NumPadEnter -> { ChatFind.step(if (e.isShiftPressed) 1 else -1, total); true }
                        e.key == Key.Escape -> { ChatFind.close(); true }
                        else -> false
                    }
                },
            )
        }
        if (q.trim().length >= 2) Txt(if (total == 0) I18n.t("Nothing") else "${total - ChatFind.back} / $total", Modifier.padding(horizontal = 6.dp), size = 13.sp, color = c.textDim, maxLines = 1)
        val tint = if (total > 0) c.text else c.textDim.copy(alpha = 0.5f)
        IconButton(Ic.Chevron, { ChatFind.step(-1, total) }, Modifier.rotate(180f), size = 30.dp, tint = tint)
        IconButton(Ic.Chevron, { ChatFind.step(1, total) }, size = 30.dp, tint = tint)
        IconButton(Ic.Close, { ChatFind.close() }, size = 30.dp, icon = 14.dp)
    }
}
