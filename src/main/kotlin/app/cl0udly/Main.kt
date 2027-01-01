package app.cl0udly

import androidx.compose.animation.core.Animatable
import app.cl0udly.ui.Lightbox
import app.cl0udly.ui.LightboxHost
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.painter.BitmapPainter
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEvent
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.isCtrlPressed
import androidx.compose.ui.input.key.isShiftPressed
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.key.utf16CodePoint
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.onPointerEvent
import androidx.compose.ui.res.loadImageBitmap
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Window
import androidx.compose.ui.window.application
import androidx.compose.ui.window.rememberWindowState
import app.cl0udly.ui.Nav
import app.cl0udly.ui.QuickEntry
import app.cl0udly.ui.Screen
import app.cl0udly.ui.SearchOverlay
import app.cl0udly.ui.Shell
import app.cl0udly.ui.cloud.CloudIntro
import app.cl0udly.ui.cloud.Pointer
import app.cl0udly.ui.pickProject
import app.cl0udly.ui.PickerDialog
import app.cl0udly.ui.SettingsDialog
import app.cl0udly.ui.Pickers
import androidx.compose.ui.input.key.isAltPressed
import app.cl0udly.ui.theme.Oc
import app.cl0udly.ui.theme.OcTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext

@OptIn(ExperimentalComposeUiApi::class)
fun main() {
    // already running (in the tray, say): bring that one up instead of starting a second copy
    if (app.cl0udly.data.Single.handOff()) return
    app.cl0udly.data.Single.listen()
    app.cl0udly.data.I18n.lang = Graph.prefs.language
    System.setProperty("skiko.renderApi", System.getProperty("skiko.renderApi") ?: "OPENGL") // i18n-ignore
    // the terminal and the browser are Swing/JavaFX views: blending lets menus and dialogs draw over them
    System.setProperty("compose.interop.blending", "true")
    System.setProperty("compose.swing.render.on.graphics", "true")
    // the window class on X11/XWayland: without it Hyprland sees "java-lang-Thread" and the .desktop icon doesn't match
    runCatching {
        val tk = java.awt.Toolkit.getDefaultToolkit()
        tk.javaClass.getDeclaredField("awtAppClassName").apply { isAccessible = true }.set(tk, "cl0udly")
    }
    Graph.start()
    // a killed window must not leave its opencode server running
    Runtime.getRuntime().addShutdownHook(Thread { app.cl0udly.data.Tray.stop(); app.cl0udly.data.Desktop.inhibit(false); Graph.runtime.stop() })
    application {
        val state = rememberWindowState(size = androidx.compose.ui.unit.DpSize(1440.dp, 900.dp))
        val icon = remember { runCatching { BitmapPainter(Thread.currentThread().contextClassLoader.getResourceAsStream("icon.png")!!.use(::loadImageBitmap)) }.getOrNull() }
        fun quit() { app.cl0udly.data.Tray.stop(); Graph.runtime.stop(); exitApplication() }
        // with the tray icon there, closing only hides the window: the server and the agent keep working
        var shown by remember { mutableStateOf(true) }
        var bringUp by remember { mutableStateOf(0) }
        fun close() {
            if (!(app.cl0udly.data.Tray.active && Graph.prefs.closeToTray)) return quit()
            shown = false
            if (!Graph.prefs.trayHintShown) {
                Graph.prefs.trayHintShown = true
                app.cl0udly.data.Desktop.notify(app.cl0udly.data.I18n.t("cl0udly is still here"), app.cl0udly.data.I18n.t("It keeps working in the tray. Right-click the cloud to quit."))
            }
        }
        LaunchedEffect(Unit) {
            app.cl0udly.data.Tray.start(
                open = { shown = true; bringUp++ },
                quick = { shown = true; bringUp++; Nav.quick = true },
                quit = { java.awt.EventQueue.invokeLater { quit() } },
            )
        }
        // a second launch knocked: show the window
        LaunchedEffect(Unit) { androidx.compose.runtime.snapshotFlow { app.cl0udly.data.Single.asks }.collect { if (it > 0) { shown = true; bringUp++ } } }
        LaunchedEffect(Unit) { androidx.compose.runtime.snapshotFlow { Graph.hub.statuses.size }.collect { app.cl0udly.data.Tray.busy = it } }
        LaunchedEffect(Unit) { androidx.compose.runtime.snapshotFlow { Graph.hub.pick?.label.orEmpty() }.collect { app.cl0udly.data.Tray.plan = it } }
        LaunchedEffect(Unit) {
            Graph.usage.snapshot.collect { u ->
                // like Claude's "Usage: 98%": the fullest limit that is set, else this month's spend
                val w = listOf(u.fiveHour, u.week, u.month).filter { it.limit > 0 }.maxByOrNull { it.fraction }
                app.cl0udly.data.Tray.usage = app.cl0udly.data.I18n.t(if (w != null) "Usage: ${w.percent.toInt()}%" else "Usage: \$${"%.2f".format(u.totalMonth)} this month")
            }
        }
        // the vault keeps the sign-in, config, rules and memory: saved as they change and every half minute, like on the phone
        LaunchedEffect(Unit) {
            while (true) {
                withContext(Dispatchers.IO) { app.cl0udly.data.Vault.save(); app.cl0udly.data.Vault.reconcileAccount() }
                delay(30_000)
            }
        }
        // Quit (Ctrl+Q, the menu) while a chat is working would cut the agent off mid-answer: it goes to the tray instead
        Nav.quit = {
            if (Graph.hub.statuses.isNotEmpty() && app.cl0udly.data.Tray.active) {
                shown = false
                app.cl0udly.data.Desktop.notify(app.cl0udly.data.I18n.t("cl0udly is still working"), app.cl0udly.data.I18n.t("It went to the tray so the agent can finish. Quit from the cloud's menu to stop it."))
            } else quit()
        }
        Window(
            onCloseRequest = ::close, state = state, title = "cl0udly", icon = icon, undecorated = true,
            visible = shown, onPreviewKeyEvent = ::shortcut,
        ) {
            LaunchedEffect(bringUp) { if (bringUp > 0) { window.isVisible = true; window.toFront(); window.requestFocus() } }
            LaunchedEffect(Unit) {
                window.minimumSize = java.awt.Dimension(720, 560)
                window.addWindowFocusListener(object : java.awt.event.WindowFocusListener {
                    override fun windowGainedFocus(e: java.awt.event.WindowEvent?) { app.cl0udly.data.Desktop.focused = true }
                    override fun windowLostFocus(e: java.awt.event.WindowEvent?) { app.cl0udly.data.Desktop.focused = false }
                })
            }
            OcTheme {
                app.cl0udly.ui.WaylandCopy {
                Box(
                    Modifier.fillMaxSize().background(Oc.c.bg)
                        .onPointerEvent(PointerEventType.Move) { Pointer.pos = it.changes.firstOrNull()?.position }
                        .onPointerEvent(PointerEventType.Exit) { Pointer.pos = null },
                ) {
                    // the first Mega search shakes the window once before the risk notice
                    val shakeX = remember { androidx.compose.animation.core.Animatable(0f) }
                    LaunchedEffect(app.cl0udly.data.MegaSearch.shake) {
                        if (app.cl0udly.data.MegaSearch.shake == 0) return@LaunchedEffect
                        for (x in listOf(10f, -8f, 6f, -4f, 2f, 0f)) shakeX.animateTo(x, androidx.compose.animation.core.tween(40))
                    }
                    Box(Modifier.fillMaxSize().graphicsLayer { translationX = shakeX.value * density }) { Shell(onClose = ::close) }
                    SearchOverlay()
                    QuickEntry()
                    SettingsDialog()
                    app.cl0udly.ui.mega.MegaConsentDialog()
                    PickerDialog()
                    LightboxHost()
                    app.cl0udly.ui.PhotoEditorHost()
                    app.cl0udly.ui.FileViewerHost()
                    app.cl0udly.ui.HelperHost()
                    app.cl0udly.ui.WelcomeHost()
                    Intro()
                    app.cl0udly.ui.WhatsNewHost()
                    app.cl0udly.ui.VoiceOfferHost()
                    app.cl0udly.ui.TimelineHost()
                    app.cl0udly.ui.GitHost()
                    app.cl0udly.ui.AppAskHost()
                }
            }
            }
        }
    }
}

