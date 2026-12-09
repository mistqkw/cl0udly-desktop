package app.cl0udly.ui.mega

import app.cl0udly.ui.theme.Mo

import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.asComposeImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.min
import androidx.compose.ui.unit.sp
import app.cl0udly.Graph
import app.cl0udly.data.Chat
import app.cl0udly.data.MegaSearch
import app.cl0udly.ui.Field
import app.cl0udly.ui.Group
import app.cl0udly.ui.Head
import app.cl0udly.ui.Scrim
import app.cl0udly.ui.Segmented
import app.cl0udly.ui.SettingRow
import app.cl0udly.ui.Toggle
import app.cl0udly.ui.kit.Ic
import app.cl0udly.ui.kit.Icon
import app.cl0udly.ui.kit.Txt
import app.cl0udly.ui.kit.hoverTap
import app.cl0udly.ui.kit.tap
import app.cl0udly.ui.theme.Oc
import kotlin.math.ceil

/** Where the planet and the list go in an area of this size (the input floats at the bottom). */
class MegaGeom(val cx: Dp, val cy: Dp, val r: Dp, val listTop: Dp, val listWidth: Dp?)

fun megaGeom(w: Dp, h: Dp, top: Dp, bottom: Dp): MegaGeom {
    val inner = (h - top - bottom).coerceAtLeast(200.dp)
    return if (w >= 600.dp) {
        // wide: the planet in the middle, the cards in a column on the right running over its edge
        val r = min(inner * 0.4f, w * 0.24f).coerceAtLeast(40.dp)
        MegaGeom(w / 2, top + inner / 2, r, top + 52.dp, min(380.dp, w * 0.42f))
    } else {
        val r = min(w * 0.33f, inner * 0.22f)
        val cy = top + 70.dp + r
        MegaGeom(w / 2, cy, r, cy + r * 0.4f, null)
    }
}

private val CELL = 3.dp

/** The pixel sky: [planet] drawn every frame into a small bitmap, scaled up without smoothing. */
@Composable
fun PlanetCanvas(planet: Planet, geom: MegaGeom, modifier: Modifier = Modifier, showPlanet: Boolean = true) {
    val dens = LocalDensity.current
    val cellPx = with(dens) { CELL.toPx() }
    var size by remember { mutableStateOf(IntSize.Zero) }
    var bmp by remember { mutableStateOf<org.jetbrains.skia.Bitmap?>(null) }
    var bytes by remember { mutableStateOf(ByteArray(0)) }
    var frame by remember { mutableLongStateOf(0L) }
    LaunchedEffect(size, geom) {
        if (size.width == 0) return@LaunchedEffect
        val cols = ceil(size.width / cellPx).toInt(); val rows = ceil(size.height / cellPx).toInt()
        planet.resize(cols, rows)
        with(dens) { planet.ax = geom.cx.toPx() / cellPx; planet.ay = geom.cy.toPx() / cellPx; planet.ar = geom.r.toPx() / cellPx }
        if (bmp?.width != cols || bmp?.height != rows) {
            bmp = org.jetbrains.skia.Bitmap().apply { allocN32Pixels(cols, rows, true) }
            bytes = ByteArray(cols * rows * 4)
        }
    }
    LaunchedEffect(planet) {
        var last = 0L
        while (true) {
            withFrameNanos { now ->
                val dt = if (last == 0L) 0f else ((now - last) / 1e9f).coerceAtMost(0.05f)
                last = now
                val b = bmp ?: return@withFrameNanos
                if (planet.w != b.width || planet.h != b.height) return@withFrameNanos
                planet.step(dt)
                planet.render(System.currentTimeMillis(), showPlanet)
                // ARGB ints into the bitmap's BGRA bytes
                val src = planet.buf; val out = bytes
                var j = 0
                for (v in src) {
                    out[j] = (v and 0xFF).toByte(); out[j + 1] = ((v shr 8) and 0xFF).toByte()
                    out[j + 2] = ((v shr 16) and 0xFF).toByte(); out[j + 3] = 0xFF.toByte()
                    j += 4
                }
                b.installPixels(b.imageInfo, out, b.rowBytes)
                frame = now
            }
        }
    }
    Box(modifier.fillMaxSize().onSizeChanged { size = it }.drawBehind {
        frame
        val b = bmp ?: return@drawBehind
        drawImage(
            b.asComposeImageBitmap(), IntOffset.Zero, IntSize(b.width, b.height),
            dstSize = IntSize((b.width * cellPx).toInt(), (b.height * cellPx).toInt()), filterQuality = FilterQuality.None,
        )
    })
}

