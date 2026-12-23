package app.cl0udly.ui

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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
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
import app.cl0udly.api.Part
import app.cl0udly.api.obj
import app.cl0udly.api.str
import app.cl0udly.data.AppBridge
import app.cl0udly.data.AppControl
import app.cl0udly.data.I18n
import app.cl0udly.ui.kit.Ic
import app.cl0udly.ui.kit.Icon
import app.cl0udly.ui.kit.Pop
import app.cl0udly.ui.kit.PopItem
import app.cl0udly.ui.kit.Txt
import app.cl0udly.ui.kit.hoverTap
import app.cl0udly.ui.theme.Mo
import app.cl0udly.ui.theme.Oc
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.longOrNull

/** Which of [AppControl]'s tools a call is, whoever's server ran it: this computer's ("cl0udly_…") or a phone's ("phone_…"). */
fun appTool(name: String?): String? = name?.substringAfter('_', "")?.takeIf { it in AppControl.TOOLS && (name.startsWith("${AppBridge.NAME}_") || name.startsWith("phone_")) }

/** A call that shows as a settings row in the chat (reading the list is an ordinary step). */
fun isAppRow(p: Part) = p.type == "tool" && appTool(p.raw.str("tool")).let { it == AppControl.CHANGE || it == AppControl.SHOW }

/**
 * What the agent changed or showed in the app, as rows of the real settings: the name, the way to it and a live
 * switch, so the change is seen, understood and undone in one place. A click on the name opens the section itself.
 * Calls in a row share one card; the same setting twice stays once. The phone has the same card.
 */
@Composable
fun AppSettingsCard(parts: List<Part>) {
    val rows = parts.mapNotNull { p -> p.raw.obj("state")?.obj("input")?.let { i -> (i.str("setting") ?: i.str("what"))?.takeIf { it.isNotBlank() } }?.let { it to p } }
        .associate { (key, p) -> (AppControl.setting(key)?.id ?: AppControl.place(key) ?: key) to p }
    // a name the app doesn't know: the agent got the list back and tries again, there is nothing to show
    val known = rows.filter { (key, p) -> AppControl.setting(key) != null || AppControl.place(key) != null || !p.here() }.toList()
    if (known.isEmpty()) return
    val c = Oc.c
    val shape = androidx.compose.foundation.shape.RoundedCornerShape(16.dp)
    Column(Modifier.padding(top = 4.dp, bottom = 8.dp).widthIn(max = 640.dp).fillMaxWidth().clip(shape).background(c.surface).border(1.dp, c.border, shape)) {
        known.forEachIndexed { i, (key, p) ->
            if (i > 0) Box(Modifier.fillMaxWidth().height(1.dp).background(c.border))
            androidx.compose.runtime.key(key) { AppRow(key, p) }
        }
    }
}

/** The call ran against this very app: its switch is live. One from a phone's chat only tells what was set there. */
private fun Part.here() = raw.str("tool").orEmpty().startsWith("${AppBridge.NAME}_") && Graph.prefs.remoteUrl.isBlank()

@Composable
private fun AppRow(key: String, p: Part) {
    val c = Oc.c
    val state = p.raw.obj("state")
    val status = state?.str("status")
    val said = state?.str("output") ?: state?.str("error") ?: ""
    val s = AppControl.setting(key)
    val place = s?.place ?: AppControl.place(key)
    val here = p.here()
    val asked = state?.obj("input")?.str("value")?.let { v -> if (s != null) AppControl.value(s, v) else v }
    val waits = here && s != null && asked != null && (status == "running" || status == "pending") && s.careful(asked) != null
    val refused = "didn't agree" in said // i18n-ignore
    val sec = SECTIONS.firstOrNull { it.id == place }

    // a change made just now is seen happening: the switch starts from where it was and goes over
    val before = remember(p.id) {
        val end = (state?.obj("time")?.get("end") as? JsonPrimitive)?.longOrNull ?: 0
        if (s != null && System.currentTimeMillis() - end < 4_000 && s.options == null && said.startsWith("Done")) if (s.get() == "on") "off" else "on" else null // i18n-ignore
    }
    var arrived by remember(p.id) { mutableStateOf(before == null || !Mo.enabled) }
    LaunchedEffect(p.id) { if (!arrived) { kotlinx.coroutines.delay(280); arrived = true } }

    Row(Modifier.fillMaxWidth().heightIn(min = 60.dp).padding(start = 6.dp, end = 16.dp), verticalAlignment = Alignment.CenterVertically) {
        Row(
            Modifier.weight(1f).then(if (here && place != null) Modifier.hoverTap(Oc.round(10.dp)) { Nav.settings = place } else Modifier).padding(horizontal = 10.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(sec?.ic ?: Ic.Settings, 18.dp, c.text)
            Spacer(Modifier.width(14.dp))
            Column(Modifier.weight(1f)) {
                Txt(s?.title ?: sec?.title ?: key, size = 15.sp, weight = FontWeight.Medium)
                val under = when {
                    waits -> I18n.t("Waiting for your OK")
                    refused -> I18n.t("Left as it was")
                    !here -> I18n.t("On the phone")
                    else -> AppControl.path(place!!)
                }
                Txt(under, size = 13.sp, color = c.textDim, raw = true, modifier = Modifier.padding(top = 2.dp))
            }
        }
        Spacer(Modifier.width(12.dp))
        when {
            !here -> asked?.let { Txt(s?.label(it) ?: it, size = 14.sp, color = c.textDim) }
            s == null -> Button("Open", primary = false) { Nav.settings = place }
            s.options == null -> Toggle((if (arrived) s.get() else before) == "on") { s.set(if (it) "on" else "off") }
            s.options.size <= 3 && s.options.sumOf { I18n.t(it.second).length } <= 30 -> Segmented(s.values, s.get()) { s.set(it) }
            else -> Choice(s)
        }
    }
}

/** The value in use on a button; the rest of them drop down under it. */
@Composable
private fun Choice(s: AppControl.Setting) {
    val c = Oc.c
    var open by remember { mutableStateOf(false) }
    Box {
        Row(Modifier.clip(Oc.round(8.dp)).border(1.dp, c.border, Oc.round(8.dp)).hoverTap(Oc.round(8.dp)) { open = true }.padding(horizontal = 12.dp, vertical = 7.dp), verticalAlignment = Alignment.CenterVertically) {
            Txt(s.label(s.get()), size = 14.sp)
            Spacer(Modifier.width(6.dp)); Icon(Ic.Chevron, 14.dp, c.textDim)
        }
        Pop(open, { open = false }, width = 220.dp) { s.values.forEach { (v, label) -> PopItem(label, checked = v == s.get()) { s.set(v); open = false } } }
    }
}

/** A change of the app's guard the agent was asked for: the user's own yes, on the screen. Closing it is a no. */
@Composable
fun AppAskHost() {
    val a = AppBridge.asking.collectAsState().value ?: return
    val c = Oc.c
    androidx.compose.ui.window.Dialog(onDismissRequest = { a.answer.complete(false) }) {
        Column(Modifier.width(440.dp).clip(Oc.round(20.dp)).background(c.surface).border(1.dp, c.border, Oc.round(20.dp)).padding(24.dp)) {
            Txt(a.what, size = 18.sp, weight = FontWeight.SemiBold, family = Oc.heading)
            Spacer(Modifier.height(10.dp))
            Txt(a.detail, size = 15.sp, color = c.textDim, lineHeight = 22.sp, raw = true)
            Spacer(Modifier.height(20.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End)) {
                Button("No", primary = false) { a.answer.complete(false) }
                Button("Change") { a.answer.complete(true) }
            }
        }
    }
}
