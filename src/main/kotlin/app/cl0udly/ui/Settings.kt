package app.cl0udly.ui

import app.cl0udly.ui.theme.Mo

import app.cl0udly.ui.kit.Pop
import app.cl0udly.ui.kit.PopItem
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInParent
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.cl0udly.Graph
import app.cl0udly.api.AllProvider
import app.cl0udly.runtime.RuntimeController
import app.cl0udly.runtime.RuntimeState
import app.cl0udly.ui.cloud.CloudBackdrop
import app.cl0udly.ui.cloud.PixelCloud
import app.cl0udly.ui.kit.Ic
import app.cl0udly.ui.kit.Icon
import app.cl0udly.ui.cloud.drawGamePreview
import app.cl0udly.ui.kit.IconButton
import app.cl0udly.ui.kit.tap
import app.cl0udly.ui.kit.Txt
import app.cl0udly.ui.kit.hoverTap
import app.cl0udly.ui.theme.Look
import app.cl0udly.ui.theme.Looks
import app.cl0udly.ui.theme.Oc
import kotlinx.coroutines.launch

/** A section of the settings window; [group] null keeps it off the list, found by search or opened from another page. */
internal class Sec(val id: String, val ic: Ic, val title: String, val words: String, val group: String? = null)

// Like Claude: three groups and 14 rows; the rest opens from inside a page, or from search
internal val SECTIONS = listOf(
    Sec("account", Ic.User, "Account", "sign in login photo avatar picture opencode key", "Account"), // i18n-ignore
    Sec("usage", Ic.Gauge, "Usage", "limits spending cost tokens 5 hours week month go", "Account"), // i18n-ignore
    Sec("general", Ic.Settings, "General", "name profile about you language", "App"), // i18n-ignore
    Sec("memory", Ic.Bulb, "Memory", "remember notes forget facts", "App"), // i18n-ignore
    Sec("instructions", Ic.Edit, "Your cl0udly", "instructions agents.md memory rules prompt", "App"), // i18n-ignore
    Sec("capabilities", Ic.Layers, "Capabilities", "skills commands mcp connectors tools agents new agent temperature prompt profiles", "App"), // i18n-ignore
    Sec("scheduled", Ic.Bell, "Scheduled", "schedule cron timer daily weekly morning task automation", "App"), // i18n-ignore
    Sec("mega", Ic.Globe, "Mega search", "mega search beta web sites internet research planet limits", "App"), // i18n-ignore
    Sec("models", Ic.Box, "Models", "providers api key connect models hide show own server custom ollama vllm lm studio llama local pollinations", "App"), // i18n-ignore
    Sec("code", Ic.Code, "Code", "transcript permissions auto browser links terminal shell remote control phone", "App"), // i18n-ignore
    Sec("server", Ic.Server, "Server", "opencode serve address remote another computer log restart", "App"), // i18n-ignore
    Sec("desktop", Ic.Expand, "Desktop app", "startup autostart keep awake sleep storage data quick entry", "App"), // i18n-ignore
    Sec("appearance", Ic.Palette, "Appearance", "look theme dark light color text size width motion animation font amoled black accent reply line spacing density compact background wallpaper picture quick replies phrases share export import", "Appearance"), // i18n-ignore
    Sec("about", Ic.Info, "About", "version license fonts", "cl0udly"), // i18n-ignore
    Sec("helpers", Ic.Fork, "Orchestra", "helpers players conductor team оркестр дирижёр subagents other models parallel tokens brief check verify style"), // i18n-ignore
    Sec("layout", Ic.Sidebar, "Layout", "tabs groups group by day state folder plus menu files under reply folder branch hold mic dictate wrap diff signs code size reflect"), // i18n-ignore
    Sec("integrations", Ic.Share, "Integrations", "bots telegram discord bridge webhook integration"), // i18n-ignore
    Sec("notifications", Ic.Bell, "Notifications", "notify desktop done permission errors"), // i18n-ignore
    Sec("shortcuts", Ic.Key, "Shortcuts", "keyboard hotkeys keys"), // i18n-ignore
    Sec("mascot", Ic.Cloud, "Mini game", "mascot cloud pet eyes sleepy seasons chess games"), // i18n-ignore
)

/** Claude desktop's settings window: search and sections on the left, the section on the right. */
@Composable
fun SettingsDialog() {
    val section = Nav.settings
    // the last section stays on while the window fades out
    val last = remember { mutableStateOf<String?>(null) }
    if (section != null) last.value = section
    Scrim(section != null, { Nav.settings = null }) {
        val s = last.value ?: return@Scrim
        val c = Oc.c
        var q by remember { mutableStateOf("") }
        Row(
            Modifier.widthIn(max = 1120.dp).fillMaxWidth(0.9f).fillMaxHeight(0.88f).clip(Oc.round(16.dp)).background(c.bg)
                .border(1.dp, c.border, Oc.round(16.dp)),
        ) {
            Column(Modifier.width(250.dp).fillMaxHeight().background(c.sidebar).padding(12.dp)) {
                Row(Modifier.fillMaxWidth().height(38.dp).clip(Oc.round(10.dp)).background(c.surface).padding(horizontal = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                    Icon(Ic.Search, 15.dp, c.textDim)
                    Spacer(Modifier.width(8.dp))
                    Field(q, { q = it }, "Search settings", Modifier.weight(1f), size = 14)
                }
                Spacer(Modifier.height(10.dp))
                val words = q.trim().split(Regex("\\s+")).filter { it.isNotEmpty() }
                val shown = SECTIONS.filter { sec -> (sec.group != null || words.isNotEmpty()) && words.all { w -> sec.title.contains(w, true) || app.cl0udly.data.I18n.t(sec.title).contains(w, true) || sec.words.contains(w, true) } }
                Column(Modifier.weight(1f).verticalScroll(rememberScrollState())) {
                    shown.forEachIndexed { i, sec ->
                        if (words.isEmpty() && sec.group != shown.getOrNull(i - 1)?.group) Txt(sec.group ?: "", size = 12.sp, color = c.textDim, modifier = Modifier.padding(start = 10.dp, top = if (i == 0) 2.dp else 14.dp, bottom = 4.dp))
                        Row(
                            Modifier.fillMaxWidth().height(38.dp).hoverTap(Oc.round(M.listRadius), sec.id == s) { Nav.settings = sec.id }.padding(horizontal = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(sec.ic, 17.dp, if (sec.id == s) c.text else c.textDim)
                            Spacer(Modifier.width(12.dp))
                            Txt(sec.title, size = 15.sp, color = if (sec.id == s) c.text else c.textDim)
                        }
                    }
                    if (shown.isEmpty()) app.cl0udly.ui.cloud.CloudEmpty("Nothing found", null, app.cl0udly.ui.cloud.MiniMood.Search, small = true)
                }
            }
            Box(Modifier.weight(1f).fillMaxHeight()) {
                AnimatedContent(s, transitionSpec = {
                    // a section further down the list comes up from below, one higher up from above
                    val dir = if (SECTIONS.indexOfFirst { it.id == targetState } >= SECTIONS.indexOfFirst { it.id == initialState }) 1 else -1
                    (fadeIn(tween(Mo.SMALL, easing = Mo.Out)) + androidx.compose.animation.slideInVertically(tween(Mo.MEDIUM, easing = Mo.Out)) { dir * it / 24 }) togetherWith
                        (fadeOut(tween(Mo.TAP, easing = Mo.Out)) + androidx.compose.animation.slideOutVertically(tween(Mo.TAP, easing = Mo.Out)) { -dir * it / 48 })
                }, label = "section") { id ->
                    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(start = 36.dp, end = 40.dp, top = 30.dp, bottom = 50.dp)) {
                        Column(Modifier.widthIn(max = 760.dp)) {
                            when (id) {
                                "general" -> General()
                                "account" -> AccountPage()
                                "memory" -> MemoryPage()
                                "helpers" -> HelpersPage()
                                "usage" -> UsagePage()
                                "appearance" -> Appearance()
                                "instructions" -> Instructions()
                                "capabilities" -> { Capabilities(); Spacer(Modifier.height(28.dp)); HelpersPage(); Spacer(Modifier.height(28.dp)); IntegrationsLink() }
                                "mega" -> app.cl0udly.ui.mega.MegaSettingsPage()
                                "integrations" -> IntegrationsPage()
                                "scheduled" -> ScheduledPage()
                                "layout" -> LayoutPage()
                                "notifications" -> Notifications()
                                "models" -> Models()
                                "code" -> CodeSettings()
                                "server" -> Server()
                                "shortcuts" -> Shortcuts()
                                "desktop" -> { DesktopApp(); Spacer(Modifier.height(28.dp)); Notifications(); Spacer(Modifier.height(28.dp)); Shortcuts() }
                                "mascot" -> Mascot()
                                else -> AboutPage()
                            }
                        }
                    }
                }
                IconButton(Ic.Close, { Nav.settings = null }, Modifier.align(Alignment.TopEnd).padding(12.dp), size = 30.dp, icon = 16.dp)
            }
        }
    }
}

@Composable
internal fun Head(title: String, sub: String? = null) {
    Txt(title, size = 22.sp, weight = FontWeight.SemiBold, family = Oc.heading)
    if (sub != null) { Spacer(Modifier.height(6.dp)); Txt(sub, size = 14.sp, color = Oc.c.textDim, lineHeight = 21.sp) }
    Spacer(Modifier.height(22.dp))
}

@Composable
internal fun Group(title: String? = null, content: @Composable () -> Unit) {
    val c = Oc.c
    val almost = Oc.almost
    if (title != null) Txt(title, size = if (almost) 14.sp else 13.sp, color = c.textDim, weight = FontWeight.Medium, family = Oc.label, modifier = Modifier.padding(bottom = 8.dp, start = 2.dp))
    // new cl0udly design: a paper sheet (paper-2) with a 1px line and radius 20, like the almost site's cards
    val shape = if (almost) androidx.compose.foundation.shape.RoundedCornerShape(20.dp) else Oc.round(14.dp)
    Column(Modifier.fillMaxWidth().clip(shape).then(if (almost) Modifier.background(c.surface) else Modifier).border(1.dp, c.border, shape)) { content() }
    Spacer(Modifier.height(26.dp))
}

@Composable
internal fun SettingRow(title: String, sub: String? = null, last: Boolean = false, trailing: @Composable () -> Unit) {
    val c = Oc.c
    val almost = Oc.almost
    Row(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = if (almost) 16.dp else 14.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Txt(title, size = if (almost) 16.sp else 15.sp, weight = if (almost) FontWeight.Medium else null)
            if (sub != null) Txt(sub, size = if (almost) 14.sp else 13.sp, color = c.textDim, lineHeight = 20.sp)
        }
        Spacer(Modifier.width(16.dp))
        trailing()
    }
    if (!last) Box(Modifier.fillMaxWidth().padding(horizontal = if (almost) 0.dp else 18.dp).height(1.dp).background(if (almost) c.border else c.border.copy(alpha = 0.6f)))
}