/** Starts the intro once for a search shown on screen, and points Earth at the newest page. */
@Composable
private fun rememberMegaPlanet(id: String, sites: List<MegaSearch.Site>, live: Boolean): Planet {
    val planet = remember(id) { Planet() }
    val anim = Graph.prefs.megaAnim
    LaunchedEffect(id, live) {
        if (!live) { if (planet.mode == Planet.Mode.Idle) planet.run(); planet.rest(); return@LaunchedEffect }
        if (planet.mode == Planet.Mode.Idle || planet.mode == Planet.Mode.Rest) {
            if (anim == "off") planet.run()
            else { planet.startIntro(full = anim == "full" && MegaSearch.introsPlayed == 0); MegaSearch.introsPlayed++ }
        }
    }
    val run = MegaSearch.runs[id]
    val current = sites.lastOrNull { it.search == null && !it.failed && run?.skipped?.containsKey(it.host) != true }
    LaunchedEffect(current?.key) {
        planet.zoomTarget = 1f
        current?.place?.let { planet.turnTo(it.lat, it.lon) }
    }
    // something was found on this page: lean in closer to where it is
    LaunchedEffect(current?.key, current?.found != null) {
        if (live && current?.found != null && current.place != null) planet.zoomTarget = 1.9f
    }
    planet.speedTarget = if (run?.phase == MegaSearch.Phase.Paused) 0f else 1f
    planet.marks = sites.filter { it.place != null && run?.skipped?.containsKey(it.host) != true }
        .map { Planet.Mark(it.place!!.lat, it.place.lon, live && it === current) }
    return planet
}

/** What the chat is while it searches: the planet, the numbers, a card per page. */
@Composable
fun MegaScene(id: String, chat: Chat, topPad: Dp, bottomPad: Dp) {
    val run = MegaSearch.runs[id] ?: return
    val sites by remember(chat) { derivedStateOf { MegaSearch.sites(chat, run.started) } }
    val planet = rememberMegaPlanet(id, sites, live = true)
    val showPlanet = Graph.prefs.megaAnim != "off"
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val g = megaGeom(maxWidth, maxHeight, topPad, bottomPad)
        PlanetCanvas(planet, g, showPlanet = showPlanet)
        // a click on the sky skips the flight
        Box(Modifier.fillMaxSize().tap(enabled = !planet.introDone, scale = 1f) { planet.skipIntro() })
        Row(Modifier.fillMaxWidth().padding(top = topPad, start = 20.dp, end = 16.dp), verticalAlignment = Alignment.Top) {
            MegaHud(id, chat, run, Modifier.weight(1f))
            MegaPauseButton(id)
        }
        val list = sites.asReversed()
        val listTop = if (showPlanet) g.listTop else topPad + 56.dp
        LazyColumn(
            (if (g.listWidth != null) Modifier.align(Alignment.TopEnd).padding(end = 16.dp).width(g.listWidth) else Modifier.fillMaxWidth().padding(horizontal = 16.dp))
                .fillMaxSize().graphicsLayer { alpha = if (planet.introDone || !showPlanet) 1f else 0f },
            contentPadding = PaddingValues(top = listTop, bottom = bottomPad + 24.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            items(list, key = { it.key }) { s ->
                val i = list.indexOf(s)
                SiteCard(id, s, run, compactByDefault = i >= (if (g.listWidth != null) 3 else 2), Modifier.animateItem())
            }
            if (list.isEmpty()) item("wait") {
                Txt("Looking for the first pages…", Modifier.padding(start = 4.dp, top = 6.dp), size = 15.sp, color = Oc.c.textDim)
            }
        }
    }
}