private fun shortcut(e: KeyEvent): Boolean {
    // Ctrl+, opens settings; the "," it also types must not land in the message field
    if (e.type != KeyEventType.KeyDown) return e.isCtrlPressed && !e.isAltPressed && (e.key == Key.Comma || e.utf16CodePoint == ','.code)
    val p = Graph.prefs
    // Shift+Tab switches Build / Plan in a chat, like Tab in the terminal and the chip on the phone
    if (e.key == Key.Tab && e.isShiftPressed && !e.isCtrlPressed && !e.isAltPressed &&
        Nav.screen is Screen.Chat && Nav.settings == null && Nav.picker == null && app.cl0udly.ui.FileView.path == null) {
        app.cl0udly.data.AgentSettings.toggleMode(); return true
    }
    if (e.isCtrlPressed && e.isShiftPressed) when (e.key) {
        Key.Spacebar -> { Nav.quick = !Nav.quick; return true }
        Key.B -> { Nav.toggle("browser"); return true }
        Key.D -> { Nav.toggle("diff"); return true }
        Key.E -> { Nav.toggle("files"); return true }
        Key.O -> { Pickers.openFile(); return true }
        Key.L -> return app.cl0udly.ui.MessageMenu.attachSelection()
        else -> {}
    } else if (e.isCtrlPressed && !e.isAltPressed) when (e.key) {
        Key.N -> { Nav.go(Screen.Home); return true }
        Key.K -> { Nav.search = !Nav.search; return true }
        Key.F -> if (Nav.screen is Screen.Chat && Nav.settings == null) { app.cl0udly.ui.ChatFind.open(); return true }
        Key.B -> { p.sidebarOpen = !p.sidebarOpen; return true }
        Key.Comma -> { Nav.settings = if (Nav.settings == null) "general" else null; return true }
        Key.O -> { pickProject(); return true }
        Key.I -> { Nav.toggle("context"); return true }
        Key.Grave -> { Nav.toggle("terminal"); return true }
        Key.Q -> { Nav.quit(); return true }
        Key.LeftBracket -> { Nav.back(); return true }
        Key.RightBracket -> { Nav.forward(); return true }
        Key.Equals, Key.Plus -> { p.textSize = app.cl0udly.ui.stepText(p.textSize, 1); return true }
        Key.Minus -> { p.textSize = app.cl0udly.ui.stepText(p.textSize, -1); return true }
        else -> {}
    }
    if (e.key == Key.Escape) {
        if (Lightbox.src != null) { Lightbox.src = null; return true }
        if (app.cl0udly.ui.FileView.path != null) { app.cl0udly.ui.FileView.path = null; return true }
        if (Nav.picker != null) { Nav.picker = null; return true }
        if (Nav.settings != null) { Nav.settings = null; return true }
        if (Nav.search || Nav.quick) { Nav.search = false; Nav.quick = false; return true }
        if (app.cl0udly.ui.ChatFind.q != null && Nav.screen is Screen.Chat) { app.cl0udly.ui.ChatFind.close(); return true }
        (Nav.screen as? Screen.Chat)?.id?.let { id -> if (Graph.hub.statuses[id] != null) { Graph.hub.stop(id); return true } }
    }
    return false
}