@Composable
internal fun Toggle(on: Boolean, onChange: (Boolean) -> Unit) {
    val c = Oc.c
    val x by animateFloatAsState(if (on) 1f else 0f, tween(Mo.SMALL, easing = Mo.Out), label = "toggle")
    if (Oc.almost) {
        // as on the phone: an ink track with a paper knob when on, an outlined empty track when off
        val spring by animateFloatAsState(if (on) 1f else 0f, if (Mo.enabled) androidx.compose.animation.core.spring(0.72f, 900f) else tween(0), label = "knobAt")
        val fill by androidx.compose.animation.animateColorAsState(if (on) c.text else c.text.copy(alpha = 0f), tween(Mo.SMALL, easing = Mo.Out), label = "fill")
        val knob by androidx.compose.animation.animateColorAsState(if (on) c.bg else c.textDim, tween(Mo.SMALL, easing = Mo.Out), label = "knob")
        // under the mouse button the knob stretches toward the side it is about to go to
        val src = remember { androidx.compose.foundation.interaction.MutableInteractionSource() }
        val held by src.collectIsPressedAsState()
        val wide by androidx.compose.animation.core.animateDpAsState(if (held) 23.dp else 18.dp, tween(Mo.TAP, easing = Mo.Out), label = "wide")
        Box(
            Modifier.size(44.dp, 26.dp).clip(CircleShape).background(fill).border(1.dp, if (on) c.text else c.border, CircleShape)
                .toggleable(on, src, null, role = androidx.compose.ui.semantics.Role.Switch) { onChange(it) }.padding(4.dp),
        ) { Box(Modifier.offset { androidx.compose.ui.unit.IntOffset(((36.dp - wide) * spring).roundToPx(), 0) }.size(wide, 18.dp).clip(CircleShape).background(knob)) }
        return
    }
    Box(Modifier.size(40.dp, 24.dp).clip(CircleShape).background(if (on) c.accent else c.surfaceHigh).hoverTap(CircleShape) { onChange(!on) }.padding(3.dp)) {
        Box(Modifier.offset(x = (16 * x).dp).size(18.dp).clip(CircleShape).background(if (on) c.bg else c.textDim))
    }
}

@Composable
internal fun Segmented(options: List<Pair<String, String>>, value: String, onPick: (String) -> Unit) {
    val c = Oc.c
    // where each option sits, so the plate under the pick can slide over to a new one instead of jumping
    val spots = remember(options) { androidx.compose.runtime.mutableStateMapOf<String, Pair<Float, Float>>() }
    val spot = spots[value]
    val first = remember(options) { mutableStateOf(true) }
    val spec = if (first.value) androidx.compose.animation.core.snap<Float>() else tween(app.cl0udly.ui.theme.Mo.MEDIUM, easing = app.cl0udly.ui.theme.Mo.Out)
    val x by androidx.compose.animation.core.animateFloatAsState(spot?.first ?: 0f, spec, label = "segX")
    val w by androidx.compose.animation.core.animateFloatAsState(spot?.second ?: 0f, spec, label = "segW")
    if (spot != null) androidx.compose.runtime.SideEffect { first.value = false }
    val r = with(androidx.compose.ui.platform.LocalDensity.current) { 8.dp.toPx() }
    Row(
        Modifier.clip(Oc.round(10.dp)).background(c.surface).padding(3.dp)
            .drawBehind { if (spot != null) drawRoundRect(c.surfaceHigh, androidx.compose.ui.geometry.Offset(x, 0f), androidx.compose.ui.geometry.Size(w, size.height), androidx.compose.ui.geometry.CornerRadius(r)) },
        horizontalArrangement = Arrangement.spacedBy(3.dp),
    ) {
        options.forEach { (id, label) ->
            val col by androidx.compose.animation.animateColorAsState(if (value == id) c.text else c.textDim, tween(app.cl0udly.ui.theme.Mo.SMALL, easing = app.cl0udly.ui.theme.Mo.Out), label = "segText")
            Box(
                Modifier.onGloballyPositioned { spots[id] = it.positionInParent().x to it.size.width.toFloat() }
                    .hoverTap(Oc.round(8.dp)) { onPick(id) }.padding(horizontal = 12.dp, vertical = 6.dp),
            ) { Txt(label, size = 14.sp, color = col) }
        }
    }
}

// ---------- sections ----------