/** After the search: the planet at rest behind the chat; the chat starts under it and scrolls over it. */
@Composable
fun MegaBackdrop(id: String, chat: Chat, topPad: Dp, bottomPad: Dp, onBand: (Dp) -> Unit) {
    val run = MegaSearch.run(id) ?: return
    val sites by remember(chat) { derivedStateOf { MegaSearch.sites(chat, run.started) } }
    val planet = rememberMegaPlanet(id, sites, live = false)
    if (Graph.prefs.megaAnim == "off") { onBand(0.dp); return }
    BoxWithConstraints(Modifier.fillMaxSize()) {
        // here the planet always sits above the chat column, the way it does on a phone
        val r = min(maxWidth * 0.2f, maxHeight * 0.2f).coerceAtLeast(60.dp)
        val g = MegaGeom(maxWidth / 2, topPad + 40.dp + r, r, 0.dp, null)
        LaunchedEffect(g.cy, g.r) { onBand(g.cy + g.r * 0.6f - topPad) }
        PlanetCanvas(planet, g)
    }
}

@Composable
private fun MegaHud(id: String, chat: Chat, run: MegaSearch.Run, modifier: Modifier) {
    val c = Oc.c
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(id) { while (true) { kotlinx.coroutines.delay(1000); now = System.currentTimeMillis() } }
    val pages by remember(chat) { derivedStateOf { MegaSearch.sites(chat, run.started).count { it.search == null } } }
    val tokens by remember(chat) { derivedStateOf { MegaSearch.tokens(chat, run.started) } }
    fun clock(ms: Long): String { val s = ms / 1000; return if (s >= 3600) "%d:%02d:%02d".format(s / 3600, s / 60 % 60, s % 60) else "%d:%02d".format(s / 60, s % 60) }
    val tl = MegaSearch.timeLimitMs; val kl = MegaSearch.tokenLimit
    fun k(n: Long) = if (n >= 1_000_000) "%.1fM".format(n / 1e6) else "${n / 1000}k"
    Column(modifier) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Txt("Mega search", size = 15.sp, weight = FontWeight.Medium)
            Txt("  beta", size = 13.sp, color = c.textDim)
            if (run.phase == MegaSearch.Phase.Paused) Txt("   paused", size = 13.sp, color = c.warn)
        }
        @OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
        FlowRow(Modifier.padding(top = 2.dp), horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            Txt(clock(run.elapsed(now)) + (if (tl == Long.MAX_VALUE) "" else " of " + clock(tl)), size = 13.sp, color = c.accent, family = Oc.mono, raw = true)
            Txt("$pages of ${MegaSearch.siteLimit} sites", size = 13.sp, color = c.accent, family = Oc.mono)
            Txt(k(tokens) + (if (kl == Long.MAX_VALUE) " tokens" else " of ${k(kl)} tokens"), size = 13.sp, color = c.accent, family = Oc.mono)
        }
        val p = Graph.prefs
        val model = p.megaModel.takeIf { it.contains('/') }?.let { k -> Graph.hub.picks.firstOrNull { it.key == k }?.label } ?: Graph.hub.pick?.label ?: p.modelId
        Txt(model, Modifier.padding(top = 2.dp), size = 13.sp, color = c.textDim, maxLines = 1, raw = true)
    }
}

private val CARD_BG = Color(0xE6F3F4F6)
private val CARD_TEXT = Color(0xFF121418)
private val CARD_DIM = Color(0xFF5B616A)
private val CARD_LINE = Color(0x1F121418)

