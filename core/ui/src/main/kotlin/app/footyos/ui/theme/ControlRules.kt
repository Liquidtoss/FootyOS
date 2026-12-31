package app.footyos.ui.theme

import java.util.Locale
import kotlin.math.roundToInt

/**
 * What the shared controls decide without drawing anything, as plain functions and numbers,
 * so a unit test can hold them to the limits.
 */
object ControlRules {
    /** The least width and height of anything that takes a touch, in dp. */
    const val TARGET_DP: Int = 48

    /** The height of a screen's one main button, in dp. */
    const val MAIN_BUTTON_DP: Int = 56

    /** How far a button shrinks while a finger is on it. */
    const val PRESSED_SCALE: Float = 0.97f

    /** A rating runs from 1 to 10. */
    const val RATING_MIN: Int = 1
    const val RATING_MAX: Int = 10

    /** How long a held stepper button waits between one step and the next, once it has started to repeat. */
    const val REPEAT_MS: Int = 100

    /** The most characters a number typed into a stepper may have: room for "2000.5", and no more. */
    const val TYPED_MOST: Int = 6

    private const val STAGGER_STEP_MS = 50
    private const val STAGGER_LAST_INDEX = 2

    /** [value] moved by [delta], stopping at [min] and [max]. [min] must not be above [max]. */
    fun step(value: Int, delta: Int, min: Int, max: Int): Int =
        (value.toLong() + delta).coerceIn(min.toLong(), max.toLong()).toInt()

    /**
     * The number [typed] into a stepper, when it is one from [min] to [max]. Anything else is
     * null, so nothing outside the stepper's limits is ever taken. A number with a decimal part
     * counts only where [decimal] allows one. A comma is read as the decimal point.
     */
    fun typed(typed: String, min: Double, max: Double, decimal: Boolean): Double? {
        val text = typed.trim().replace(',', '.')
        if (!(if (decimal) DECIMAL else WHOLE).matches(text)) return null
        return text.toDoubleOrNull()?.takeIf { it in min..max }
    }

    /** [value] as it is typed: "53", and "44.5" where it has a decimal part and [decimal] allows one. */
    fun typedText(value: Double, decimal: Boolean): String {
        val tenths = Math.round(value * 10)
        return if (decimal && tenths % 10 != 0L) String.format(Locale.US, "%.1f", tenths / 10.0) else Math.round(value).toString()
    }

    // Digits alone, or digits around one point. No sign, no exponent, and no word such as "NaN".
    private val WHOLE = Regex("""\d{1,9}""")
    private val DECIMAL = Regex("""\d{1,9}(\.\d{0,3})?|\.\d{1,3}""")

    /**
     * How long row [index] of a list waits before it arrives. Each of the first rows waits a
     * little longer than the one above it. From the third row on they arrive together, so a
     * long list is never slower than a short one.
     */
    fun staggerDelayMs(index: Int): Int = index.coerceIn(0, STAGGER_LAST_INDEX) * STAGGER_STEP_MS

    /** The rating at [share] of the way along a slider, where 0 is its start and 1 its end. */
    fun ratingAt(share: Float): Int {
        if (share.isNaN()) return RATING_MIN
        val steps = RATING_MAX - RATING_MIN
        return RATING_MIN + (share.coerceIn(0f, 1f) * steps).roundToInt()
    }

    /** How far along a slider [value] sits, from 0 to 1. No value yet sits at the start. */
    fun ratingShare(value: Int?): Float {
        if (value == null) return 0f
        return (value.coerceIn(RATING_MIN, RATING_MAX) - RATING_MIN).toFloat() / (RATING_MAX - RATING_MIN)
    }
}