/**
 * The phone's cl0udly splash, in a phone-sized box: the ridge opens, the little cloud lands,
 * the letters pop up. It plays while the server starts and dissolves into the home screen.
 * Only in the cl0udly look; a click skips it.
 */
@Composable
private fun Intro() {
    if (!Oc.look.clouds) return
    var done by remember { mutableStateOf(false) }
    if (done) return
    val t = remember { Animatable(0f) }
    val exit = remember { Animatable(0f) }
    val sky = Oc.look.sky
    LaunchedEffect(Unit) {
        // the classic splash takes 2.3 s, the new one 1.5 s
        t.animateTo(1f, tween(if (sky) 2300 else 1500, easing = LinearEasing))
        // hold on the last frame until the server answers (at most a few more seconds)
        kotlinx.coroutines.withTimeoutOrNull(4000) { Graph.runtime.state.first { it is app.cl0udly.runtime.RuntimeState.Running || it is app.cl0udly.runtime.RuntimeState.Failed } }
        exit.animateTo(1f, tween(420))
        done = true
        Graph.prefs.introSeen = true
    }
    Box(
        Modifier.fillMaxSize().background(Oc.c.bg.copy(alpha = 1f - exit.value))
            .clickable(remember { MutableInteractionSource() }, null) { done = true },
        contentAlignment = Alignment.Center,
    ) {
        if (sky) Box(Modifier.size(460.dp, 700.dp)) { CloudIntro(t.value, exit.value) }
        else AlmostIntro(t.value, exit.value)
    }
}

