package app.cl0udly.ui.theme

import androidx.compose.animation.core.CubicBezierEasing

/**
 * One set of durations and one curve for every move in the app (the phone app has the same numbers):
 * movement starts at once and slows down to a stop, with no overshoot. When the desktop asks for no
 * animations (GNOME/GTK "enable-animations", macOS "reduce motion"), every duration is zero.
 */
object Mo {
    /** False when the system asks for no animations: then moves are instant and endless loops stand still. */
    val enabled: Boolean = runCatching { systemAnimations() }.getOrDefault(true)
    private val k = if (enabled) 1 else 0
    /** A press, a hover, a switch knob, something leaving. */
    val TAP = 100 * k
    /** Something small appears, changes or goes: a check, a chip, a menu, a line of text. */
    val SMALL = 140 * k
    /** A block opens or closes: a sheet, a dialog, the details of a row. */
    val MEDIUM = 200 * k
    /** A screen or a tab takes the place of another. */
    val SCREEN = 240 * k
    val Out = CubicBezierEasing(0.2f, 0f, 0f, 1f)

    private fun systemAnimations(): Boolean {
        System.getenv("CL0UDLY_ANIMATIONS")?.let { return it != "0" } // i18n-ignore
        val os = System.getProperty("os.name").lowercase()
        fun run(vararg cmd: String): String? = runCatching {
            val p = ProcessBuilder(*cmd).redirectErrorStream(true).start()
            if (!p.waitFor(800, java.util.concurrent.TimeUnit.MILLISECONDS)) { p.destroy(); null } else p.inputStream.bufferedReader().readText().trim()
        }.getOrNull()
        return when {
            os.contains("mac") -> run("defaults", "read", "com.apple.universalaccess", "reduceMotion") != "1" // i18n-ignore
            os.contains("win") -> true
            else -> run("gsettings", "get", "org.gnome.desktop.interface", "enable-animations") != "false" // i18n-ignore
        }
    }
}
