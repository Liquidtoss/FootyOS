package app.footyos.ui.theme

import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow

/**
 * The limits every screen keeps to, as plain functions, so one unit test can hold the theme
 * and the source of every module to them.
 */
object DesignRules {
    /** Every text size in the app, in sp. */
    val SCALE: List<Int> = listOf(12, 14, 16, 20, 24, 32, 48, 64)

    /** The longest a control may take to answer a touch, its delay included. */
    const val SLOWEST_MS: Int = 300

    fun onScale(sp: Int): Boolean = sp in SCALE

    /** Spacing is nothing, the half step, or whole steps of eight. */
    fun onGrid(dp: Int): Boolean = dp == 0 || abs(dp) == 4 || dp % 8 == 0

    fun animationOk(durationMs: Int, delayMs: Int = 0): Boolean =
        durationMs >= 0 && delayMs >= 0 && durationMs + delayMs <= SLOWEST_MS

    /**
     * The WCAG contrast ratio of [fg] drawn over [bg], from 1.0 to 21.0. Both are ARGB.
     * A see-through [fg] is mixed into [bg] first. [bg] counts as solid.
     */
    fun contrast(fg: Long, bg: Long): Double {
        val alpha = ((fg shr 24) and 0xFF) / 255.0
        fun mixed(shift: Int): Double {
            val over = ((fg shr shift) and 0xFF).toDouble()
            val under = ((bg shr shift) and 0xFF).toDouble()
            return over * alpha + under * (1 - alpha)
        }
        val text = luminance(mixed(16), mixed(8), mixed(0))
        val behind = luminance(
            ((bg shr 16) and 0xFF).toDouble(),
            ((bg shr 8) and 0xFF).toDouble(),
            (bg and 0xFF).toDouble(),
        )
        return (max(text, behind) + 0.05) / (min(text, behind) + 0.05)
    }

    /**
     * What breaks a rule in Kotlin [source], one line of text for each find: a literal text size
     * off the scale, a literal distance off the grid (a one dp hairline is fine), and a literal
     * tween longer than [SLOWEST_MS]. Values that aren't written as numbers are not seen.
     */
    fun violations(source: String): List<String> {
        val found = mutableListOf<Pair<Int, String>>()
        for (match in TEXT_SIZE.findAll(source)) {
            val size = match.groupValues[1]
            if (size.toIntOrNull()?.let(::onScale) != true) {
                found += match.range.first to "$size.sp is not a size on the type scale"
            }
        }
        for (match in DISTANCE.findAll(source)) {
            val distance = match.groupValues[1]
            if (distance == "1") continue
            if (distance.toIntOrNull()?.let(::onGrid) != true) {
                found += match.range.first to "$distance.dp is off the spacing grid"
            }
        }
        for (match in TWEEN.findAll(source)) {
            val duration = match.groupValues[1].toIntOrNull()
            if (duration == null || duration > SLOWEST_MS) {
                found += match.range.first to "tween(${match.groupValues[1]}) is longer than $SLOWEST_MS ms"
            }
        }
        return found.sortedBy { it.first }.map { (at, what) -> "line ${lineOf(source, at)}: $what" }
    }

    // A number, whole or with a decimal part, that isn't the tail of a name or of another number.
    private const val NUMBER = """(?<![\w.])(\d+(?:\.\d+)?)"""
    private val TEXT_SIZE = Regex("""$NUMBER\.sp\b""")
    private val DISTANCE = Regex("""$NUMBER\.dp\b""")
    private val TWEEN = Regex("""\btween\s*(?:<[^>()]*>)?\s*\(\s*(?:durationMillis\s*=\s*)?(\d+)""")

    private fun lineOf(source: String, index: Int): Int = 1 + source.take(index).count { it == '\n' }

    private fun luminance(red: Double, green: Double, blue: Double): Double =
        0.2126 * linear(red) + 0.7152 * linear(green) + 0.0722 * linear(blue)

    private fun linear(channel: Double): Double {
        val share = channel / 255.0
        return if (share <= 0.04045) share / 12.92 else ((share + 0.055) / 1.055).pow(2.4)
    }
}