@Composable
private fun General() {
    val prefs = Graph.prefs
    val c = Oc.c
    Head("General")
    Group("Profile") {
        SettingRow("What should cl0udly call you?", "Used in the greeting.") {
            Field(prefs.name, { prefs.name = it }, "Your name", Modifier.width(220.dp).clip(Oc.round(8.dp)).border(1.dp, c.border, Oc.round(8.dp)).padding(10.dp), size = 14)
        }
        Column(Modifier.padding(18.dp)) {
            Txt("What should cl0udly know about you?", size = 15.sp)
            Txt("Sent with every new session, like Claude's personal preferences.", size = 13.sp, color = c.textDim)
            Spacer(Modifier.height(10.dp))
            Field(
                prefs.userAbout, { prefs.userAbout = it }, "I write Kotlin and Flutter, answer in Russian, keep it short…",
                Modifier.fillMaxWidth().height(110.dp).clip(Oc.round(10.dp)).border(1.dp, c.border, Oc.round(10.dp)).padding(12.dp), size = 14, singleLine = false,
            )
        }
    }
    Group("Look") {
        SettingRow("Color mode", "Fonts, sizes, the sidebar and winter are under Appearance.", last = true) { Segmented(listOf("system" to "System", "light" to "Light", "dark" to "Dark"), prefs.colorMode) { prefs.colorMode = it } }
    }
    Group("Window") {
        SettingRow(
            "Keep running in the tray",
            if (app.cl0udly.data.Tray.active) "Closing the window hides it; the agent keeps working. Quit from the cloud in the panel." else "Your panel has no tray, so closing the window quits.",
        ) { Switch(prefs.closeToTray) { prefs.closeToTray = it } }
        SettingRow("Sounds", "A soft note when a message goes, when a reply is done, when you pet the mascot.", last = true) {
            Switch(prefs.sounds) { prefs.sounds = it; if (it) app.cl0udly.data.Sounds.play(app.cl0udly.data.Sounds.S.Done) }
        }
    }
    Group("Language") {
        val maker = app.cl0udly.data.LangMaker.available
        SettingRow("Interface language", "Language of the app's own words. The agent answers in the language you write to it.", last = !maker) {
            // a small list that drops down, the current one ticked; made languages come after the built-in ones
            var open by remember { mutableStateOf(false) }
            val names = linkedMapOf("system" to "System", "en" to "English", "ru" to "Русский", "pt" to "Português (Brasil)")
            names.putAll(app.cl0udly.data.I18n.custom)
            Box {
                Row(Modifier.clip(Oc.round(8.dp)).border(1.dp, c.border, Oc.round(8.dp)).hoverTap(Oc.round(8.dp)) { open = true }.padding(horizontal = 12.dp, vertical = 7.dp), verticalAlignment = Alignment.CenterVertically) {
                    Txt(names[prefs.language] ?: "System", size = 14.sp)
                    Spacer(Modifier.width(6.dp)); Icon(Ic.Chevron, 14.dp, c.textDim)
                }
                Pop(open, { open = false }, width = 220.dp) {
                    names.forEach { (id, name) -> PopItem(name, sub = if (id == "system") "Follows the computer's language" else null, checked = prefs.language == id) { prefs.language = id; app.cl0udly.data.I18n.lang = id; open = false } }
                }
            }
        }
        if (maker) SettingRow("Didn't find your language? Make it yourself", "Opens a chat where the agent translates cl0udly into your language. It shows in this list by itself.", last = true) {
            Button("Open the chat", primary = false) {
                Graph.scope.launch {
                    runCatching { app.cl0udly.data.LangMaker.startChat() }
                        .onSuccess { id -> Graph.scope.launch { Graph.hub.loadModels() }; Nav.settings = null; Nav.go(Screen.Chat(id)) }
                        .onFailure { Graph.hub.toasts.tryEmit(it.message ?: "Couldn't open a chat") }
                }
            }
        }
    }
    DictationGroup()
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun Appearance() {
    val prefs = Graph.prefs
    Head("Appearance", "The window keeps Claude desktop's frame; a look repaints it and changes fonts and messages.")
    FlowRow(horizontalArrangement = Arrangement.spacedBy(14.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        Looks.all.forEach { l -> LookCard(Looks.of(l.id), prefs.edition == l.id) { prefs.edition = l.id } }
    }
    // cl0udly has two designs under one look, as on the phone: the new paper one and the classic night sky
    if (prefs.edition == "cloud") {
        Spacer(Modifier.height(14.dp))
        Group {
            SettingRow("cl0udly style", "New is paper and ink; Classic is the night sky with pixel clouds.", last = true) {
                Row(Modifier.clip(androidx.compose.foundation.shape.RoundedCornerShape(50)).border(1.dp, Oc.c.border, androidx.compose.foundation.shape.RoundedCornerShape(50)).padding(3.dp)) {
                    listOf("new" to "New", "classic" to "Classic").forEach { (id, label) ->
                        val on = (prefs.cloudStyle == "classic") == (id == "classic")
                        Box(
                            Modifier.clip(androidx.compose.foundation.shape.RoundedCornerShape(50)).background(if (on) Oc.c.text else androidx.compose.ui.graphics.Color.Transparent)
                                .hoverTap(androidx.compose.foundation.shape.RoundedCornerShape(50)) { prefs.cloudStyle = id }.padding(horizontal = 16.dp, vertical = 6.dp),
                        ) { Txt(label, size = 13.sp, color = if (on) Oc.c.bg else Oc.c.textDim) }
                    }
                }
            }
        }
    }
    Spacer(Modifier.height(28.dp))
    Group("Color mode") { ColorModeCards() }
    Group {
        SettingRow("AMOLED black", "Pure black in the dark theme, for OLED screens.") { Toggle(prefs.amoled) { prefs.amoled = it } }
        SettingRow("Accent color", "Send button, links, toggles and highlights.", last = true) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                app.cl0udly.ui.theme.ACCENTS.forEach { (hex, _) ->
                    val col = hex.removePrefix("#").toLongOrNull(16)?.let { androidx.compose.ui.graphics.Color(0xFF000000 or it) }
                    val on = prefs.accentColor == hex
                    Box(
                        Modifier.size(24.dp).clip(CircleShape).then(if (on) Modifier.border(2.dp, Oc.c.text, CircleShape) else Modifier)
                            .hoverTap(CircleShape) { prefs.accentColor = hex }.padding(if (on) 4.dp else 2.dp).clip(CircleShape)
                            .background(col ?: Oc.c.textDim),
                    )
                }
            }
        }
    }
    Group("Text") {
        SettingRow("Text size", "Ctrl+= and Ctrl+− change it from anywhere.", last = true) { Segmented(TEXT_SIZES, prefs.textSize) { prefs.textSize = it } }
    }
    Group("Replies") {
        SettingRow("Reply font") { Segmented(listOf("" to "Look's own", "sans" to "Sans", "serif" to "Serif", "mono" to "Mono"), prefs.replyFont) { prefs.replyFont = it } }
        SettingRow("Line spacing") { Segmented(listOf("tight" to "Tight", "" to "Normal", "loose" to "Loose"), prefs.lineSpacing) { prefs.lineSpacing = it } }
        SettingRow("Space between messages", last = true) { Segmented(listOf("compact" to "Compact", "" to "Normal", "roomy" to "Roomy"), prefs.chatDensity) { prefs.chatDensity = it } }
    }
    ChatPictureSettings()
    Group("Winter") {
        SettingRow("Winter", sub = "Snow, frost and the New Year countdown, 1 December to 15 January", last = !prefs.winter) { Toggle(prefs.winter) { prefs.winter = it } }
            // each part on its own, under the main switch while it is on
            if (prefs.winter) {
                SettingRow("Winter icons in the app", sub = "Snowflakes, fir trees and a jingle bell in place of the usual icons inside the app") { Toggle(prefs.winterIcons) { prefs.winterIcons = it } }
                SettingRow("Frost while it works", sub = "A line of frost runs round the input while the agent works") { Toggle(prefs.winterFrost) { prefs.winterFrost = it } }
                SettingRow("Falling snow", sub = "Snow falls on the home screen") { Toggle(prefs.winterSnowfall) { prefs.winterSnowfall = it } }
                SettingRow("New Year countdown", sub = "Days, hours, minutes and seconds to 1 January, then a day of fireworks") { Toggle(prefs.winterCountdown) { prefs.winterCountdown = it } }
            }
        }
    Group("More") {
        SettingRow("Layout", "Tabs, the chat list, the message field, code") { Button("Open", primary = false) { Nav.settings = "layout" } }
        SettingRow("cl0udly", "How the cloud reacts, outfits, the mini game", last = true) { Button("Open", primary = false) { Nav.settings = "mascot" } }
    }
    Spacer(Modifier.height(12.dp))
    Txt("Sidebar", size = 16.sp, weight = FontWeight.Medium)
    Spacer(Modifier.height(4.dp))
    Txt("What the sidebar shows and in what order. New chat and More always stay.", size = 13.sp, color = Oc.c.textDim)
    Spacer(Modifier.height(10.dp))
    val names = mapOf("search" to "Search", "projects" to "Projects", "memory" to "Memory", "customize" to "Customize", "mascot" to "Mini game", "pinned" to "Pinned chats", "server" to "Server status")
    // the top rows can move; pinned chats and the server status keep their places lower down
    val order = prefs.sidebarRows
    val rows = order + listOf("pinned", "server")
    rows.forEachIndexed { i, k ->
        SettingRow(names[k] ?: k, last = i == rows.lastIndex) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (k in order) {
                    val at = order.indexOf(k)
                    IconButton(Ic.ArrowUp, { prefs.moveSidebar(k, -1) }, size = 28.dp, icon = 15.dp, tint = if (at > 0) Oc.c.textDim else Oc.c.border)
                    IconButton(Ic.ArrowDown, { prefs.moveSidebar(k, 1) }, size = 28.dp, icon = 15.dp, tint = if (at < order.lastIndex) Oc.c.textDim else Oc.c.border)
                    Spacer(Modifier.width(10.dp))
                }
                Toggle(prefs.sidebarShows(k)) { prefs.toggleSidebar(k) }
            }
        }
    }
}

