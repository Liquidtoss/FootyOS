package app.footyos.ui.theme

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

    private const val STAGGER_STEP_MS = 50
    private const val STAGGER_LAST_INDEX = 2

    /** [value] moved by [delta], stopping at [min] and [max]. [min] must not be above [max]. */
    fun step(value: Int, delta: Int, min: Int, max: Int): Int =
        (value.toLong() + delta).coerceIn(min.toLong(), max.toLong()).toInt()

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
