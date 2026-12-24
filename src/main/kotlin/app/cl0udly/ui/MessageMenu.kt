package app.cl0udly.ui

import androidx.compose.foundation.ContextMenuState
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.background
import androidx.compose.foundation.text.TextContextMenu
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.cl0udly.Graph
import app.cl0udly.data.ChatMessage
import app.cl0udly.ui.kit.Ic
import app.cl0udly.ui.kit.Pop
import app.cl0udly.ui.kit.PopDivider
import app.cl0udly.ui.kit.PopItem
import app.cl0udly.ui.kit.Side
import app.cl0udly.ui.kit.Txt
import app.cl0udly.ui.kit.hoverTap
import app.cl0udly.ui.theme.Oc
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull

/** The message under the last right click, and what is selected in the chat (for Ctrl+Shift+L). */
object MessageMenu {
    var target by mutableStateOf<ChatMessage?>(null)
    internal var selection: (() -> String)? = null

    /** Ctrl+Shift+L: the selected text goes above the input as a quote. */
    fun attachSelection(): Boolean {
        val s = selection?.invoke()?.trim().orEmpty()
        if (s.isEmpty()) return false
        Draft.quote(s); return true
    }
}

/** The message as it was written (markdown), without the text the app adds on its own. */
fun messageMarkdown(m: ChatMessage): String =
    m.parts.filter { it.type == "text" && (it.raw["synthetic"] as? JsonPrimitive)?.contentOrNull != "true" }.joinToString("\n\n") { it.text }.trim()

/** The same text the way it reads on screen: no #, **, `, links shown as their words. */
fun messagePlain(m: ChatMessage): String = messageMarkdown(m).lineSequence().joinToString("\n") { line ->
    line.replace(Regex("^#{1,6}\\s+"), "").replace(Regex("^```.*$"), "")
        .replace(Regex("!?\\[([^]]*)]\\([^)]*\\)"), "$1")
        .replace(Regex("(\\*\\*|__|~~|`)"), "")
}.replace(Regex("\n{3,}"), "\n\n").trim()

/** Chapters you pinned in a chat: a line over the message and a list to jump between them. */
object Chapters {
    class Chapter(val messageId: String, val title: String)
    private val cache = mutableStateMapOf<String, List<Chapter>>()

    fun of(sessionId: String): List<Chapter> = cache.getOrPut(sessionId) {
        Graph.prefs.chapters(sessionId).lines().mapNotNull { l -> l.split('\t', limit = 2).takeIf { it.size == 2 }?.let { Chapter(it[0], it[1]) } }
    }
    fun title(sessionId: String, messageId: String) = of(sessionId).firstOrNull { it.messageId == messageId }?.title

    fun pin(sessionId: String, messageId: String, title: String) = save(sessionId, of(sessionId).filter { it.messageId != messageId } + Chapter(messageId, title))
    fun unpin(sessionId: String, messageId: String) = save(sessionId, of(sessionId).filter { it.messageId != messageId })

    private fun save(sessionId: String, list: List<Chapter>) {
        cache[sessionId] = list
        Graph.prefs.setChapters(sessionId, list.joinToString("\n") { it.messageId + "\t" + it.title })
    }

    /** A chapter's name: the start of the selection, else the first line of the message. */
    fun titleFrom(text: String): String {
        val t = text.lineSequence().map { it.trim().trimStart('#', '>', '-', '*', ' ') }.firstOrNull { it.isNotBlank() }.orEmpty()
        return if (t.length > 48) t.take(47).trimEnd() + "…" else t.ifBlank { "Chapter" }
    }
}

/**
 * Only hands the chat what is selected: Compose's own right click over a selection does not reach
 * this menu in 1.12, so the chat opens [ChatMenu] itself and asks [MessageMenu.selection] for the text.
 */
@OptIn(ExperimentalFoundationApi::class)
object SelectionTap : TextContextMenu {
    @Composable
    override fun Area(textManager: TextContextMenu.TextManager, state: ContextMenuState, content: @Composable () -> Unit) {
        SideEffect { MessageMenu.selection = { textManager.selectedText.text } }
        // the chat's own menu is the one that shows
        if (state.status != ContextMenuState.Status.Closed) SideEffect { state.status = ContextMenuState.Status.Closed }
        content()
    }
}

/**
 * Right click in the chat, as in Claude desktop: copy the selection or the whole message (plain or
 * markdown), attach the selection to your next message, pin a chapter, fork the chat from here.
 * [rewind] goes back from a message: (message, true) to edit your own, (message, false) to undo from a reply.
 */