/** A tiny window in the look's colors: sidebar, a bubble, a reply and the input. */
@Composable
private fun LookCard(l: Look, selected: Boolean, onClick: () -> Unit) {
    val c = Oc.c
    val p = if (c.isDark) l.dark else l.light
    Column(
        Modifier.width(232.dp).clip(Oc.round(14.dp)).border(if (selected) 2.dp else 1.dp, if (selected) c.accent else c.border, Oc.round(14.dp))
            .hoverTap(Oc.round(14.dp), onClick = onClick).padding(10.dp),
    ) {
        Box(Modifier.fillMaxWidth().height(128.dp).clip(Oc.round(9.dp)).background(p.bg)) {
            if (l.sky) Box(Modifier.fillMaxSize().then(with(CloudBackdrop) { Modifier.backdrop(p.bg, p.isDark, "card-${l.id}", true) }))
            Canvas(Modifier.fillMaxSize()) {
                val k = size.width / 232f
                val r = CornerRadius(5f * k * l.radius.coerceAtLeast(0.2f))
                drawRect(p.sidebar, Offset.Zero, Size(58f * k, size.height))
                repeat(4) { i -> drawRoundRect(p.textDim.copy(alpha = 0.5f), Offset(8f * k, (16f + i * 13f) * k), Size((30f + (i % 2) * 10f) * k, 4f * k), CornerRadius(2f * k)) }
                if (l.user == "line") drawRoundRect(p.border, Offset(140f * k, 14f * k), Size(78f * k, 20f * k), r, style = androidx.compose.ui.graphics.drawscope.Stroke(1.2f))
                else drawRoundRect(p.userBubble, Offset(140f * k, 14f * k), Size(78f * k, 20f * k), r)
                repeat(3) { i -> drawRoundRect(p.text.copy(alpha = 0.7f), Offset(72f * k, (46f + i * 10f) * k), Size((128f - i * 30f) * k, 4f * k), CornerRadius(2f * k)) }
                drawRoundRect(p.surface, Offset(68f * k, 94f * k), Size(156f * k, 24f * k), CornerRadius(7f * k * l.radius.coerceAtLeast(0.1f)))
                drawRoundRect(p.border, Offset(68f * k, 94f * k), Size(156f * k, 24f * k), CornerRadius(7f * k * l.radius.coerceAtLeast(0.1f)), style = androidx.compose.ui.graphics.drawscope.Stroke(1f))
                drawCircle(p.accent, 5f * k, Offset(212f * k, 106f * k))
            }
        }
        Spacer(Modifier.height(10.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Txt(l.title, size = 15.sp, weight = FontWeight.Medium, modifier = Modifier.weight(1f))
            if (selected) Icon(Ic.Check, 16.dp, c.accent)
        }
        Txt(l.sub, size = 12.sp, color = c.textDim, lineHeight = 17.sp, maxLines = 2)
    }
}

@Composable
private fun Mascot() {
    val c = Oc.c
    val prefs = Graph.prefs
    Head("Mini game", "The little cloud lives on the home screen in the cl0udly look. It is the same one as on the phone.")
    Box(Modifier.fillMaxWidth().height(220.dp).clip(Oc.round(16.dp)).background(Looks.cloud.dark.bg), contentAlignment = Alignment.Center) {
        Box(Modifier.fillMaxSize().then(with(CloudBackdrop) { Modifier.backdrop(Looks.cloud.dark.bg, true, "mascot-room", false) }))
        PixelCloud(Modifier.size(width = 190.dp, height = 136.dp))
    }
    Spacer(Modifier.height(10.dp))
    Txt("Click it, double-click it, hold it, drag it, rub it back and forth, or shake the cursor over it.", size = 13.sp, color = c.textDim)
    Spacer(Modifier.height(14.dp))
    // chess, the same as on the phone's mini game page, played with the mouse
    var game by remember { mutableStateOf<String?>(null) }
    androidx.compose.animation.AnimatedContent(
        game, label = "game",
        transitionSpec = {
            if (targetState != null) (androidx.compose.animation.fadeIn(tween(Mo.SMALL, easing = Mo.Out)) + androidx.compose.animation.scaleIn(tween(Mo.SMALL, easing = Mo.Out), initialScale = 0.97f)) togetherWith androidx.compose.animation.fadeOut(tween(Mo.TAP, easing = Mo.Out))
            else androidx.compose.animation.fadeIn(tween(Mo.SMALL, easing = Mo.Out)) togetherWith (androidx.compose.animation.fadeOut(tween(Mo.TAP, easing = Mo.Out)) + androidx.compose.animation.scaleOut(tween(Mo.TAP, easing = Mo.Out), targetScale = 0.97f))
        },
    ) { shown ->
        if (shown == null) Column {
            app.cl0udly.ui.cloud.ChessShowcase(onPlay = { game = "chess" }, onHistory = { game = "chess-history" })
            Spacer(Modifier.height(10.dp))
            Txt(app.cl0udly.data.I18n.t("Petted %d times").format(prefs.petCount.toIntOrNull() ?: 0), size = 12.sp, color = c.textDim, raw = true, modifier = Modifier.padding(horizontal = 4.dp))
        } else Column(Modifier.fillMaxWidth().clip(Oc.round(16.dp)).background(c.surface).border(1.dp, c.border, Oc.round(16.dp))) {
            Row(Modifier.fillMaxWidth().padding(start = 6.dp, end = 12.dp, top = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                IconButton(Ic.Back, { game = null })
                Spacer(Modifier.width(4.dp))
                Txt("Chess", size = 15.sp, weight = FontWeight.SemiBold)
            }
            Box(Modifier.fillMaxWidth().height(560.dp)) {
                when (shown) {
                    "chess" -> app.cl0udly.ui.cloud.ChessScreen()
                    "chess-history" -> app.cl0udly.ui.cloud.ChessScreen("history")
                }
            }
        }
    }
    Spacer(Modifier.height(24.dp))
    Group("Life") {
        SettingRow("Eyes follow the cursor") { Toggle(prefs.mascotFollow) { prefs.mascotFollow = it } }
        SettingRow("Gets sleepy when left alone") { Toggle(prefs.mascotSleepy) { prefs.mascotSleepy = it } }
        SettingRow("Stretches on the first launch of the day") { Toggle(prefs.mascotMorning) { prefs.mascotMorning = it } }
        SettingRow("Holidays and seasons", "Snow in winter, leaves in autumn, a hat on its birthday.") { Toggle(prefs.mascotSeasonal) { prefs.mascotSeasonal = it } }
        SettingRow("Notices the charger", "On a laptop: cheers when plugged in, drowsy under 15 %.", last = true) { Toggle(prefs.mascotBattery) { prefs.mascotBattery = it } }
    }
}

@Composable
private fun Models() {
    val c = Oc.c
    val hub = Graph.hub
    val scope = rememberCoroutineScope()
    var all by remember { mutableStateOf<List<AllProvider>>(emptyList()) }
    var connected by remember { mutableStateOf<List<String>>(emptyList()) }
    var q by remember { mutableStateOf("") }
    var keyFor by remember { mutableStateOf<AllProvider?>(null) }
    // "custom" for your own server, "pollinations" for its key
    var custom by remember { mutableStateOf<String?>(null) }
    var addTo by remember { mutableStateOf<Pair<String, String>?>(null) }
    var mine by remember { mutableStateOf<List<Pair<String, String>>>(emptyList()) }
    suspend fun load() = runCatching { Graph.api.allProviders() }.getOrNull()?.let { all = it.all; connected = it.connected }
    LaunchedEffect(Unit) { load(); mine = app.cl0udly.data.CustomProviders.list() }
    Head("Models", "OpenCode reaches the models. Free ones from OpenCode Zen work without a key; others need the provider's API key.")
    Group("Custom provider") {
        mine.forEach { (id, name) ->
            SettingRow(name, id) { Button("Remove", primary = false) { Graph.scope.launch { app.cl0udly.data.CustomProviders.remove(id); mine = app.cl0udly.data.CustomProviders.list() } } }
        }
        SettingRow("Add a provider", "Any OpenAI or Anthropic compatible API, Ollama, your own server.") { Button("Add", primary = false) { custom = "custom" } }
        SettingRow("Pollinations key", "Pollinations works again with a key from enter.pollinations.ai.", last = true) { Button("Add key", primary = false) { custom = "pollinations" } }
    }
    custom?.let { k -> CustomProviderDialog(k == "pollinations") { custom = null; scope.launch { mine = app.cl0udly.data.CustomProviders.list() } } }
    Group("Models in chats") {
        SettingRow("Model per chat", "Each chat keeps the model you picked in it. Off: one model for all chats.") { Switch(Graph.prefs.modelPerChat) { Graph.prefs.modelPerChat = it } }
        SettingRow("Continue after a cut-off", "When the provider drops a reply midway, the agent carries on by itself.", last = true) { Switch(Graph.prefs.autoContinue) { Graph.prefs.autoContinue = it } }
    }
    Group("Shown in the model picker") {
        val byProvider = hub.picks.groupBy { it.provider.name }
        if (byProvider.isEmpty()) SettingRow("No models yet", "The server is still starting, or no provider is connected.", last = true) { }
        byProvider.entries.forEach { (name, picks) ->
            Txt(name, size = 13.sp, color = c.textDim, weight = FontWeight.Medium, modifier = Modifier.padding(start = 18.dp, top = 14.dp, bottom = 2.dp))
            picks.forEach { p ->
                SettingRow(p.label, p.model.id) { Switch(p.key !in Graph.prefs.hiddenModelSet) { Graph.prefs.toggleHidden(p.key) } }
            }
        }
    }
    Group("Add a provider") {
        Field(q, { q = it }, "Search providers (Anthropic, OpenAI, Google, OpenRouter, Groq…)", Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 14.dp), size = 14)
        Box(Modifier.fillMaxWidth().height(1.dp).background(c.border.copy(alpha = 0.6f)))
        // the ones people actually have keys for go first, OpenCode Go on top
        val popular = listOf("opencode-go", "opencode", "anthropic", "openai", "google", "openrouter", "deepseek", "moonshotai", "xai", "groq", "mistral", "nvidia", "zai")
        val list = all.filter { q.isBlank() || it.name.contains(q, true) || it.id.contains(q, true) }
            .sortedBy { popular.indexOf(it.id).let { i -> if (i < 0) 99 else i } }.take(12)
        list.forEachIndexed { i, p ->
            SettingRow(p.name.ifBlank { p.id }, p.env.firstOrNull(), last = i == list.lastIndex) {
                if (p.id in connected) Row(verticalAlignment = Alignment.CenterVertically) {
                    Txt("Connected", size = 13.sp, color = c.ok)
                    Spacer(Modifier.width(10.dp))
                    // models the catalogue doesn't list, added by their id
                    Button("Add model ID", primary = false) { addTo = p.id to p.name.ifBlank { p.id } }
                    Spacer(Modifier.width(8.dp))
                    Button("Remove", primary = false) { Graph.scope.launch {
                        // the key goes and the provider is switched off: Go and Zen share one console key, so with the
                        // free OpenCode models still there the server kept offering Go's models after its key was gone
                        runCatching { Graph.api.removeAuth(p.id) }; runCatching { app.cl0udly.data.CustomProviders.remove(p.id) }; runCatching { Graph.api.disposeAll() }
                        load(); hub.loadModels()
                    } }
                } else Button("Add key", primary = false) { keyFor = p }
            }
        }
    }
    addTo?.let { (pid, pname) ->
        var ids by remember(pid) { mutableStateOf("") }
        androidx.compose.ui.window.Dialog(onDismissRequest = { addTo = null }) {
            Column(Modifier.width(460.dp).clip(Oc.round(16.dp)).background(c.surface).border(1.dp, c.border, Oc.round(16.dp)).padding(20.dp)) {
                Txt(pname, size = 18.sp, weight = FontWeight.SemiBold, family = Oc.heading, raw = true)
                Spacer(Modifier.height(6.dp))
                Txt("Add models by their ID, as the provider names them. Separate several with commas.", size = 13.sp, color = c.textDim)
                Spacer(Modifier.height(14.dp))
                Field(ids, { ids = it }, "e.g. gpt-4.1-mini", Modifier.fillMaxWidth().clip(Oc.round(10.dp)).border(1.dp, c.border, Oc.round(10.dp)).padding(12.dp))
                Spacer(Modifier.height(16.dp))
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End)) {
                    Button("Cancel", primary = false) { addTo = null }
                    Button("Add") {
                        val list = ids.split(',', '\n', ' ').map { it.trim() }.filter { it.isNotEmpty() }.distinct()
                        if (list.isEmpty()) return@Button
                        addTo = null
                        Graph.scope.launch {
                            runCatching { app.cl0udly.data.CustomProviders.addModels(pid, list) }
                                .onSuccess { Graph.hub.toasts.tryEmit(app.cl0udly.data.I18n.t("Added to the model menu") + ": " + list.joinToString(", ")) }
                                .onFailure { Graph.hub.toasts.tryEmit(it.message ?: "Couldn't add") }
                        }
                    }
                }
            }
        }
    }
    keyFor?.let { p ->
        var key by remember(p.id) { mutableStateOf("") }
        androidx.compose.ui.window.Dialog(onDismissRequest = { keyFor = null }) {
            Column(Modifier.width(460.dp).clip(Oc.round(16.dp)).background(c.surface).border(1.dp, c.border, Oc.round(16.dp)).padding(20.dp)) {
                Txt("${p.name} API key", size = 18.sp, weight = FontWeight.SemiBold, family = Oc.heading)
                Spacer(Modifier.height(6.dp))
                Txt("Stored by OpenCode on this computer only.", size = 13.sp, color = c.textDim)
                Spacer(Modifier.height(14.dp))
                Field(key, { key = it }, "Paste the key", Modifier.fillMaxWidth().clip(Oc.round(10.dp)).border(1.dp, c.border, Oc.round(10.dp)).padding(12.dp), mask = true)
                Spacer(Modifier.height(16.dp))
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End)) {
                    Button("Cancel", primary = false) { keyFor = null }
                    Button("Save") {
                        val k = key.trim(); keyFor = null
                        Graph.scope.launch {
                            runCatching { Graph.api.setApiKey(p.id, k); runCatching { app.cl0udly.data.CustomProviders.enable(p.id) }; Graph.api.disposeAll() }.onFailure { Graph.hub.toasts.tryEmit(it.message ?: "Could not save the key") }
                            load(); hub.loadModels()
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun Server() {
    val c = Oc.c
    val prefs = Graph.prefs
    val st by Graph.runtime.state.collectAsStateCompat()
    val connected by Graph.events.connected.collectAsStateCompat()
    Head("Server", "cl0udly runs its own OpenCode ${Graph.runtime.version} on this computer, like the phone app runs one inside itself. Or it can join another computer's `opencode serve`.")
    Group("This computer") {
        SettingRow("State", if (prefs.remoteUrl.isNotBlank()) "Not used: connected to another computer" else null) {
            Txt(
                when (val s = st) {
                    is RuntimeState.Running -> "Running, ${s.version}"
                    is RuntimeState.Installing -> s.note
                    is RuntimeState.Failed -> s.reason
                    RuntimeState.Starting -> "Starting…"
                    RuntimeState.Idle -> "Stopped"
                },
                size = 14.sp, color = if (st is RuntimeState.Running) c.ok else c.textDim,
            )
        }
        SettingRow("Address", "Only this computer can reach it.") { Txt("127.0.0.1:${prefs.serverPort}", size = 13.sp, family = Oc.mono, color = c.textDim) }
        SettingRow("Live updates", null) { Txt(if (connected) "Connected" else "Not connected", size = 14.sp, color = if (connected) c.ok else c.warn) }
        SettingRow("Log", Graph.runtime.logFile.absolutePath) { Button("Open", primary = false) { openFolder(Graph.runtime.logFile.parent) } }
        SettingRow("Restart the server") { Button("Restart", primary = false) { Graph.runtime.restart() } }
        // the database couldn't update (desktop issue #1): moved aside, a fresh one, nothing deleted
        SettingRow("Repair the database", "When the server won't start because of its database. The old one is kept as a copy") {
            Button("Repair", primary = false) { Graph.runtime.repairDatabase() }
        }
        // OpenCode's copies of the project before each edit: gigabytes after long tasks
        SettingRow("Keep undo history", "OpenCode saves a copy of the project before each edit, so changes can be undone. Off saves a lot of space") {
            var on by remember { mutableStateOf(prefs.undoHistory) }
            val scope = rememberCoroutineScope()
            Switch(on) { v ->
                on = v; prefs.undoHistory = v
                Graph.scope.launch { runCatching { Graph.api.patchWhenQuiet(kotlinx.serialization.json.buildJsonObject { put("snapshot", kotlinx.serialization.json.JsonPrimitive(v)) }) } }
            }
        }
        val snaps by androidx.compose.runtime.produceState(-1L, st) { value = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) { Graph.runtime.snapshotsSize() } }
        SettingRow("Clear undo history", when { snaps < 0 -> app.cl0udly.data.I18n.t("Counting…"); snaps == 0L -> app.cl0udly.data.I18n.t("Empty"); else -> human(snaps) }, last = true) {
            Button("Clear", primary = false) { Graph.runtime.clearSnapshots() }
        }
    }
    Group("OpenCode updates") {
        val up = Graph.ocUpdater
        val scope = rememberCoroutineScope()
        SettingRow("Version ${Graph.runtime.version}", up.busy ?: prefs.ocUpdateError.ifBlank { "Checked once a day. A new build is tested first and takes over only when it works." }) {
            Button("Check now", primary = false) { Graph.scope.launch { up.check(manual = true) } }
        }
        val prev = Graph.runtime.previous
        SettingRow("Go back to the previous version", prev?.let { "OpenCode $it is kept" } ?: "No previous version yet", last = true) {
            if (prev != null) Button("Go back", primary = false) { Graph.scope.launch { up.rollback() } }
        }
    }
    Group("Another computer") {
        var url by remember { mutableStateOf(prefs.remoteUrl) }
        var pass by remember { mutableStateOf(prefs.remotePassword) }
        var note by remember { mutableStateOf<String?>(null) }
        val scope = rememberCoroutineScope()
        Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Txt("Address of `opencode serve` (OpenCode 1.x) and its password.", size = 13.sp, color = c.textDim)
            Field(url, { url = it }, "http://192.168.1.20:4096", Modifier.fillMaxWidth().clip(Oc.round(10.dp)).border(1.dp, c.border, Oc.round(10.dp)).padding(12.dp), size = 14)
            Field(pass, { pass = it }, "Password", Modifier.fillMaxWidth().clip(Oc.round(10.dp)).border(1.dp, c.border, Oc.round(10.dp)).padding(12.dp), size = 14, mask = true)
            note?.let { Txt(it, size = 13.sp, color = c.danger) }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button("Connect") {
                    Graph.scope.launch {
                        val why = Graph.api.reachable(url.trim().trimEnd('/'), pass)
                        if (why != null) note = why else { note = null; Graph.useRemote(url, pass) }
                    }
                }
                if (prefs.remoteUrl.isNotBlank()) Button("Use this computer", primary = false) { Graph.useRemote("", ""); url = ""; pass = "" }
            }
        }
    }
}

// ---------- new sections ----------

@Composable
private fun UsagePage() {
    val c = Oc.c
    val prefs = Graph.prefs
    val snap by Graph.usage.snapshot.collectAsStateCompat()
    LaunchedEffect(Unit) { Graph.usage.refreshOfficial(force = true) }
    Head(
        "Usage",
        snap.officialAt?.let { "Limits from ${snap.source}, the same as on the site, updated ${((System.currentTimeMillis() - it) / 60_000).let { m -> if (m < 1) "just now" else "$m min ago" }}. Costs by day and model are list prices, estimated." } // i18n-ignore
            ?: if (snap.windows.isEmpty()) "${snap.planName.ifEmpty { "This provider" }} tells no limits, so cl0udly shows what replies cost at list prices." // i18n-ignore: translated by a pattern
            else "No limits from the plan itself, so cl0udly estimates: it adds up the list price of every reply that went through this computer.",
    )
    UsageHero(snap)
    Spacer(Modifier.height(14.dp))
    DailyBars(snap.daily)
    Spacer(Modifier.height(14.dp))
    Group("By model, last 30 days, estimated") {
        if (snap.byModel.isEmpty()) SettingRow("Nothing counted yet", "Replies show up here as soon as they finish.", last = true) { }
        snap.byModel.take(12).forEachIndexed { i, m ->
            SettingRow(m.model, "${m.provider}, ${m.messages} replies, ${tokens(m.tokens)} tokens", last = i == minOf(11, snap.byModel.lastIndex)) {
                Column(horizontalAlignment = Alignment.End) {
                    Txt("≈ " + money(m.cost), size = 14.sp, family = Oc.mono)
                    Bar(if (snap.totalMonth > 0) (m.cost / snap.totalMonth).toFloat() else 0f, Modifier.padding(top = 5.dp).width(64.dp))
                }
            }
        }
    }
    Group("Your plan") {
        var auto by remember { mutableStateOf(prefs.limitAuto) }
        SettingRow("Plan of the model in use", "ChatGPT, Claude, Copilot and Go limits are read from the plan itself", last = auto) {
            Toggle(auto) { auto = it; prefs.limitAuto = it; Graph.usage.recompute(); Graph.usage.refreshOfficial(force = true) }
        }
        if (!auto) SettingRow("5-hour limit, $") { NumField(prefs.limit5h) { prefs.limit5h = it; Graph.usage.recompute() } }
        if (!auto) SettingRow("Weekly limit, $") { NumField(prefs.limitWeek) { prefs.limitWeek = it; Graph.usage.recompute() } }
        if (!auto) SettingRow("Monthly limit, $") { NumField(prefs.limitMonth) { prefs.limitMonth = it; Graph.usage.recompute() } }
        if (!auto) SettingRow("Providers counted", "Comma-separated ids; empty counts everything.", last = true) {
            Field(prefs.limitProviders, { prefs.limitProviders = it; Graph.usage.recompute() }, "opencode-go", Modifier.width(220.dp).clip(Oc.round(8.dp)).border(1.dp, c.border, Oc.round(8.dp)).padding(10.dp), size = 14)
        }
    }
    Group {
        SettingRow("Your year with cl0udly", "Days, hours and what you talked about", last = true) { Button("Open", primary = false) { Nav.settings = null; Nav.go(Screen.Reflect) } }
    }
}

@Composable
private fun NumField(v: String, onChange: (String) -> Unit) {
    Field(v, { s -> onChange(s.filter { it.isDigit() || it == '.' }) }, "0", Modifier.width(90.dp).clip(Oc.round(8.dp)).border(1.dp, Oc.c.border, Oc.round(8.dp)).padding(10.dp), size = 14)
}

/** The global AGENTS.md of our OpenCode: rules every session follows. */
private val agentsFile get() = java.io.File(app.cl0udly.data.Paths.data, "opencode/config/opencode/AGENTS.md") // i18n-ignore

@Composable
private fun Instructions() {
    val c = Oc.c
    var text by remember { mutableStateOf(runCatching { agentsFile.readText() }.getOrDefault("")) }
    var saved by remember { mutableStateOf(text) }
    val project = Nav.project
    var ptext by remember(project) { mutableStateOf(project?.let { runCatching { java.io.File(it, "AGENTS.md").readText() }.getOrNull() }.orEmpty()) }
    var psaved by remember(project) { mutableStateOf(ptext) }
    Head("Your cl0udly", "Instructions every session follows. OpenCode reads them from AGENTS.md, the same file the terminal version uses.")
    InstructionSets()
    Group("For every session") {
        Column(Modifier.padding(18.dp)) {
            Field(text, { text = it }, "Answer in Russian. Prefer small commits. Never touch the release keys…",
                Modifier.fillMaxWidth().height(220.dp).clip(Oc.round(10.dp)).border(1.dp, c.border, Oc.round(10.dp)).padding(12.dp), size = 14, singleLine = false)
            Spacer(Modifier.height(10.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Txt(agentsFile.absolutePath, size = 12.sp, color = c.textDim, family = Oc.mono, modifier = Modifier.weight(1f), maxLines = 1)
                Button("Save", primary = text != saved) {
                    runCatching { agentsFile.parentFile.mkdirs(); agentsFile.writeText(text); saved = text; Graph.hub.toasts.tryEmit("Saved. New sessions follow it") }
                }
            }
        }
    }
    if (project != null) Group("For ${java.io.File(project).name}") {
        Column(Modifier.padding(18.dp)) {
            Field(ptext, { ptext = it }, "How to build, test and lint this project…",
                Modifier.fillMaxWidth().height(180.dp).clip(Oc.round(10.dp)).border(1.dp, c.border, Oc.round(10.dp)).padding(12.dp), size = 14, singleLine = false)
            Spacer(Modifier.height(10.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Txt("$project/AGENTS.md", size = 12.sp, color = c.textDim, family = Oc.mono, modifier = Modifier.weight(1f), maxLines = 1)
                Button("Save", primary = ptext != psaved) { runCatching { java.io.File(project, "AGENTS.md").writeText(ptext); psaved = ptext } }
            }
        }
    }
}

/**
 * Custom instructions in named sets, as on the phone: one in use, a switch for them all. What a set says is
 * the user's choice and responsibility, and the page says so.
 */
@Composable
private fun InstructionSets() {
    val c = Oc.c
    val p = Graph.prefs
    val I = app.cl0udly.data.Instructions
    var sets by remember { mutableStateOf(I.sets()) }
    var active by remember { mutableStateOf(p.activeInstructions) }
    var on by remember { mutableStateOf(p.instructionsOn) }
    fun reload() { sets = I.sets(); active = p.activeInstructions }
    fun pick(id: String) { p.activeInstructions = id; active = id }
    Group("Custom instructions") {
        SettingRow("Use custom instructions", "Sent to the model with every message, in every chat") { Switch(on) { on = it; p.instructionsOn = it } }
        sets.forEach { s ->
            val sel = s.id == active
            if (!sel) SettingRow(s.name, s.text.ifBlank { app.cl0udly.data.I18n.t("Empty") }.lineSequence().first().take(90)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Button("Use", primary = false) { pick(s.id) }
                    Spacer(Modifier.width(8.dp))
                    Button("Delete", primary = false) { I.remove(s.id); reload() }
                }
            } else Column(Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 12.dp)) {
                var name by remember(s.id) { mutableStateOf(s.name) }
                var text by remember(s.id) { mutableStateOf(s.text) }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Field(name, { name = it; I.upsert((I.sets().firstOrNull { x -> x.id == s.id } ?: s).copy(name = it)) }, "Name", Modifier.weight(1f), size = 15)
                    Txt("In use", size = 13.sp, color = c.ok)
                    Spacer(Modifier.width(10.dp))
                    Button("Use no set", primary = false) { pick("") }
                }
                Spacer(Modifier.height(8.dp))
                fun setText(t: String) { text = t; I.upsert((I.sets().firstOrNull { x -> x.id == s.id } ?: s).copy(text = t)) }
                Field(
                    text, { setText(it) },
                    "Paste a prompt or write your own. For example: answer briefly, in Russian, explain code step by step",
                    Modifier.fillMaxWidth().height(200.dp).clip(Oc.round(10.dp)).border(1.dp, c.border, Oc.round(10.dp)).padding(12.dp), size = 14, singleLine = false,
                )
                Spacer(Modifier.height(6.dp))
                Txt("${text.length} " + app.cl0udly.data.I18n.t("characters") + ", ~${(text.length + 3) / 4} " + app.cl0udly.data.I18n.t("tokens with every message"), size = 12.sp, color = c.textDim)
                Spacer(Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button("Paste", primary = false) { pasteText()?.let { t -> setText(if (text.isBlank()) t else text.trimEnd() + "\n\n" + t) } }
                    Button("Add from file", primary = false) {
                        Pickers.files("Add from file") { list -> list.mapNotNull { readInstructionFile(it) }.forEach { (_, t) -> setText(if (text.isBlank()) t else text.trimEnd() + "\n\n" + t) } }
                    }
                    Button("Copy set", primary = false) {
                        val n = app.cl0udly.data.Instructions.Set(I.newId(), name + " 2", text)
                        I.upsert(n); pick(n.id); reload()
                    }
                    Button("Save as .md", primary = false) {
                        val d = java.awt.FileDialog(null as java.awt.Frame?, app.cl0udly.data.I18n.t("Save as .md"), java.awt.FileDialog.SAVE).apply { file = name.replace(Regex("[\\\\/:*?\"<>|]"), "_") + ".md"; isVisible = true }
                        d.file?.let { f -> runCatching { java.io.File(d.directory, f).writeText(text) }.onSuccess { Graph.hub.toasts.tryEmit(app.cl0udly.data.I18n.t("Saved") + " " + f) } }
                    }
                }
            }
        }
        SettingRow("New set", "Several sets to switch between: short answers, a teacher, a code reviewer", last = true) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button("Import .md or .txt", primary = false) {
                    Pickers.files("Import .md or .txt") { list ->
                        val made = list.mapNotNull { readInstructionFile(it) }.map { (n, t) -> app.cl0udly.data.Instructions.Set(I.newId() + n.hashCode().toString(36), n, t).also { I.upsert(it) } }
                        made.lastOrNull()?.let { pick(it.id) }; reload()
                    }
                }
                Button("Add", primary = false) {
                    val n = app.cl0udly.data.Instructions.Set(I.newId(), app.cl0udly.data.I18n.t("Set") + " ${sets.size + 1}", "")
                    I.upsert(n); pick(n.id); reload()
                }
            }
        }
    }
    Txt(
        "You decide what goes here and you are responsible for it. The model and its provider still decide what they answer.",
        Modifier.padding(start = 4.dp, top = 6.dp, bottom = 18.dp), size = 12.sp, color = c.textDim,
    )
}

