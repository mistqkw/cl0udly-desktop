package app.cl0udly.ui.kit

import app.cl0udly.ui.theme.Mo

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.input.pointer.PointerIcon
import androidx.compose.ui.input.pointer.pointerHoverIcon
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.cl0udly.ui.theme.Oc

/** What the agent is doing: the indicator's look and label depend on it (same list as on the phone). */
enum class Work(val label: String) {
    Think("Thinking"), Read("Reading files"), Write("Writing"), Edit("Editing code"),
    Run("Running a command"), Search("Searching"), Web("Browsing the web"), Plan("Planning"), Wait("Waiting for the provider"), Other("Working"),
}

@Composable
fun Txt(
    text: String,
    modifier: Modifier = Modifier,
    size: TextUnit = 15.sp,
    color: Color = Oc.c.text,
    weight: FontWeight? = null,
    family: FontFamily? = null,
    maxLines: Int = Int.MAX_VALUE,
    align: TextAlign? = null,
    lineHeight: TextUnit = TextUnit.Unspecified,
    italic: Boolean = false,
    /** User or agent text: shown as it is, never translated. */
    raw: Boolean = false,
) {
    Text(
        if (raw) text else app.cl0udly.data.I18n.t(text), modifier = modifier, color = color, fontSize = size, fontWeight = weight, fontFamily = family ?: Oc.body,
        fontStyle = if (italic) androidx.compose.ui.text.font.FontStyle.Italic else null,
        maxLines = maxLines, overflow = TextOverflow.Ellipsis, textAlign = align, lineHeight = lineHeight,
    )
}

/** A click with a short press (scale and fade, ~100 ms) and a hand cursor. */
fun Modifier.tap(enabled: Boolean = true, scale: Float = 0.97f, onClick: () -> Unit): Modifier = composed {
    val source = remember { MutableInteractionSource() }
    val pressed by source.collectIsPressedAsState()
    val s by animateFloatAsState(if (pressed && enabled) scale else 1f, tween(Mo.TAP, easing = Mo.Out), label = "press")
    this.graphicsLayer { scaleX = s; scaleY = s }
        .pointerHoverIcon(if (enabled) PointerIcon.Hand else PointerIcon.Default)
        .clickable(source, null, enabled = enabled, onClick = onClick)
}

/** A row or button with Claude's hover: a flat tint, no ripple. */
fun Modifier.hoverTap(shape: Shape, selected: Boolean = false, enabled: Boolean = true, onClick: () -> Unit): Modifier = composed {
    val c = Oc.c
    val source = remember { MutableInteractionSource() }
    val hovered by source.collectIsHoveredAsState()
    val a by animateFloatAsState(if (selected) 1f else if (hovered && enabled) 0.6f else 0f, tween(Mo.TAP, easing = Mo.Out), label = "hover")
    // a press sinks a touch and springs back, like on the phone
    val pressed by source.collectIsPressedAsState()
    val s by animateFloatAsState(
        if (pressed && enabled) 0.97f else 1f,
        if (pressed) androidx.compose.animation.core.spring(1f, 1500f) else tween(app.cl0udly.ui.theme.Mo.TAP, easing = app.cl0udly.ui.theme.Mo.Out),
        label = "press",
    )
    this.graphicsLayer { scaleX = s; scaleY = s }
        .clip(shape)
        .background(c.surfaceHigh.copy(alpha = a), shape)
        .hoverable(source)
        .pointerHoverIcon(if (enabled) PointerIcon.Hand else PointerIcon.Default)
        .clickable(source, null, enabled = enabled, onClick = onClick)
}