@Composable
fun ChatMenu(sessionId: String, messages: List<ChatMessage>, at: IntOffset?, close: () -> Unit, rewind: (ChatMessage, Boolean) -> Unit) {
    Pop(at != null, close, Side.AtPointer, at, width = 360.dp) {
        val sel = remember { MessageMenu.selection?.invoke().orEmpty() }
        val m = MessageMenu.target
        if (sel.isNotBlank()) PopItem("Copy", hint = "Ctrl+C") { copyText(sel); close() }
        if (m != null) PopItem("Copy message") { copyText(messagePlain(m)); close() }
        if (sel.isNotBlank()) PopItem("Attach selection as context", hint = "Ctrl+Shift+L") { Draft.quote(sel.trim()); close() }
        if (m != null) {
            PopDivider()
            // the last reply can be asked again, also at the model's deepest thinking level
            if (!m.info.isUser && m.info.id == messages.lastOrNull()?.info?.id) {
                PopItem("Retry") { Graph.hub.retryLast(sessionId); close() }
                Graph.hub.deeperEffort()?.let { e -> PopItem("Retry with deeper thinking") { Graph.hub.retryLast(sessionId, e); close() } }
            }
            if (m.info.isUser) PopItem("Edit message", sub = "The chat goes back to it") { rewind(m, true); close() }
            // needed once in a while: one step further in, as on the phone
            PopItem("More", submenu = { _ ->
                PopItem("Copy message as Markdown") { copyText(messageMarkdown(m)); close() }
                if (Chapters.title(sessionId, m.info.id) != null) PopItem("Remove chapter") { Chapters.unpin(sessionId, m.info.id); close() }
                else PopItem("Pin as chapter") { Chapters.pin(sessionId, m.info.id, Chapters.titleFrom(sel.ifBlank { messagePlain(m) })); close() }
                if (!m.info.isUser && Graph.prefs.remoteUrl.isBlank()) PopItem("Undo from here", sub = "Its messages go, the files come back") { rewind(m, false); close() }
                PopItem("Fork from here", sub = "Starts a new chat, keeps this one") {
                    // the copy keeps everything up to and including this message
                    val next = messages.getOrNull(messages.indexOfFirst { it.info.id == m.info.id } + 1)
                    Graph.hub.fork(sessionId, next?.info?.id); close()
                }
            })
        }
        if (sel.isBlank() && m == null) PopItem("Nothing to copy here", enabled = false) {}
    }
}

/** The line over a message that starts a chapter; a click on × removes it. */
@Composable
fun ChapterLine(sessionId: String, messageId: String) {
    val title = Chapters.title(sessionId, messageId) ?: return
    val c = Oc.c
    Row(Modifier.fillMaxWidth().padding(top = 18.dp, bottom = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.width(18.dp).height(1.dp).background(c.border))
        Spacer(Modifier.width(10.dp))
        Txt(title, size = 13.sp, color = c.textDim, maxLines = 1, raw = true)
        Spacer(Modifier.width(10.dp))
        Box(Modifier.weight(1f).height(1.dp).background(c.border))
        Spacer(Modifier.width(6.dp))
        Box(Modifier.hoverTap(Oc.round(6.dp)) { Chapters.unpin(sessionId, messageId) }.padding(4.dp)) {
            app.cl0udly.ui.kit.Icon(Ic.Close, 11.dp, c.textDim)
        }
    }
}

/** Top right of the chat when it has chapters: the list, a click scrolls to one. */
@Composable
fun ChaptersButton(sessionId: String, messages: List<ChatMessage>, modifier: Modifier, jump: (Int) -> Unit) {
    val list = Chapters.of(sessionId).filter { ch -> messages.any { it.info.id == ch.messageId } }
    if (list.isEmpty()) return
    val c = Oc.c
    var open by remember { mutableStateOf(false) }
    Box(modifier) {
        Row(
            Modifier.hoverTap(Oc.round(8.dp), open) { open = true }.padding(horizontal = 10.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            app.cl0udly.ui.kit.Icon(Ic.Menu, 15.dp, c.textDim)
            Spacer(Modifier.width(6.dp))
            Txt("${list.size} chapters", size = 13.sp, color = c.textDim)
        }
        Pop(open, { open = false }, Side.Below, width = 280.dp) {
            list.forEach { ch ->
                PopItem(ch.title) { open = false; jump(messages.indexOfFirst { it.info.id == ch.messageId }) }
            }
        }
    }
}