/** A text file for an instruction set: its name without the extension and its text (at most 400 KB), or null. */
private fun readInstructionFile(path: String): Pair<String, String>? {
    val f = java.io.File(path)
    if (!f.isFile || f.length() > 400_000) { Graph.hub.toasts.tryEmit(app.cl0udly.data.I18n.t("Too big for instructions") + ": " + f.name); return null }
    val t = runCatching { f.readText() }.getOrNull()?.takeIf { it.isNotBlank() && '\u0000' !in it } ?: return null
    return f.nameWithoutExtension to t.trim()
}

/** The clipboard's text: wl-paste on Wayland (AWT loses non-ASCII there, see [copyText]), AWT otherwise. */
private fun pasteText(): String? {
    if (System.getenv("WAYLAND_DISPLAY") != null) runCatching {
        val p = ProcessBuilder("wl-paste", "--no-newline").redirectError(ProcessBuilder.Redirect.DISCARD).start()
        val t = p.inputStream.bufferedReader().readText(); p.waitFor()
        if (t.isNotEmpty()) return t
    }
    return runCatching { java.awt.Toolkit.getDefaultToolkit().systemClipboard.getData(java.awt.datatransfer.DataFlavor.stringFlavor) as? String }.getOrNull()?.ifEmpty { null }
}