/** Line icons on a 24 grid, drawn with a 1.6 stroke like the ones in Claude desktop. */
enum class Ic(val d: String, val fill: Boolean = false) {
    Plus("M12 5v14M5 12h14"),
    Volume("M11 5 6 9H3v6h3l5 4V5zM15.5 8.5a5 5 0 0 1 0 7M18.5 5.5a9 9 0 0 1 0 13"),
    ArrowDown("M12 5v14M6 13l6 6 6-6"),
    Search("M10.5 4a6.5 6.5 0 1 1 0 13 6.5 6.5 0 0 1 0-13zM15.5 15.5 20 20"),
    Sidebar("M4 5h16v14H4zM9.5 5v14"),
    Menu("M4 7h16M4 12h16M4 17h10"),
    Back("M14.5 6 8.5 12l6 6"),
    Forward("M9.5 6l6 6-6 6"),
    // a speech bubble shaped like the mascot's cloud, as on the phone
    Chat("M7 18H6a4 4 0 0 1-.6-7.95A5 5 0 0 1 12 6.2a4.6 4.6 0 0 1 7.6 3.9A4 4 0 0 1 18 18h-6l-4 3z"),
    Code("M9 8l-4 4 4 4M15 8l4 4-4 4M13.5 5l-3 14"),
    Folder("M3.5 7.5A1.5 1.5 0 0 1 5 6h4l2 2h8a1.5 1.5 0 0 1 1.5 1.5v8A1.5 1.5 0 0 1 19 19H5a1.5 1.5 0 0 1-1.5-1.5z"),
    Box("M4 8l8-4 8 4v8l-8 4-8-4zM4 8l8 4 8-4M12 12v8"),
    Sliders("M5 7h9M18 7h1M5 17h3M12 17h7M14 5v4M8 15v4"),
    More("M6 12h0.01M12 12h0.01M18 12h0.01"),
    Settings("M12 9a3 3 0 1 1 0 6 3 3 0 0 1 0-6zM12 3v2.5M12 18.5V21M3 12h2.5M18.5 12H21M5.6 5.6l1.8 1.8M16.6 16.6l1.8 1.8M5.6 18.4l1.8-1.8M16.6 7.4l1.8-1.8"),
    ArrowUp("M12 19V5M6 11l6-6 6 6"),
    Stop("M8 8h8v8H8z", fill = true),
    Close("M6 6l12 12M18 6 6 18"),
    Chevron("M8 10l4 4 4-4"),
    ChevronRight("M10 8l4 4-4 4"),
    Copy("M8 8h11v11H8zM5 15V5h10"),
    Check("M5 12.5l4.5 4.5L19 7.5"),
    Undo("M3 7v6h6M21 17a9 9 0 0 0-15-6.7L3 13"),
    Clock("M12 3a9 9 0 1 0 0 18a9 9 0 1 0 0-18zM12 7v5l3 2"),
    Flag("M5 21V4M5 4h12l-2.5 4.5L17 13H5z"),
    ChatOff("M7 18H6a4 4 0 0 1-.6-7.95A5 5 0 0 1 12 6.2a4.6 4.6 0 0 1 7.6 3.9A4 4 0 0 1 18 18h-6l-4 3zM3 3l18 18"),
    Crop("M6 2v14a2 2 0 0 0 2 2h14M18 22V8a2 2 0 0 0-2-2H2"),
    Retry("M19 12a7 7 0 1 1-2.05-4.95M19 4.5v3.5h-3.5"),
    Trash("M5 7h14M10 7V5h4v2M7 7l1 12h8l1-12"),
    Edit("M5 19h4l10-10-4-4L5 15zM13 7l4 4"),
    Terminal("M5 7l5 5-5 5M12 17h7"),
    Globe("M12 3.5a8.5 8.5 0 1 1 0 17 8.5 8.5 0 0 1 0-17zM3.5 12h17M12 3.5c2.5 2.3 3.5 5.1 3.5 8.5s-1 6.2-3.5 8.5c-2.5-2.3-3.5-5.1-3.5-8.5s1-6.2 3.5-8.5z"),
    File("M7 3.5h7l4 4V20.5H7zM14 3.5v4h4"),
    Bulb("M9 17h6M10 20h4M12 3.5a5.5 5.5 0 0 0-3 10.1V15h6v-1.4a5.5 5.5 0 0 0-3-10.1z"),
    Sun("M12 8a4 4 0 1 1 0 8 4 4 0 0 1 0-8zM12 2.5v2M12 19.5v2M2.5 12h2M19.5 12h2"),
    Server("M4 5h16v6H4zM4 13h16v6H4zM7.5 8h0.01M7.5 16h0.01"),
    Key("M8 11a4 4 0 1 1 0 0.01M11 12h9M17 12v3M20 12v2"),
    Info("M12 3.5a8.5 8.5 0 1 1 0 17 8.5 8.5 0 0 1 0-17zM12 11v5M12 8h0.01"),
    User("M12 4a4 4 0 1 1 0 8 4 4 0 0 1 0-8zM4.5 20a7.5 7.5 0 0 1 15 0"),
    Palette("M12 3.5a8.5 8.5 0 0 0 0 17c1.2 0 1.6-.9 1.2-1.8-.5-1-.1-2.2 1.3-2.2H17a3.5 3.5 0 0 0 3.5-3.5c0-5.2-3.8-9.5-8.5-9.5zM8 10h0.01M12 7.5h0.01M16 10h0.01"),
    Home("M4 11l8-6.5 8 6.5M6 9.5V19.5h12V9.5M10 19.5v-5h4v5"),
    Download("M12 4v11M7.5 10.5 12 15l4.5-4.5M5 19.5h14"),
    Image("M4 5h16v14H4zM4 16l4.5-4.5 4 4 2.5-2.5 5 5M15.5 8.5h0.01"),
    Chart("M5 20v-6M12 20V5M19 20v-10"),
    Sections("M5 3h14a2 2 0 0 1 2 2v4a2 2 0 0 1-2 2H5a2 2 0 0 1-2-2V5a2 2 0 0 1 2-2zM5 13h14a2 2 0 0 1 2 2v4a2 2 0 0 1-2 2H5a2 2 0 0 1-2-2v-4a2 2 0 0 1 2-2z"),
    Diff("M12 4.5v8M8 8.5h8M8 18.5h8"),
    Gauge("M4.5 17a8.5 8.5 0 1 1 15 0M12 13l4-4.5"),
    Pin("M9 4h6l-1 5 3 3H7l3-3zM12 12v8"),
    Archive("M4 5h16v4H4zM5.5 9v10h13V9M10 13h4"),
    Fork("M7 4v5a3 3 0 0 0 3 3h4a3 3 0 0 1 3 3v5M17 4v4M7 20v-4"),
    Play("M8 5.5v13l10.5-6.5z"),
    Pause("M8.5 5.5v13M15.5 5.5v13"),
    Expand("M14 4h6v6M10 20H4v-6M20 4l-7 7M4 20l7-7"),
    Share("M12 15V4M7.5 8.5 12 4l4.5 4.5M5 13v6.5h14V13"),
    Layers("M12 4l8.5 4.5L12 13 3.5 8.5zM3.5 13 12 17.5l8.5-4.5"),
    Lock("M6 11h12v9H6zM8.5 11V8a3.5 3.5 0 0 1 7 0v3"),
    Bell("M6 16V11a6 6 0 0 1 12 0v5l1.5 2h-15zM10 20.5h4"),
    Return("M19 6v5a3 3 0 0 1-3 3H5.5M9.5 10 5.5 14l4 4"),
    Mic("M12 4a2.5 2.5 0 0 1 2.5 2.5v5a2.5 2.5 0 0 1-5 0v-5A2.5 2.5 0 0 1 12 4zM6.5 11.5a5.5 5.5 0 0 0 11 0M12 17v3"),
    Slash("M15 4 9 20"),
    Phone("M8 3.5h8v17H8zM11 17.5h2"),
    At("M12 8.5a3.5 3.5 0 1 0 0 7 3.5 3.5 0 0 0 0-7zM15.5 12v1.5a2.5 2.5 0 0 0 5 0V12a8.5 8.5 0 1 0-3.3 6.7"),
    Minus("M6 12h12"),
    Square("M6.5 6.5h11v11h-11z"),
    Cloud("M7 18h10a4 4 0 0 0 .6-7.95A5.5 5.5 0 0 0 7 9.5 4.25 4.25 0 0 0 7 18z"),
}