/** One page: white and a little see-through over the planet, the text itself solid. */
@Composable
private fun SiteCard(id: String, s: MegaSearch.Site, run: MegaSearch.Run, compactByDefault: Boolean, modifier: Modifier) {
    var open by remember(s.key) { mutableStateOf<Boolean?>(null) }
    val compact = !(open ?: !compactByDefault)
    val skipped = run.skipped.containsKey(s.host)
    val shape = RoundedCornerShape(12.dp)
    // a new card slides in from the right
    val inX = remember(s.key) { Animatable(if (Graph.prefs.megaAnim == "off") 0f else 1f) }
    LaunchedEffect(s.key) { inX.animateTo(0f, tween(Mo.SMALL, easing = Mo.Out)) }
    Column(
        modifier.fillMaxWidth().graphicsLayer { translationX = inX.value * 48.dp.toPx(); alpha = (1f - inX.value) * (if (skipped) 0.55f else 1f) }
            .clip(shape).background(CARD_BG).border(1.dp, CARD_LINE, shape)
            .tap(scale = 1f) { open = compact }
            .animateContentSize(tween(Mo.SMALL, easing = Mo.Out)).padding(horizontal = 14.dp, vertical = if (compact) 9.dp else 12.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(20.dp).clip(RoundedCornerShape(5.dp)).background(CARD_TEXT), contentAlignment = Alignment.Center) {
                if (s.search != null) Icon(Ic.Search, 13.dp, Color(0xFFF3F4F6))
                else Txt(s.host.first().uppercase(), size = 11.sp, color = Color(0xFFF3F4F6), family = Oc.mono, raw = true)
            }
            Spacer(Modifier.width(9.dp))
            Txt(if (s.search != null) "Search" else s.host, Modifier.weight(1f, fill = false), size = 15.sp, color = CARD_TEXT, weight = FontWeight.SemiBold, maxLines = 1, raw = s.search == null)
            s.place?.let { Spacer(Modifier.width(8.dp)); Txt(it.city, size = 13.sp, color = CARD_DIM, maxLines = 1, raw = true) }
            Spacer(Modifier.weight(1f))
            val sec = ((s.at - run.started).coerceAtLeast(0) / 1000)
            Txt("%d:%02d".format(sec / 60, sec % 60), size = 12.sp, color = CARD_DIM, family = Oc.mono, raw = true)
        }
        if (!compact) {
            val status = when {
                skipped -> "Skipped. It won't open ${s.host} again in this search."
                s.search != null -> (if (s.running) "Searching: " else "Searched: ") + s.search
                s.failed -> "Couldn't open this page"
                s.running -> "Opening ${s.url.removePrefix("https://").removePrefix("http://").take(80)}"
                else -> "Read: " + (s.title ?: s.url.removePrefix("https://").removePrefix("http://").take(80))
            }
            Txt(status, Modifier.padding(top = 6.dp), size = 14.sp, color = CARD_DIM, lineHeight = 19.sp, maxLines = 3, raw = !skipped)
            if (!skipped) s.found?.let { Txt(it, Modifier.padding(top = 4.dp), size = 14.sp, color = CARD_TEXT, lineHeight = 19.sp, raw = true) }
            if (!skipped && s.search == null && !s.running && MegaSearch.searching(id)) Row(Modifier.padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                CardButton("Skip site") { MegaSearch.skip(id, s.host) }
                val deeper = run.deeper.containsKey(s.url)
                CardButton(if (deeper) "Next up" else "Go deeper", on = deeper) { if (!deeper) MegaSearch.deeper(id, s.url) }
                val kept = run.kept.containsKey(s.host)
                CardButton(if (kept) "Remembered" else "Remember", on = kept) { if (!kept) MegaSearch.keep(id, s.host) }
            }
        }
    }
}

@Composable
private fun CardButton(text: String, on: Boolean = false, onClick: () -> Unit) {
    val shape = RoundedCornerShape(8.dp)
    Box(
        Modifier.clip(shape).then(if (on) Modifier.background(CARD_TEXT) else Modifier.border(1.dp, CARD_LINE, shape))
            .tap(onClick = onClick).padding(horizontal = 10.dp, vertical = 6.dp),
    ) { Txt(text, size = 13.sp, color = if (on) Color(0xFFF3F4F6) else CARD_TEXT, weight = FontWeight.Medium) }
}

/** Turning while it searches (click to pause), a play mark while paused. */
@Composable
fun MegaPauseButton(id: String) {
    val c = Oc.c
    val run = MegaSearch.runs[id] ?: return
    val paused = run.phase == MegaSearch.Phase.Paused
    val turn = androidx.compose.animation.core.rememberInfiniteTransition(label = "megaSpin")
        .animateFloat(0f, 360f, androidx.compose.animation.core.infiniteRepeatable(tween(900, easing = androidx.compose.animation.core.LinearEasing)), label = "a")
    Box(
        Modifier.size(40.dp).clip(CircleShape).background(c.surfaceHigh.copy(alpha = 0.8f)).border(1.dp, c.border, CircleShape)
            .hoverTap(CircleShape) { if (paused) MegaSearch.resumeSearch(id) else MegaSearch.pause(id) },
        contentAlignment = Alignment.Center,
    ) {
        if (paused) Icon(Ic.Play, 16.dp, c.text)
        else Box(Modifier.size(18.dp).graphicsLayer { rotationZ = turn.value }.drawBehind {
            val st = androidx.compose.ui.graphics.drawscope.Stroke(2.dp.toPx(), cap = androidx.compose.ui.graphics.StrokeCap.Round)
            drawArc(c.border, 0f, 360f, false, style = st)
            drawArc(c.text, -90f, 90f, false, style = st)
        })
    }
}

