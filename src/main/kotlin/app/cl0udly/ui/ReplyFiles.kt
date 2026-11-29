package app.cl0udly.ui

import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.padding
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
import app.cl0udly.api.Part
import app.cl0udly.api.obj
import app.cl0udly.api.str
import app.cl0udly.ui.kit.Ic
import app.cl0udly.ui.kit.Icon
import app.cl0udly.ui.kit.Pop
import app.cl0udly.ui.kit.PopItem
import app.cl0udly.ui.kit.Side
import app.cl0udly.ui.kit.Txt
import app.cl0udly.ui.kit.hoverTap
import app.cl0udly.ui.theme.Oc
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonPrimitive

/** Files the agent wrote or changed in these parts, full paths, in the order it touched them (as on the phone). */
fun changedFiles(parts: List<Part>): List<String> {
    val out = LinkedHashSet<String>()
    parts.forEach { p ->
        when (p.type) {
            "patch" -> (p.raw["files"] as? JsonArray)?.forEach { f -> (f as? JsonPrimitive)?.content?.let { out += it } }
            "tool" -> {
                val st = p.raw.obj("state")
                if (p.raw.str("tool") in setOf("edit", "write", "patch", "multiedit", "apply_patch") && st?.str("status") == "completed")
                    st.obj("input")?.let { i -> (i.str("filePath") ?: i.str("path"))?.takeIf { it.isNotBlank() } }?.let { out += it }
            }
        }
    }
    return out.toList()
}

/** "Files · 3" under a reply (Settings → Layout): a list of what it changed, each opening in the file viewer. */
@Composable
fun ReplyFilesButton(files: List<String>) {
    val c = Oc.c
    var open by remember { mutableStateOf(false) }
    Box {
        Row(
            Modifier.clip(Oc.pill).border(1.dp, c.border, Oc.pill).hoverTap(Oc.pill, open) { open = true }.padding(horizontal = 12.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(Ic.File, 14.dp, c.textDim); Spacer(Modifier.width(7.dp))
            Txt("Files", size = 13.sp); Txt(" · ${files.size}", size = 13.sp, color = c.textDim, raw = true)
        }
        Pop(open, { open = false }, Side.Below, minWidth = 300.dp) { FileItems(files) { open = false } }
    }
}

/** One row per file, the folder under its name; a click opens it in the app. */
@Composable
fun FileItems(files: List<String>, close: () -> Unit) {
    if (files.isEmpty()) PopItem("Nothing changed yet", enabled = false)
    files.forEach { f -> PopItem(f.substringAfterLast('/'), iconFor(f), sub = f.substringBeforeLast('/', "").takeLast(60)) { close(); FileView.open(f) } }
}