/**
 * The winter set, as on the phone: the same line and soft fill, but winter things in place of the everyday ones
 * (a snowflake in the bubble and the lens, a fir tree in the code brackets and on the send arrow, a bobble hat,
 * a jingle bell, a snow globe). Icons without a winter twin stay as they are.
 */
private val WINTER = mapOf(
    Ic.Chat to "M7 18H6a4 4 0 0 1-.6-7.95A5 5 0 0 1 12 6.2a4.6 4.6 0 0 1 7.6 3.9A4 4 0 0 1 18 18h-6l-4 3zM12.4 9.7L12.4 15.5M14.91 11.15L9.89 14.05M14.91 14.05L9.89 11.15",
    Ic.Search to "M10.5 4a6.5 6.5 0 1 1 0 13 6.5 6.5 0 0 1 0-13zM15.5 15.5 20 20M10.5 7.5L10.5 13.5M13.1 9L7.9 12M13.1 12L7.9 9",
    Ic.Code to "M9 8l-4 4 4 4M15 8l4 4-4 4M12 7l2 3h-4zM12 9.6l2.6 3.9H9.4zM12 13.5v2.5",
    Ic.Plus to "M12 4L12 20M12 6.72L10.42 5.19M12 6.72L13.58 5.19M12 17.28L13.58 18.81M12 17.28L10.42 18.81M4 12L20 12M6.72 12L5.19 13.58M6.72 12L5.19 10.42M17.28 12L18.81 10.42M17.28 12L18.81 13.58",
    Ic.Close to "M6 6L18 18M8.04 8.04L5.84 8.07M8.04 8.04L8.07 5.84M15.96 15.96L18.16 15.93M15.96 15.96L15.93 18.16M18 6L6 18M15.96 8.04L15.93 5.84M15.96 8.04L18.16 8.07M8.04 15.96L8.07 18.16M8.04 15.96L5.84 15.93",
    Ic.ArrowUp to "M12 20V5M6 11l6-6 6 6M7.5 16l4.5-4.5 4.5 4.5",
    Ic.Mic to "M12 4a2.5 2.5 0 0 1 2.5 2.5v5a2.5 2.5 0 0 1-5 0v-5A2.5 2.5 0 0 1 12 4zM6.5 11.5a5.5 5.5 0 0 0 11 0M12 17v3M18.6 3.2L18.6 7.2M20.33 4.2L16.87 6.2M20.33 6.2L16.87 4.2",
    Ic.Image to "M4 5h16v14H4zM4 16l4.5-4.5 4 4 2.5-2.5 5 5M15.5 6.8L15.5 10.8M17.23 7.8L13.77 9.8M17.23 9.8L13.77 7.8",
    Ic.Cloud to "M7 15h10a4 4 0 0 0 .6-7.95A5.5 5.5 0 0 0 7 6.5 4.25 4.25 0 0 0 7 15zM9 17.7L9 21.3M10.56 18.6L7.44 20.4M10.56 20.4L7.44 18.6M15 17.7L15 21.3M16.56 18.6L13.44 20.4M16.56 20.4L13.44 18.6",
    Ic.Bell to "M12 5.5a7 7 0 1 0 0 14a7 7 0 1 0 0-14zM5.5 12.5h13M12 15.2v4.3M10.2 5.7V4.3a1.8 1.8 0 0 1 3.6 0v1.4",
    Ic.User to "M12 5a3.6 3.6 0 1 1 0 7.2 3.6 3.6 0 0 1 0-7.2zM8.4 8.4a3.6 3.6 0 0 1 7.2 0zM8 8.6h8M12 2.3a1 1 0 1 0 0 2a1 1 0 1 0 0-2zM4.5 20a7.5 7.5 0 0 1 15 0",
    Ic.Globe to "M12 2.5a7.5 7.5 0 1 0 0 15a7.5 7.5 0 1 0 0-15zM7.5 21.5h9l-1.6-4.3h-5.8zM12 6.5l2.6 4.2H9.4zM12 9.5l3.2 4.5H8.8zM12 14v1.8",
    Ic.Home to "M4 11l8-6.5 8 6.5M6 9.5V19.5h12V9.5M10 19.5v-5h4v5M15.5 7.3V4.5h2.2v4.6",
)
private val winterParsed = HashMap<Ic, androidx.compose.ui.graphics.Path>()
private val winterBodies = HashMap<Ic, androidx.compose.ui.graphics.Path?>()