@Composable
private fun Capabilities() {
    val c = Oc.c
    val hub = Graph.hub
    val scope = rememberCoroutineScope()
    var mcp by remember { mutableStateOf<Map<String, String>>(emptyMap()) }
    suspend fun loadMcp() { mcp = runCatching { Graph.api.mcpStatus().mapValues { (_, v) -> (v as? kotlinx.serialization.json.JsonObject)?.get("status")?.toString()?.trim('"') ?: "?" } }.getOrDefault(emptyMap()) }
    LaunchedEffect(Unit) { loadMcp() }
    var name by remember { mutableStateOf("") }
    var cmd by remember { mutableStateOf("") }
    Head("Capabilities", "What the agent can use besides its own tools: connectors (MCP servers), skills, commands and agents.")
    Group("Connectors, MCP") {
        if (mcp.isEmpty()) app.cl0udly.ui.cloud.CloudEmpty("No connectors yet", "Add a local MCP server below.")
        mcp.forEach { (n, st) ->
            SettingRow(n, st) {
                Switch(st == "connected") { on ->
                    Graph.scope.launch { runCatching { if (on) Graph.api.mcpConnect(n) else Graph.api.mcpDisconnect(n) }.onFailure { hub.toasts.tryEmit(it.message ?: "Failed") }; loadMcp() }
                }
            }
        }
        Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Txt("Add a connector", size = 14.sp)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                Field(name, { name = it }, "name", Modifier.width(150.dp).clip(Oc.round(8.dp)).border(1.dp, c.border, Oc.round(8.dp)).padding(10.dp), size = 14)
                Field(cmd, { cmd = it }, "npx -y @modelcontextprotocol/server-filesystem ~", Modifier.weight(1f).clip(Oc.round(8.dp)).border(1.dp, c.border, Oc.round(8.dp)).padding(10.dp), size = 14) // i18n-ignore
                Button("Add", primary = name.isNotBlank() && cmd.isNotBlank()) {
                    if (name.isBlank() || cmd.isBlank()) return@Button
                    val cfg = kotlinx.serialization.json.buildJsonObject {
                        put("type", kotlinx.serialization.json.JsonPrimitive("local"))
                        put("command", kotlinx.serialization.json.JsonArray(cmd.trim().split(Regex("\\s+")).map { kotlinx.serialization.json.JsonPrimitive(it) }))
                        put("enabled", kotlinx.serialization.json.JsonPrimitive(true))
                    }
                    Graph.scope.launch { runCatching { Graph.api.mcpAdd(name.trim(), cfg) }.onFailure { hub.toasts.tryEmit(it.message ?: "Could not add") }; name = ""; cmd = ""; loadMcp() }
                }
            }
        }
    }
    Group("Skills") {
        SettingRow("Import a skill", "A .zip or .skill archive with SKILL.md inside, a single .md file, or a folder with SKILL.md.") {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button("From file", primary = false) {
                    Pickers.files("Import a skill") { list ->
                        list.firstOrNull()?.let { p ->
                            Graph.scope.launch {
                                runCatching { app.cl0udly.data.Skills.importPath(java.io.File(p)) }
                                    .onSuccess { names -> Graph.hub.toasts.tryEmit(if (names.isEmpty()) "Nothing to import" else "Added skills: " + names.joinToString(", ")) }
                                    .onFailure { Graph.hub.toasts.tryEmit(it.message ?: "Couldn't import the skill") }
                            }
                        }
                    }
                }
                Button("From folder", primary = false) {
                    Pickers.folder("Pick a skill folder") { p ->
                        Graph.scope.launch {
                            runCatching { app.cl0udly.data.Skills.importPath(java.io.File(p)) }
                                .onSuccess { names -> Graph.hub.toasts.tryEmit(if (names.isEmpty()) "Nothing to import" else "Added skills: " + names.joinToString(", ")) }
                                .onFailure { Graph.hub.toasts.tryEmit(it.message ?: "Couldn't import the skill") }
                        }
                    }
                }
            }
        }
        if (hub.skills.isEmpty()) SettingRow("No skills", "Put SKILL.md folders in ~/.config/opencode/skill or the project's .opencode/skill.", last = true) { }
        hub.skills.forEachIndexed { i, s -> SettingRow(s.name, s.description, last = i == hub.skills.lastIndex) { } }
    }
    Group("Slash commands") {
        if (hub.commands.isEmpty()) SettingRow("No commands", last = true) { }
        hub.commands.forEachIndexed { i, s -> SettingRow("/" + s.name, s.description, last = i == hub.commands.lastIndex) { Txt(s.source.orEmpty(), size = 12.sp, color = c.textDim) } }
    }
    var editing by remember { mutableStateOf<String?>(null) }
    Group("Agents") {
        hub.agents.forEach { a ->
            SettingRow(a, if (a == Graph.prefs.agent) "Used for new messages" else null) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button("Edit", primary = false) { editing = a }
                    if (a != Graph.prefs.agent) Button("Use", primary = false) { Graph.prefs.agent = a }
                }
            }
        }
        SettingRow("New agent", "Its own model, instructions and permissions.", last = true) { Button("Create", primary = false) { editing = "" } }
    }
    editing?.let { n -> AgentEditDialog(n.ifBlank { null }) { editing = null } }
    var profiles by remember { mutableStateOf(app.cl0udly.data.Profiles.all()) }
    var profileName by remember { mutableStateOf("") }
    Group("Profiles") {
        profiles.forEach { pr ->
            val pick = hub.picks.firstOrNull { it.provider.id == pr.provider && it.model.id == pr.model }
            SettingRow(pr.name, listOf(pick?.label ?: pr.model, pr.agent, pr.perm).filter { it.isNotBlank() }.joinToString(", ")) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button("Use", primary = false) { app.cl0udly.data.Profiles.apply(pr) }
                    Button("Delete", primary = false) { app.cl0udly.data.Profiles.remove(pr.name); profiles = app.cl0udly.data.Profiles.all() }
                }
            }
        }
        SettingRow("Save the current setup", "The model, agent and permission mode you use now, switched in one click from the model menu.", last = true) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                Field(profileName, { profileName = it }, "Code, Quick…", Modifier.width(150.dp).clip(Oc.round(8.dp)).border(1.dp, c.border, Oc.round(8.dp)).padding(10.dp), size = 14)
                Button("Save", primary = profileName.isNotBlank()) {
                    if (profileName.isBlank()) return@Button
                    app.cl0udly.data.Profiles.saveCurrent(profileName); profileName = ""; profiles = app.cl0udly.data.Profiles.all()
                }
            }
        }
    }
}

