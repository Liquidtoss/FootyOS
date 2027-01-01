package app.footyos.domain

import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToLong

/**
 * The words Progress leads with: how the weight is moving against the plan, and how a sprint
 * or jump result compares with the one before it.
 */
object TrendText {
    /**
     * The page's title. [weeklyLossKg] is what [WeightTrend.weeklyLossKg] gave, null while it
     * has no trend, and [weightKg] picks the phase of the plan the loss is judged against.
     * Without a trend the title says what is missing: the first weigh-in when not [hasWeighIns],
     * otherwise more of them.
     */
    fun title(weeklyLossKg: Double?, weightKg: Double, hasWeighIns: Boolean): String {
        if (weeklyLossKg == null || !weeklyLossKg.isFinite()) {
            return if (hasWeighIns) "A trend needs 4 weigh-ins over 2 weeks" else "Weigh in to start your trend"
        }
        // Counted in tenths, the way it is written, so a gain too small to write isn't called one.
        val tenths = (weeklyLossKg * 10).roundToLong()
        if (tenths < 0) return "Up ${fixed(-tenths / 10.0, 1)} kg a week"
        val plan = PerformancePlan.phase(weightKg).targetWeeklyLossKg
        val verdict = when {
            weeklyLossKg > plan.endInclusive -> "faster than plan"
            weeklyLossKg < plan.start -> "slower than plan"
            else -> "on plan"
        }
        return "${fixed(tenths / 10.0, 1)} kg a week, $verdict"
    }

    /**
     * How [now] compares with [before], the result of the time before: "0.05 faster" or
     * "0.03 slower" where [lowerIsBetter], "6 further" or "4 shorter" where it isn't. Times in
     * seconds ([unit] "s") are compared to a hundredth, anything else in whole units. A
     * difference too small to write is "no change", and without a [before] it is the "first test".
     */
    fun change(now: Double, before: Double?, unit: String, lowerIsBetter: Boolean): String {
        if (before == null) return "first test"
        val decimals = if (unit == SECONDS) 2 else 0
        val perUnit = if (decimals == 2) 100.0 else 1.0
        // Rounded to what is written before it is judged, so "0.00 faster" can't come out.
        val steps = ((now - before) * perUnit).roundToLong()
        if (steps == 0L) return "no change"
        val word = when {
            lowerIsBetter -> if (steps < 0) "faster" else "slower"
            else -> if (steps > 0) "further" else "shorter"
        }
        return "${fixed(abs(steps) / perUnit, decimals)} $word"
    }

    private const val SECONDS = "s"

    // A fixed locale, so the decimal mark is a point on every phone.
    private fun fixed(value: Double, decimals: Int): String = String.format(Locale.US, "%.${decimals}f", value)
}