private val parsed = HashMap<Ic, androidx.compose.ui.graphics.Path>()
private val bodies = HashMap<Ic, androidx.compose.ui.graphics.Path?>()

/** The closed shapes of an icon (its sub-paths ending in "z"): they get the soft fill. */
private fun bodyOf(d: String): androidx.compose.ui.graphics.Path? {
    val closed = Regex("""[Mm][^Mm]*""").findAll(d).map { it.value.trim() }.filter { it.endsWith("z", true) }.joinToString(" ")
    return closed.takeIf { it.isNotEmpty() }?.let { PathParser().parsePathString(it).toPath() }
}

/**
 * cl0udly's icons, as on the phone: a rounded line, and every closed shape (a folder, a page, a bubble)
 * carries a soft fill of the same color behind it, so the set reads as ours rather than a stock outline set.
 */
@Composable
fun Icon(ic: Ic, size: Dp = 18.dp, color: Color = Oc.c.text, modifier: Modifier = Modifier, stroke: Float = 1.6f) {
    val draw: androidx.compose.ui.graphics.drawscope.DrawScope.(Color) -> Unit = { col ->
        val winter = if (app.cl0udly.ui.Winter.icons) WINTER[ic] else null
        val path = if (winter != null) winterParsed.getOrPut(ic) { PathParser().parsePathString(winter).toPath() } else parsed.getOrPut(ic) { PathParser().parsePathString(ic.d).toPath() }
        val body = if (winter != null) winterBodies.getOrPut(ic) { bodyOf(winter) } else bodies.getOrPut(ic) { if (ic.fill) null else bodyOf(ic.d) }
        scale(this.size.width / 24f, pivot = androidx.compose.ui.geometry.Offset.Zero) {
            if (ic.fill) drawPath(path, col)
            else {
                body?.let { drawPath(it, col.copy(alpha = col.alpha * 0.16f)) }
                drawPath(path, col, style = Stroke(stroke, cap = StrokeCap.Round, join = StrokeJoin.Round))
            }
        }
    }
    Canvas(modifier.size(size)) { draw(this, color) }
}

/** A square icon button (Claude desktop: 32 px, 8 px radius, flat hover). */
@Composable
fun IconButton(ic: Ic, onClick: () -> Unit, modifier: Modifier = Modifier, size: Dp = 32.dp, icon: Dp = 18.dp, tint: Color = Oc.c.textDim, selected: Boolean = false) {
    Box(modifier.size(size).hoverTap(Oc.round(8.dp), selected, onClick = onClick), contentAlignment = Alignment.Center) {
        Icon(ic, icon, tint)
    }
}