@Composable
private fun Notifications() {
    val prefs = Graph.prefs
    Head("Notifications", "Desktop notifications while the window is in the background.")
    Group {
        SettingRow("A reply is ready") { Switch(prefs.notifyDone) { prefs.notifyDone = it } }
        SettingRow("cl0udly needs your OK", "A tool wants permission or the agent asks a question.") { Switch(prefs.notifyPermission) { prefs.notifyPermission = it } }
        SettingRow("Errors") { Switch(prefs.notifyErrors) { prefs.notifyErrors = it } }
        SettingRow("Answer questions by itself", "When a question waits 10 minutes with no answer, the agent picks the best option and goes on") { Switch(prefs.questionAuto) { prefs.questionAuto = it } }
        SettingRow("Try it", last = true) { Button("Send a test", primary = false) { app.cl0udly.data.Desktop.notify("cl0udly", app.cl0udly.data.I18n.t("Notifications work")) } }
    }
}

@Composable
private fun CodeSettings() {
    val c = Oc.c
    val prefs = Graph.prefs
    Head("Code", "How sessions in a project folder behave.")
    Group("Transcript") {
        SettingRow("Transcript view", "Normal hides the work in a summary; Verbose shows every step open.") {
            Segmented(listOf("normal" to "Normal", "thinking" to "Thinking", "verbose" to "Verbose"), prefs.transcriptView) { prefs.transcriptView = it }
        }
        SettingRow("Width", last = true) { Segmented(listOf("narrow" to "Narrow", "wide" to "Wide"), prefs.transcriptWidth) { prefs.transcriptWidth = it } }
    }
    Group("Permissions") {
        SettingRow("Default mode", "Auto lets the agent run tools without asking, like Claude's Auto.", last = true) {
            Segmented(listOf("manual" to "Ask", "auto" to "Auto"), prefs.permMode) { prefs.permMode = it }
        }
    }
    Group("Browser and files") {
        SettingRow("Open links in the built-in browser") { Switch(prefs.linksInBrowser) { prefs.linksInBrowser = it } }
        SettingRow("Show files the agent edits", "Opens Changes when a session edits files.", last = true) { Switch(prefs.autoOpenFiles) { prefs.autoOpenFiles = it } }
    }
    Group("Terminal") {
        SettingRow("Shell", "Empty uses the system shell.", last = true) {
            Field(prefs.terminalShell, { prefs.terminalShell = it }, app.cl0udly.data.Os.defaultShell, Modifier.width(220.dp).clip(Oc.round(8.dp)).border(1.dp, c.border, Oc.round(8.dp)).padding(10.dp), size = 14)
        }
    }
    Group("Remote Control") {
        SettingRow("Let the phone connect", "The server listens on the local network with its password. The QR is in the Context panel.", last = true) {
            Switch(prefs.remoteControl) { prefs.remoteControl = it; if (prefs.remoteUrl.isBlank()) Graph.runtime.restart() }
        }
    }
}