private fun seg(t: Float, a: Float, b: Float) = ((t - a) / (b - a)).coerceIn(0f, 1f)

/**
 * The new design's splash (as on the phone): the pixel cloud drops in, the letters of cl0udly rise one by one
 * and darken from the line color into ink, a 1px rule opens under them, "almost" shows at the bottom.
 */
@Composable
private fun AlmostIntro(t: Float, exit: Float) {
    val c = Oc.c
    Box(Modifier.fillMaxSize()) {
        androidx.compose.foundation.layout.Column(
            Modifier.align(Alignment.Center).graphicsLayer { translationY = -exit * 8.dp.toPx() },
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            val drop = 1f - (1f - seg(t, 0f, 0.3f)).let { it * it * it }
            app.cl0udly.ui.cloud.PixelCloud(
                Modifier.size(width = 124.dp, height = 88.dp).graphicsLayer { alpha = seg(t, 0f, 0.16f); translationY = -(1f - drop) * 28.dp.toPx() },
                watching = false,
            )
            androidx.compose.foundation.layout.Spacer(Modifier.height(28.dp))
            val word = "cl0udly"
            androidx.compose.foundation.layout.Row {
                word.forEachIndexed { i, ch ->
                    val k = seg(t, 0.22f + i * 0.045f, 0.42f + i * 0.045f)
                    val ink = if (i == word.lastIndex) c.textDim.copy(alpha = 0.55f) else c.text
                    androidx.compose.material3.Text(
                        ch.toString(),
                        Modifier.graphicsLayer { alpha = k; translationY = (1f - k) * 12.dp.toPx() },
                        color = androidx.compose.ui.graphics.lerp(c.border, ink, k), fontSize = androidx.compose.ui.unit.TextUnit(40f, androidx.compose.ui.unit.TextUnitType.Sp),
                        fontFamily = app.cl0udly.ui.theme.MarkFamily, letterSpacing = androidx.compose.ui.unit.TextUnit(app.cl0udly.ui.theme.MarkTracking.toFloat(), androidx.compose.ui.unit.TextUnitType.Em),
                    )
                }
            }
            androidx.compose.foundation.layout.Spacer(Modifier.height(14.dp))
            androidx.compose.foundation.Canvas(Modifier.width(72.dp).height(1.dp)) {
                val half = size.width / 2 * seg(t, 0.5f, 0.74f)
                drawRect(c.border, androidx.compose.ui.geometry.Offset(size.width / 2 - half, 0f), androidx.compose.ui.geometry.Size(half * 2, size.height.coerceAtLeast(1f)))
            }
        }
        androidx.compose.material3.Text(
            "almost", Modifier.align(Alignment.BottomCenter).padding(bottom = 56.dp).graphicsLayer { alpha = seg(t, 0.55f, 0.8f) },
            color = c.textDim, fontSize = androidx.compose.ui.unit.TextUnit(15f, androidx.compose.ui.unit.TextUnitType.Sp), fontFamily = app.cl0udly.ui.theme.MarkFamily, letterSpacing = androidx.compose.ui.unit.TextUnit(app.cl0udly.ui.theme.MarkTracking.toFloat(), androidx.compose.ui.unit.TextUnitType.Em),
        )
    }
}