/** The risk notice before the first Mega search; Hub.send waits for the answer. The window shakes once (Shell). */
@Composable
fun MegaConsentDialog() {
    val d = MegaSearch.consent
    val c = Oc.c
    val prefs = Graph.prefs
    var ok by remember(d) { mutableStateOf(false) }
    Scrim(d != null, { d?.complete(false) }) {
        if (d == null) return@Scrim
        val time = prefs.megaTime.toLongOrNull()?.takeIf { it > 0 }?.let { "$it min" } ?: "no time limit"
        val tokens = prefs.megaTokens.toLongOrNull()?.takeIf { it > 0 }?.let { "${it}k tokens" } ?: "no token budget"
        Column(
            Modifier.width(480.dp).clip(Oc.round(16.dp)).background(c.surface).border(1.dp, c.border, Oc.round(16.dp)).padding(22.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Txt("Before the first Mega search", size = 18.sp, weight = FontWeight.SemiBold, family = Oc.heading)
            listOf(
                "The model opens websites on its own, without asking about each one.",
                app.cl0udly.data.I18n.t("Pages can contain text written to trick the model.") + " " + app.cl0udly.data.I18n.t(if (prefs.megaActions == "read") "It only reads pages unless you allow more in settings." else "You allowed it to do more than read pages."),
                "A long search uses a lot of tokens. Your limits now: ${app.cl0udly.data.I18n.t(time)}, ${prefs.megaSites} sites, ${app.cl0udly.data.I18n.t(tokens)}.",
                "You can pause or stop at any moment and keep what it found.",
            ).forEach { Row { Txt("•", size = 15.sp, color = c.textDim); Spacer(Modifier.width(8.dp)); Txt(it, size = 15.sp, lineHeight = 21.sp) } }
            Row(Modifier.clip(Oc.round(8.dp)).hoverTap(Oc.round(8.dp)) { ok = !ok }.padding(6.dp), verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(18.dp).clip(Oc.round(4.dp)).then(if (ok) Modifier.background(c.accent) else Modifier.border(1.dp, c.textDim, Oc.round(4.dp))), contentAlignment = Alignment.Center) {
                    if (ok) Icon(Ic.Check, 14.dp, c.bg)
                }
                Spacer(Modifier.width(10.dp)); Txt("I understand", size = 15.sp)
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Txt("Change limits", Modifier.hoverTap(Oc.round(6.dp)) { d.complete(false); app.cl0udly.ui.Nav.settings = "mega" }.padding(4.dp), size = 14.sp, color = c.textDim)
                Spacer(Modifier.weight(1f))
                Box(Modifier.hoverTap(Oc.round(10.dp)) { d.complete(false) }.padding(horizontal = 14.dp, vertical = 8.dp)) { Txt("Cancel", size = 15.sp, color = c.textDim) }
                Spacer(Modifier.width(8.dp))
                Box(
                    Modifier.clip(Oc.round(10.dp)).background(if (ok) c.accent else c.surfaceHigh).hoverTap(Oc.round(10.dp), enabled = ok) { d.complete(true) }
                        .padding(horizontal = 16.dp, vertical = 8.dp),
                ) { Txt("Start search", size = 15.sp, color = if (ok) c.bg else c.textDim, weight = FontWeight.Medium) }
            }
        }
    }
}

