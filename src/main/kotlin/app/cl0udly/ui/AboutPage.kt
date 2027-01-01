package app.cl0udly.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import app.cl0udly.Graph
import app.cl0udly.data.Desktop
import app.cl0udly.data.I18n
import app.cl0udly.ui.cloud.MiniCloudIcon
import app.cl0udly.ui.cloud.MiniMood
import app.cl0udly.ui.kit.Txt
import app.cl0udly.ui.kit.hoverTap
import app.cl0udly.ui.theme.MarkFamily
import app.cl0udly.ui.theme.MarkTracking
import app.cl0udly.ui.theme.Mo
import app.cl0udly.ui.theme.Oc
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/** Settings, About: the same page as on the phone, the name large and the workshop's sign at the very end. */
@Composable
internal fun AboutPage() {
    val c = Oc.c
    @Composable fun link(title: String, url: String, last: Boolean = false) = SettingRow(title, last = last) { Button("Open", primary = false) { Desktop.open(url) } }
    Row(Modifier.fillMaxWidth().padding(end = 24.dp), verticalAlignment = Alignment.CenterVertically) {
        BigName(Modifier.weight(1f))
        MiniCloudIcon(72.dp, MiniMood.Idle)
    }
    Spacer(Modifier.height(8.dp))
    Txt(I18n.t("Version") + " $APP_VERSION, OpenCode ${Graph.runtime.version}", size = 14.sp, color = c.textDim)
    Spacer(Modifier.height(26.dp))
    Txt("No server in the middle", size = 22.sp, weight = FontWeight.SemiBold, family = Oc.heading)
    Spacer(Modifier.height(6.dp))
    Txt(
        "Chats, files and keys are kept on this computer. A message goes straight to the provider of the model you picked. We see none of it.",
        size = 15.sp, color = c.textDim, lineHeight = 22.sp,
    )
    Spacer(Modifier.height(26.dp))
    Group("Where to find us") {
        link("Website", "https://almost-apps.vercel.app/en/download/cl0udly")
        link("Telegram channel", "https://t.me/almost_offi")
        link("Source on GitHub", "https://github.com/mistqkw/cl0udly-desktop")
        link("Support cl0udly", "https://github.com/sponsors/mistqkw")
        link("OpenCode documentation", "https://opencode.ai/docs")
        SettingRow("Data", app.cl0udly.data.Paths.data.absolutePath, last = true) { Button("Open", primary = false) { openFolder(app.cl0udly.data.Paths.data.absolutePath) } }
    }
    Spacer(Modifier.height(24.dp))
    Txt("Licences", size = 14.sp, color = c.textDim, weight = FontWeight.Medium)
    Spacer(Modifier.height(8.dp))
    Txt("cl0udly is free software under the GNU GPL, version 3 or later. It comes with no warranty. An unofficial client for OpenCode (MIT). Speech is recognized by tinyasr (Apache 2.0) with Silero VAD (MIT). The fonts typ0, Source Serif 4 and JetBrains Mono are under the SIL Open Font License.", size = 14.sp, color = c.textDim, lineHeight = 21.sp)
    Row(Modifier.fillMaxWidth().padding(top = 30.dp), horizontalArrangement = Arrangement.Center) { MadeByAlmost { Desktop.open("https://almost-apps.vercel.app/en") } }
}

/** "cl0udly", its letters rising one after another as the page opens; a click turns the zero over like a coin. */
@Composable
private fun BigName(modifier: Modifier = Modifier) {
    val c = Oc.c
    val scope = rememberCoroutineScope()
    val word = "cl0udly"
    val rise = remember { List(word.length) { Animatable(if (Mo.enabled) 0f else 1f) } }
    val coin = remember { Animatable(0f) }
    LaunchedEffect(Unit) { rise.forEachIndexed { i, a -> launch { a.animateTo(1f, tween(Mo.SCREEN, delayMillis = 28 * i, easing = Mo.Out)) } } }
    Column(modifier) {
        Row(Modifier.clickable(remember { androidx.compose.foundation.interaction.MutableInteractionSource() }, null) {
            if (Mo.enabled && !coin.isRunning) scope.launch { coin.animateTo(360f, spring(0.62f, Spring.StiffnessLow)); coin.snapTo(0f) }
        }.clearAndSetSemantics { contentDescription = word }) {
            word.forEachIndexed { i, ch ->
                Text(
                    ch.toString(),
                    Modifier.graphicsLayer {
                        val k = rise[i].value
                        alpha = k; translationY = (1f - k) * 14.dp.toPx()
                        if (ch == '0') { rotationY = coin.value; cameraDistance = 10f * density }
                    },
                    color = c.text, fontSize = 56.sp, lineHeight = 62.sp, fontFamily = MarkFamily, letterSpacing = MarkTracking.em, maxLines = 1,
                )
            }
        }
    }
}

/** "made by almost", the last letter pale as in the mark itself and written last: it drops into its place. */
@Composable
internal fun MadeByAlmost(onClick: () -> Unit) {
    val c = Oc.c
    val t = remember { Animatable(if (Mo.enabled) 0f else 1f) }
    LaunchedEffect(Unit) { if (t.value < 1f) { delay(500); t.animateTo(1f, spring(0.55f, 700f)) } }
    Row(Modifier.hoverTap(CircleShape, onClick = onClick).padding(horizontal = 16.dp, vertical = 10.dp).clearAndSetSemantics { contentDescription = "made by almost" }) { // i18n-ignore
        Text("made by almos", color = c.text, fontSize = 17.sp, fontFamily = MarkFamily, letterSpacing = MarkTracking.em) // i18n-ignore
        Text(
            "t", Modifier.graphicsLayer { val k = t.value; alpha = (k * 1.4f).coerceIn(0f, 1f); translationY = -(1f - k) * 12.dp.toPx() },
            color = c.text.copy(alpha = if (c.isDark) 0.4f else 0.32f), fontSize = 17.sp, fontFamily = MarkFamily, letterSpacing = MarkTracking.em,
        )
    }
}
