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

private class Sec(val id: String, val ic: Ic, val title: String, val words: String)

private val SECTIONS = listOf(
    Sec("general", Ic.Settings, "General", "name profile about you language"), // i18n-ignore
    Sec("account", Ic.User, "Account", "sign in login photo avatar picture opencode key"), // i18n-ignore
    Sec("memory", Ic.Bulb, "Memory", "remember notes forget facts"), // i18n-ignore
    Sec("usage", Ic.Gauge, "Usage", "limits spending cost tokens 5 hours week month go"), // i18n-ignore
    Sec("instructions", Ic.Edit, "Your cl0udly", "instructions agents.md memory rules prompt"), // i18n-ignore
    Sec("capabilities", Ic.Layers, "Capabilities", "skills commands mcp connectors tools agents new agent temperature prompt profiles"), // i18n-ignore
    Sec("scheduled", Ic.Bell, "Scheduled", "schedule cron timer daily weekly morning task automation"), // i18n-ignore
    Sec("integrations", Ic.Share, "Integrations", "bots telegram discord bridge webhook integration"), // i18n-ignore
    Sec("mega", Ic.Globe, "Mega search", "mega search beta web sites internet research planet limits"), // i18n-ignore
    Sec("models", Ic.Box, "Models", "providers api key connect models hide show own server custom ollama vllm lm studio llama local pollinations"), // i18n-ignore
    Sec("code", Ic.Code, "Code", "transcript permissions auto browser links terminal shell remote control phone"), // i18n-ignore
    Sec("server", Ic.Server, "Server", "opencode serve address remote another computer log restart"), // i18n-ignore
    Sec("desktop", Ic.Expand, "Desktop app", "startup autostart keep awake sleep storage data quick entry"), // i18n-ignore
    Sec("mascot", Ic.Cloud, "Mini game", "mascot cloud pet eyes sleepy seasons chess games"), // i18n-ignore
    Sec("about", Ic.Info, "About", "version license fonts"), // i18n-ignore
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
                val shown = SECTIONS.filter { sec -> words.all { w -> sec.title.contains(w, true) || sec.words.contains(w, true) } }
                Column(Modifier.weight(1f).verticalScroll(rememberScrollState())) {
                    shown.forEach { sec ->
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
                                "usage" -> UsagePage()
                                "instructions" -> Instructions()
                                "capabilities" -> { Capabilities(); Spacer(Modifier.height(28.dp)); HelpersPage() }
                                "mega" -> app.cl0udly.ui.mega.MegaSettingsPage()
                                "integrations" -> IntegrationsPage()
                                "scheduled" -> ScheduledPage()
                                "models" -> Models()
                                "code" -> CodeSettings()
                                "server" -> Server()
                                "desktop" -> { DesktopApp(); Spacer(Modifier.height(28.dp)); Shortcuts() }
                                "mascot" -> Mascot()
                                else -> About()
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
        Box(
            Modifier.size(44.dp, 26.dp).clip(CircleShape).background(if (on) c.text else androidx.compose.ui.graphics.Color.Transparent)
                .border(1.dp, if (on) c.text else c.border, CircleShape).hoverTap(CircleShape) { onChange(!on) }.padding(4.dp),
        ) { Box(Modifier.offset(x = (18 * x).dp).size(18.dp).clip(CircleShape).background(if (on) c.bg else c.textDim)) }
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
        SettingRow("Color mode", last = true) { Segmented(listOf("system" to "System", "light" to "Light", "dark" to "Dark"), prefs.colorMode) { prefs.colorMode = it } }
    }
    Group("Window") {
        SettingRow(
            "Keep running in the tray",
            if (app.cl0udly.data.Tray.active) "Closing the window hides it; the agent keeps working. Quit from the cloud in the panel." else "Your panel has no tray, so closing the window quits.",
        ) { Switch(prefs.closeToTray) { prefs.closeToTray = it } }
        SettingRow("Notifications", "When a reply is ready, cl0udly needs your OK or something fails, while the window is in the background.") {
            Switch(prefs.notifyDone) { prefs.notifyDone = it }
        }
        SettingRow("Sounds", "A soft note when a message goes, when a reply is done, when you pet the mascot.", last = true) {
            Switch(prefs.sounds) { prefs.sounds = it; if (it) app.cl0udly.data.Sounds.play(app.cl0udly.data.Sounds.S.Done) }
        }
    }
    Group("Language") {
        SettingRow("Interface language", "Language of the app's own words. The agent answers in the language you write to it.", last = true) {
            // a small list that drops down, the current one ticked
            var open by remember { mutableStateOf(false) }
            val names = mapOf("system" to "System", "en" to "English", "ru" to "Русский", "pt" to "Português (Brasil)")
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
    }
    Group("Dictation") {
        SettingRow(
            "Language",
            when (prefs.voiceLang) {
                "auto" -> "Whisper guesses it each time: any language, a few seconds slower."
                "en" -> "English only."
                else -> "Russian, with English words kept as they are. Fastest."
            },
            last = true,
        ) { Segmented(listOf("ru" to "Russian + English", "en" to "English", "auto" to "Auto"), prefs.voiceLang) { prefs.voiceLang = it } }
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
    // chess in full, the same as the phone's mini game page, played with the mouse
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
    var mine by remember { mutableStateOf<List<Pair<String, String>>>(emptyList()) }
    suspend fun load() = runCatching { Graph.api.allProviders() }.getOrNull()?.let { all = it.all; connected = it.connected }
    LaunchedEffect(Unit) { load(); mine = app.cl0udly.data.CustomProviders.list() }
    Head("Models", "OpenCode reaches the models. Free ones from OpenCode Zen work without a key; others need the provider's API key.")
    Group("Your own server") {
        mine.forEach { (id, name) ->
            SettingRow(name, id) { Button("Remove", primary = false) { scope.launch { app.cl0udly.data.CustomProviders.remove(id); mine = app.cl0udly.data.CustomProviders.list() } } }
        }
        SettingRow("Add a server", "Ollama, vLLM, LM Studio, llama.cpp: anything with an OpenAI or Anthropic API.") { Button("Add", primary = false) { custom = "custom" } }
        SettingRow("Pollinations key", "Pollinations works again with a key from enter.pollinations.ai.", last = true) { Button("Add key", primary = false) { custom = "pollinations" } }
    }
    custom?.let { k -> CustomProviderDialog(k == "pollinations") { custom = null; scope.launch { mine = app.cl0udly.data.CustomProviders.list() } } }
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
        val popular = listOf("opencode-go", "opencode", "anthropic", "openai", "google", "openrouter", "deepseek", "moonshotai", "xai", "groq", "mistral", "zai")
        val list = all.filter { q.isBlank() || it.name.contains(q, true) || it.id.contains(q, true) }
            .sortedBy { popular.indexOf(it.id).let { i -> if (i < 0) 99 else i } }.take(12)
        list.forEachIndexed { i, p ->
            SettingRow(p.name.ifBlank { p.id }, p.env.firstOrNull(), last = i == list.lastIndex) {
                if (p.id in connected) Row(verticalAlignment = Alignment.CenterVertically) {
                    Txt("Connected", size = 13.sp, color = c.ok)
                    Spacer(Modifier.width(10.dp))
                    Button("Remove", primary = false) { scope.launch { runCatching { Graph.api.removeAuth(p.id); Graph.api.disposeAll() }; load(); hub.loadModels() } }
                } else Button("Add key", primary = false) { keyFor = p }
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
                        scope.launch {
                            runCatching { Graph.api.setApiKey(p.id, k); Graph.api.disposeAll() }.onFailure { Graph.hub.toasts.tryEmit(it.message ?: "Could not save the key") }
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
                    is RuntimeState.Running -> "Running · ${s.version}"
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
        SettingRow("Restart the server", last = true) { Button("Restart", primary = false) { Graph.runtime.restart() } }
    }
    Group("OpenCode updates") {
        val up = Graph.ocUpdater
        val scope = rememberCoroutineScope()
        SettingRow("Version ${Graph.runtime.version}", up.busy ?: prefs.ocUpdateError.ifBlank { "Checked once a day. A new build is tested first and takes over only when it works." }) {
            Button("Check now", primary = false) { scope.launch { up.check(manual = true) } }
        }
        val prev = Graph.runtime.previous
        SettingRow("Go back to the previous version", prev?.let { "OpenCode $it is kept" } ?: "No previous version yet", last = true) {
            if (prev != null) Button("Go back", primary = false) { scope.launch { up.rollback() } }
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
                    scope.launch {
                        val why = Graph.api.reachable(url.trim().trimEnd('/'), pass)
                        if (why != null) note = why else { note = null; Graph.useRemote(url, pass) }
                    }
                }
                if (prefs.remoteUrl.isNotBlank()) Button("Use this computer", primary = false) { Graph.useRemote("", ""); url = ""; pass = "" }
            }
        }
    }
}

@Composable
private fun About() {
    val c = Oc.c
    Head("About")
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(84.dp).clip(Oc.round(20.dp)).background(Looks.cloud.dark.surface), contentAlignment = Alignment.Center) {
            PixelCloud(Modifier.size(64.dp, 48.dp), interactive = false)
        }
        Spacer(Modifier.width(18.dp))
        Column {
            Txt("cl0udly for desktop", size = 22.sp, family = Oc.heading, weight = FontWeight.SemiBold)
            Txt("$APP_VERSION · was OpenCode mobile, now on the computer too", size = 14.sp, color = c.textDim)
        }
    }
    Spacer(Modifier.height(24.dp))
    // who made it and where to follow it, the same links as on the phone
    Group {
        SettingRow("cl0udly on the web", "almost-apps.vercel.app") { Button("Open", primary = false) { app.cl0udly.data.Desktop.open("https://almost-apps.vercel.app/en/download/cl0udly") } }
        SettingRow("Made by almost", "Other apps from the same hands") { Button("Open", primary = false) { app.cl0udly.data.Desktop.open("https://almost-apps.vercel.app/en") } }
        SettingRow("Telegram channel", "almost_offi: news and test builds") { Button("Open", primary = false) { app.cl0udly.data.Desktop.open("https://t.me/almost_offi") } }
        SettingRow("Sponsor", "AIWorldXD on Telegram", last = true) { Button("Open", primary = false) { app.cl0udly.data.Desktop.open("https://t.me/AIWorldXD") } }
    }
    Spacer(Modifier.height(16.dp))
    Group {
        SettingRow("OpenCode", "The agent itself: anomalyco/opencode, MIT.") { Txt(Graph.runtime.version, size = 13.sp, family = Oc.mono, color = c.textDim) }
        SettingRow("Fonts", "Inter, Source Serif 4, Red Hat Display, JetBrains Mono: SIL Open Font License.") { } // i18n-ignore
        SettingRow("Data", app.cl0udly.data.Paths.data.absolutePath, last = true) { Button("Open", primary = false) { openFolder(app.cl0udly.data.Paths.data.absolutePath) } }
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
        snap.officialAt?.let { "Limits from opencode.ai, the same as opencode.ai/console, updated ${((System.currentTimeMillis() - it) / 60_000).let { m -> if (m < 1) "just now" else "$m min ago" }}. Costs by day and model are list prices, estimated." } // i18n-ignore
            ?: "No OpenCode Go key, so cl0udly estimates: it adds up the list price of every reply that went through this computer.",
    )
    UsageHero(snap)
    Spacer(Modifier.height(14.dp))
    DailyBars(snap.daily)
    Spacer(Modifier.height(14.dp))
    Group("By model, last 30 days, estimated") {
        if (snap.byModel.isEmpty()) SettingRow("Nothing counted yet", "Replies show up here as soon as they finish.", last = true) { }
        snap.byModel.take(12).forEachIndexed { i, m ->
            SettingRow(m.model, "${m.provider} · ${m.messages} replies · ${tokens(m.tokens)} tokens", last = i == minOf(11, snap.byModel.lastIndex)) {
                Column(horizontalAlignment = Alignment.End) {
                    Txt("≈ " + money(m.cost), size = 14.sp, family = Oc.mono)
                    Bar(if (snap.totalMonth > 0) (m.cost / snap.totalMonth).toFloat() else 0f, Modifier.padding(top = 5.dp).width(64.dp))
                }
            }
        }
    }
    Group("Your plan") {
        SettingRow("5-hour limit, $") { NumField(prefs.limit5h) { prefs.limit5h = it; Graph.usage.recompute() } }
        SettingRow("Weekly limit, $") { NumField(prefs.limitWeek) { prefs.limitWeek = it; Graph.usage.recompute() } }
        SettingRow("Monthly limit, $") { NumField(prefs.limitMonth) { prefs.limitMonth = it; Graph.usage.recompute() } }
        SettingRow("Providers counted", "Comma-separated ids; empty counts everything.", last = true) {
            Field(prefs.limitProviders, { prefs.limitProviders = it; Graph.usage.recompute() }, "opencode-go", Modifier.width(220.dp).clip(Oc.round(8.dp)).border(1.dp, c.border, Oc.round(8.dp)).padding(10.dp), size = 14)
        }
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
    Group("Connectors · MCP") {
        if (mcp.isEmpty()) app.cl0udly.ui.cloud.CloudEmpty("No connectors yet", "Add a local MCP server below.")
        mcp.forEach { (n, st) ->
            SettingRow(n, st) {
                Switch(st == "connected") { on ->
                    scope.launch { runCatching { if (on) Graph.api.mcpConnect(n) else Graph.api.mcpDisconnect(n) }.onFailure { hub.toasts.tryEmit(it.message ?: "Failed") }; loadMcp() }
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
                    scope.launch { runCatching { Graph.api.mcpAdd(name.trim(), cfg) }.onFailure { hub.toasts.tryEmit(it.message ?: "Could not add") }; name = ""; cmd = ""; loadMcp() }
                }
            }
        }
    }
    Group("Skills") {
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
private fun CodeSettings() {
    val c = Oc.c
    val prefs = Graph.prefs
    Head("Code", "How sessions in a project folder behave.")
    Group("Permissions") {
        SettingRow("Default mode", "Auto lets the agent run tools without asking, like Claude's Auto.", last = true) {
            Segmented(listOf("manual" to "Ask", "auto" to "Auto"), prefs.permMode) { prefs.permMode = it }
        }
    }
    Group("Browser and files") {
        SettingRow("Open links in the built-in browser", last = true) { Switch(prefs.linksInBrowser) { prefs.linksInBrowser = it } }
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
    "Changes" to "Ctrl+Shift+D", "Files" to "Ctrl+Shift+E", "Back" to "Ctrl+[", "Forward" to "Ctrl+]",
    "Attach files" to "Ctrl+U", "Stop the reply" to "Esc", "New line" to "Shift+Enter", "Quit" to "Ctrl+Q",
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