/** Settings → Mega search. */
@Composable
fun MegaSettingsPage() {
    val c = Oc.c
    val p = Graph.prefs
    Head("Mega search", "A long web search: the model opens site after site until it has an answer or reaches your limits. The chat shows the planet and a card for each page, and you can steer it while it works. Beta.")
    Group {
        SettingRow("Show in the model menu", "Pick it there before you send.", last = true) { Toggle(p.megaEnabled) { p.megaEnabled = it; if (!it) p.megaArmed = false } }
    }
    Group("Model") {
        var open by remember { mutableStateOf(false) }
        val name = p.megaModel.takeIf { it.contains('/') }?.let { k -> Graph.hub.picks.firstOrNull { it.key == k }?.label ?: k.substringAfter('/') }
        SettingRow("Model that searches", name ?: "The one picked in the chat", last = true) {
            Box {
                Txt("Change", Modifier.hoverTap(Oc.round(8.dp)) { open = true }.padding(horizontal = 10.dp, vertical = 6.dp), size = 14.sp, color = c.textDim)
                app.cl0udly.ui.kit.Pop(open, { open = false }, app.cl0udly.ui.kit.Side.Below, width = 320.dp) {
                    app.cl0udly.ui.kit.PopItem("The one picked in the chat", checked = p.megaModel.isBlank()) { p.megaModel = ""; open = false }
                    app.cl0udly.ui.kit.PopDivider()
                    Graph.hub.picks.filter { it.key !in p.hiddenModelSet }.forEach { m ->
                        app.cl0udly.ui.kit.PopItem(m.label, sub = m.provider.name, checked = p.megaModel == m.key) { p.megaModel = m.key; open = false }
                    }
                }
            }
        }
    }
    Group("Limits") {
        SettingRow("Time") { Segmented(listOf("10" to "10 min", "30" to "30 min", "60" to "1 hour", "120" to "2 hours", "0" to "No limit"), p.megaTime) { p.megaTime = it } }
        SettingRow("Sites per search") { Segmented(listOf("10" to "10", "20" to "20", "40" to "40", "80" to "80", "200" to "200"), p.megaSites) { p.megaSites = it } }
        SettingRow("Token budget", "When it runs out, it stops and writes the report from what it has.") { Segmented(listOf("200" to "200k", "400" to "400k", "1000" to "1M", "0" to "No limit"), p.megaTokens) { p.megaTokens = it } }
        SettingRow("Directions at once", "With helpers, each follows its own lead.", last = true) { Segmented(listOf("1" to "1", "2" to "2", "3" to "3", "5" to "5"), p.megaParallel) { p.megaParallel = it } }
    }
    if (p.megaTime == "0" || p.megaTokens == "0") Txt("With no limit it runs until you stop it. Keep an eye on it.", Modifier.padding(bottom = 20.dp, start = 2.dp), size = 13.sp, color = c.warn)
    Group("What it may do") {
        SettingRow("Allowed", "Reading only is the safest: pages can contain text written to trick the model.") {
            Segmented(listOf("read" to "Read pages", "download" to "Save files", "code" to "Run commands"), p.megaActions) { p.megaActions = it }
        }
        SettingRow("Ask before short links", "bit.ly, t.co and the like wait for your yes.", last = true) { Toggle(p.megaAskLinks) { p.megaAskLinks = it } }
    }
    Group("Sites") {
        SettingRow("Never open", "One per line.") { Field(p.megaBlock, { p.megaBlock = it }, "pinterest.com", Modifier.width(260.dp), size = 14, singleLine = false) }
        SettingRow("Check first", last = true) { Field(p.megaPrefer, { p.megaPrefer = it }, "wikipedia.org", Modifier.width(260.dp), size = 14, singleLine = false) }
    }
    Group("Report") {
        SettingRow("Format") { Segmented(listOf("short" to "Short", "detailed" to "Detailed", "table" to "Comparison table"), p.megaReport) { p.megaReport = it } }
        SettingRow("Also save as a file", "A .md in the chat's folder, linked in the chat.") { Toggle(p.megaSaveFile) { p.megaSaveFile = it } }
        SettingRow("Save the key facts to memory") { Toggle(p.megaSaveMemory) { p.megaSaveMemory = it } }
        SettingRow("Notify when it's done", last = true) { Toggle(p.megaNotify) { p.megaNotify = it } }
    }
    Group("Look") {
        SettingRow("Animation", "Full plays the solar system once per start, then only the flight to Earth. Off shows the list alone.", last = !p.megaConsent) {
            Segmented(listOf("full" to "Full", "reduced" to "Reduced", "off" to "Off"), p.megaAnim) { p.megaAnim = it }
        }
        if (p.megaConsent) SettingRow("Show the risk notice again", last = true) {
            Txt("Reset", Modifier.hoverTap(Oc.round(8.dp)) { p.megaConsent = false; Graph.hub.toasts.tryEmit("The notice will show before the next search") }.padding(horizontal = 10.dp, vertical = 6.dp), size = 14.sp, color = c.textDim)
        }
    }
}
