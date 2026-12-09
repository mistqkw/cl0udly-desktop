package app.cl0udly.ui

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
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
import app.cl0udly.ui.kit.Ic
import app.cl0udly.ui.kit.Icon
import app.cl0udly.ui.kit.Txt
import app.cl0udly.ui.kit.hoverTap
import app.cl0udly.ui.theme.Mo
import app.cl0udly.ui.theme.Oc

/**
 * First launch, the same three steps as the phone's start without its installing and permissions: welcome,
 * your name and memory, an account. Shown once, under the splash, so the splash dissolves into it.
 */
@Composable
fun WelcomeHost() {
    val prefs = Graph.prefs
    var open by remember { mutableStateOf(!prefs.welcomeSeen) }
    if (!open) return
    val c = Oc.c
    var step by remember { mutableIntStateOf(0) }
    fun done(signIn: Boolean) { prefs.welcomeSeen = true; open = false; if (signIn) Nav.settings = "account" }
    Box(
        Modifier.fillMaxSize().background(c.bg).clickable(remember { MutableInteractionSource() }, null) { },
        contentAlignment = Alignment.Center,
    ) {
        Column(Modifier.width(460.dp).padding(24.dp)) {
            // a thin progress line, as on the phone; not on the welcome
            Row(Modifier.fillMaxWidth().height(3.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                if (step > 0) (1..2).forEach { i -> Box(Modifier.weight(1f).height(3.dp).clip(CircleShape).background(if (i <= step) c.text else c.border)) }
            }
            Spacer(Modifier.height(28.dp))
            AnimatedContent(step, label = "welcome", transitionSpec = {
                (fadeIn(tween(Mo.SCREEN, 60, Mo.Out)) + slideInHorizontally(tween(Mo.SCREEN, easing = Mo.Out)) { it / 10 }) togetherWith fadeOut(tween(Mo.SMALL, easing = Mo.Out))
            }) { s ->
                Column(Modifier.fillMaxWidth().height(340.dp)) {
                    when (s) {
                        0 -> {
                            app.cl0udly.ui.cloud.PixelCloud(Modifier.size(width = 112.dp, height = 78.dp), watching = false)
                            Spacer(Modifier.height(24.dp))
                            Txt("Hi, I'm cl0udly", size = 32.sp, family = Oc.heading)
                            Spacer(Modifier.height(8.dp))
                            Txt("An agent that writes and runs code, right on this computer.", size = 16.sp, color = c.textDim, lineHeight = 23.sp)
                            Spacer(Modifier.height(28.dp))
                            Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
                                Line(Ic.Terminal, "Code, files and a terminal", "OpenCode runs inside the app.")
                                Line(Ic.Phone, "Your phone too", "Pair it once, then follow and steer the work from anywhere.")
                                Line(Ic.Bulb, "Remembers what matters", "Only if you want, and you can read every note.")
                            }
                        }
                        1 -> {
                            Txt("What should I call you?", size = 28.sp, family = Oc.heading)
                            Spacer(Modifier.height(8.dp))
                            Txt("Just a name for greetings. Change it any time in Settings.", size = 15.sp, color = c.textDim)
                            Spacer(Modifier.height(22.dp))
                            Field(prefs.name, { prefs.name = it.take(40) }, "Your name", Modifier.fillMaxWidth().clip(Oc.round(12.dp)).border(1.dp, c.border, Oc.round(12.dp)).padding(14.dp))
                            Spacer(Modifier.height(14.dp))
                            Row(
                                Modifier.fillMaxWidth().clip(Oc.round(12.dp)).border(1.dp, c.border, Oc.round(12.dp)).hoverTap(Oc.round(12.dp)) { prefs.memoryOn = !prefs.memoryOn }.padding(14.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Column(Modifier.weight(1f)) {
                                    Txt("Remember me", size = 15.sp, weight = FontWeight.Medium)
                                    Txt("Short notes about you and your projects, kept on this computer. You can see and delete them all.", size = 13.sp, color = c.textDim, lineHeight = 19.sp)
                                }
                                Spacer(Modifier.width(12.dp))
                                Toggle(prefs.memoryOn) { prefs.memoryOn = it }
                            }
                        }
                        else -> {
                            Txt("Connect an account", size = 28.sp, family = Oc.heading)
                            Spacer(Modifier.height(8.dp))
                            Txt("Free models work without one. Sign in to unlock more: keys stay on this computer.", size = 15.sp, color = c.textDim, lineHeight = 22.sp)
                            Spacer(Modifier.height(24.dp))
                            Button("Start free", modifier = Modifier.fillMaxWidth()) { done(false) }
                            Spacer(Modifier.height(10.dp))
                            Button("Sign in", primary = false, modifier = Modifier.fillMaxWidth()) { done(true) }
                        }
                    }
                }
            }
            if (step < 2) {
                Spacer(Modifier.height(20.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (step > 0) Button("Back", primary = false) { step-- } else Button("Skip", primary = false) { done(false) }
                    Spacer(Modifier.weight(1f))
                    Button(if (step == 0) "Get started" else "Continue") { step++ }
                }
            } else {
                Spacer(Modifier.height(20.dp))
                Button("Back", primary = false) { step-- }
            }
        }
    }
}

@Composable
private fun Line(ic: Ic, title: String, sub: String) {
    val c = Oc.c
    Row(verticalAlignment = Alignment.Top) {
        Icon(ic, 20.dp, c.text)
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f)) {
            Txt(title, size = 15.sp, weight = FontWeight.Medium)
            Txt(sub, size = 13.sp, color = c.textDim, lineHeight = 19.sp)
        }
    }
}
