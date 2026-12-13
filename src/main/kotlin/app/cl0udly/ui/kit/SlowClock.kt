package app.cl0udly.ui.kit

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.withFrameNanos
import kotlinx.coroutines.delay

/**
 * Seconds since it started, moved [hz] times a second on the screen's own frames. Slow decoration (snow, the
 * floating cloud) looks the same at 30 steps a second, and a 120 or 144 Hz monitor then draws it four times less,
 * so a laptop stays cool. Stands still while [on] is false.
 */
@Composable
fun rememberSlowClock(hz: Int = 30, on: Boolean = true): State<Float> {
    val t = remember { mutableFloatStateOf(0f) }
    LaunchedEffect(hz, on) {
        if (!on) return@LaunchedEffect
        val base = t.floatValue
        var start = -1L
        while (true) {
            withFrameNanos { now -> if (start < 0) start = now; t.floatValue = (base + (now - start) / 1e9f) % 3600f }
            awaitSlowTick(hz)
        }
    }
    return t
}

/** Waits for the next 1/[hz] step of the clock: every slow clock wakes at the same moments and lands in one frame. */
suspend fun awaitSlowTick(hz: Int = 30) {
    val step = 1000L / hz
    delay(step - System.nanoTime() / 1_000_000 % step)
}