val SHORTCUTS = listOf(
    "New chat" to "Ctrl+N", "Open a project" to "Ctrl+O", "Open a file" to "Ctrl+Shift+O", "Search" to "Ctrl+K", "Quick entry" to "Ctrl+Shift+Space",
    "Toggle sidebar" to "Ctrl+B", "Settings" to "Ctrl+,", "Context" to "Ctrl+I", "Terminal" to "Ctrl+`", "Browser" to "Ctrl+Shift+B",
    "Changes" to "Ctrl+Shift+D", "Files" to "Ctrl+Shift+E", "Back" to "Ctrl+[", "Forward" to "Ctrl+]", "Bigger text" to "Ctrl+=",
    "Smaller text" to "Ctrl+-", "Attach files" to "Ctrl+U", "Stop the reply" to "Esc", "New line" to "Shift+Enter", "Quit" to "Ctrl+Q",
)

@Composable
private fun Shortcuts() {
    var q by remember { mutableStateOf("") }
    Head("Shortcuts")
    Field(q, { q = it }, "Search shortcuts", Modifier.fillMaxWidth().clip(Oc.round(10.dp)).border(1.dp, Oc.c.border, Oc.round(10.dp)).padding(12.dp), size = 14)
    Spacer(Modifier.height(16.dp))
    Group {
        val list = SHORTCUTS.filter { q.isBlank() || it.first.contains(q, true) || it.second.contains(q, true) }
        list.forEachIndexed { i, (what, key) ->
            SettingRow(what, last = i == list.lastIndex) {
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    key.split('+').forEach { k ->
                        Box(Modifier.clip(Oc.round(6.dp)).background(Oc.c.surface).border(1.dp, Oc.c.border, Oc.round(6.dp)).padding(horizontal = 7.dp, vertical = 2.dp)) {
                            Txt(k, size = 12.sp, family = Oc.mono)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun DesktopApp() {
    val prefs = Graph.prefs
    val c = Oc.c
    var used by remember { mutableStateOf<Long?>(null) }
    LaunchedEffect(Unit) { used = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) { app.cl0udly.data.Paths.data.walkTopDown().filter { it.isFile }.sumOf { it.length() } } }
    Head("Desktop app")
    Group("System") {
        SettingRow("Start with the session", "Opens cl0udly when you log in.") {
            Switch(prefs.runOnStartup) { prefs.runOnStartup = it; app.cl0udly.data.Desktop.runOnStartup(it) }
        }
        SettingRow("Keep the computer awake", "While the agent works.") { Switch(prefs.keepAwake) { prefs.keepAwake = it } }
        SettingRow("Quick entry", "Ask from anywhere in the window.", last = true) { Txt("Ctrl+Shift+Space", size = 13.sp, family = Oc.mono, color = c.textDim) }
    }
    Group("Storage") {
        SettingRow("App data", app.cl0udly.data.Paths.data.absolutePath) { Txt(used?.let { size(it) } ?: "…", size = 13.sp, family = Oc.mono, color = c.textDim) }
        SettingRow("Open the folder", last = true) { Button("Open", primary = false) { openFolder(app.cl0udly.data.Paths.data.absolutePath) } }
    }
}

/** Color mode as three small pictures of the window: light, dark and half of each for "system" (as on the phone). */
@Composable
private fun ColorModeCards() {
    val c = Oc.c
    val prefs = Graph.prefs
    Row(Modifier.fillMaxWidth().padding(16.dp), horizontalArrangement = Arrangement.spacedBy(14.dp)) {
        listOf("light" to "Light", "dark" to "Dark", "system" to "System").forEach { (k, l) ->
            val on = prefs.colorMode == k
            Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                Box(Modifier.fillMaxWidth().height(70.dp).clip(Oc.round(10.dp)).border(if (on) 2.dp else 1.dp, if (on) c.text else c.border, Oc.round(10.dp)).hoverTap(Oc.round(10.dp)) { prefs.colorMode = k }) {
                    androidx.compose.foundation.Canvas(Modifier.fillMaxSize()) {
                        val light = androidx.compose.ui.graphics.Color(0xFFF6F5F2); val dark = androidx.compose.ui.graphics.Color(0xFF1B1B1D)
                        drawRect(if (k == "dark") dark else light)
                        if (k == "system") drawPath(androidx.compose.ui.graphics.Path().apply { moveTo(size.width, 0f); lineTo(size.width, size.height); lineTo(0f, size.height); close() }, dark)
                        val ink = if (k == "light") androidx.compose.ui.graphics.Color(0x55000000) else androidx.compose.ui.graphics.Color(0x66FFFFFF)
                        val u = size.width / 10
                        drawRect(ink.copy(alpha = ink.alpha * 0.5f), size = androidx.compose.ui.geometry.Size(u * 2.2f, size.height))
                        drawRoundRect(ink, androidx.compose.ui.geometry.Offset(u * 3, size.height * 0.2f), androidx.compose.ui.geometry.Size(u * 4, 3.dp.toPx()), androidx.compose.ui.geometry.CornerRadius(2f))
                        drawRoundRect(ink, androidx.compose.ui.geometry.Offset(u * 3, size.height * 0.62f), androidx.compose.ui.geometry.Size(u * 6, size.height * 0.22f), androidx.compose.ui.geometry.CornerRadius(6f), style = androidx.compose.ui.graphics.drawscope.Stroke(1.dp.toPx()))
                        drawCircle(c.accent, size.height * 0.05f, androidx.compose.ui.geometry.Offset(u * 8.4f, size.height * 0.73f))
                    }
                }
                Spacer(Modifier.height(6.dp))
                Txt(l, size = 13.sp, color = if (on) c.text else c.textDim)
            }
        }
    }
}

/** Settings → Layout: the pieces borrowed from the new Claude app, each one on, off or changed here (as on the phone). */
@Composable
private fun LayoutPage() {
    val prefs = Graph.prefs
    Head("Layout", "Tabs, how chats are grouped, the + menu, files under replies, the folder and branch, the mic and code. Each can be turned off.")
    Group("Tabs") {
        SettingRow("Tabs at the bottom of the sidebar", "Icons for the main screens; the rows on top stay", last = !prefs.tabBar) { Toggle(prefs.tabBar) { prefs.tabBar = it } }
        if (prefs.tabBar) {
            val on = prefs.tabs.split(',').filter { it.isNotBlank() }
            TABS.forEachIndexed { i, (k, label, _) ->
                SettingRow(label, last = i == TABS.lastIndex) {
                    Toggle(k in on) { v -> prefs.tabs = (if (v) on + k else on - k).let { l -> TABS.map { it.first }.filter { it in l } }.joinToString(",") }
                }
            }
        }
    }
    Group("Chat list") {
        SettingRow("Group chats", last = true) { Segmented(listOf("none" to "No groups", "day" to "By day", "status" to "By state", "folder" to "By folder"), prefs.listGroup) { prefs.listGroup = it } }
    }
    Group("Message field") {
        SettingRow("The + menu") { Segmented(listOf("popover" to "Short", "full" to "Everything"), prefs.plusStyle) { prefs.plusStyle = it } }
        SettingRow("Folder and branch above it", "In Code; a click opens Git") { Toggle(prefs.composerChips) { prefs.composerChips = it } }
        SettingRow("A message sent while it works") { Segmented(app.cl0udly.data.BUSY_SEND, prefs.busySend) { prefs.busySend = it } }
        SettingRow("Hold the mic to dictate", "Let go and the words go into the field", last = true) { Toggle(prefs.micHold) { prefs.micHold = it } }
    }
    Group("Replies and search") {
        SettingRow("Suggest what to do next", "Buttons under a reply when a piece of work is done") { Toggle(prefs.nextSteps) { prefs.nextSteps = it } }
        SettingRow("Steps while it works") { Segmented(PLAN_PLACES, prefs.planPlace) { prefs.planPlace = it } }
        SettingRow("Changed files under a reply", "A Files button that lists and opens them") { Toggle(prefs.replyFiles) { prefs.replyFiles = it } }
        SettingRow("Projects in search", last = true) { Toggle(prefs.searchProjects) { prefs.searchProjects = it } }
    }
    Group("Code") {
        SettingRow("Wrap long lines") { Toggle(prefs.wrapLines) { prefs.wrapLines = it } }
        SettingRow("+ and − in changes") { Toggle(prefs.diffSigns) { prefs.diffSigns = it } }
        SettingRow("Code text size", last = true) { Segmented(listOf("11" to "Small", "12" to "Normal", "14" to "Large"), prefs.codeSize) { prefs.codeSize = it } }
    }

}

/** Where the agent's plan stands while it works, as on the phone. */
internal val PLAN_PLACES = listOf("chat" to "The whole list in the chat", "line" to "One line above the input")

/** Six steps of text size, the same as on the phone: three were too few. */
internal val TEXT_SIZES = listOf("smaller" to "Smaller", "small" to "Small", "default" to "Default", "large" to "Large", "larger" to "Larger", "largest" to "Largest")

/** One step bigger or smaller, stopping at the ends. */
fun stepText(now: String, by: Int): String {
    val i = TEXT_SIZES.indexOfFirst { it.first == now }.let { if (it < 0) 2 else it }
    return TEXT_SIZES[(i + by).coerceIn(0, TEXT_SIZES.lastIndex)].first
}

/** Bots in messengers: kept, out of the way under Capabilities. */
@Composable
private fun IntegrationsLink() {
    Group("Integrations") {
        SettingRow("Bots in messengers", "Telegram, Discord and other bots", last = true) { Button("Open", primary = false) { Nav.settings = "integrations" } }
    }
}
