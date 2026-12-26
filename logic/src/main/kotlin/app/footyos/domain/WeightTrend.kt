package app.footyos.domain

import java.time.LocalDate
import java.time.temporal.ChronoUnit.DAYS

data class WeighIn(val date: LocalDate, val kilograms: Double)

object WeightTrend {
    private const val WINDOW_DAYS = 27L
    private const val MIN_WEIGH_INS = 4
    private const val MIN_SPAN_DAYS = 13L
    private const val STALE_AFTER_DAYS = 14L

    /**
     * Kilograms lost per week over the last four weeks of weigh-ins, from a straight-line fit
     * over their real dates, so daily and weekly weigh-ins give the same answer.
     * Null when there are too few, they are too close together, or the latest is old.
     */
    fun weeklyLossKg(all: List<WeighIn>, today: LocalDate): Double? {
        // Older versions read "88,5" as 885.
        val weighIns = all.filter { it.kilograms in Limits.weightKg }
        val latest = weighIns.filter { !it.date.isAfter(today) }.maxOfOrNull { it.date } ?: return null
        if (DAYS.between(latest, today) > STALE_AFTER_DAYS) return null
        val recent = weighIns.filter { it.date in latest.minusDays(WINDOW_DAYS)..latest }
        if (recent.size < MIN_WEIGH_INS) return null
        val days = recent.map { DAYS.between(latest, it.date).toDouble() }
        if (days.max() - days.min() < MIN_SPAN_DAYS) return null
        val meanDay = days.average()
        val meanKg = recent.map { it.kilograms }.average()
        val slope = days.zip(recent) { day, w -> (day - meanDay) * (w.kilograms - meanKg) }.sum() /
            days.sumOf { (it - meanDay) * (it - meanDay) }
        return -slope * 7
    }
}

/** The weekly calorie check shown on Today and Progress. */
data class CalorieAdvice(
    val weeklyLossKg: Double,
    /** kcal per day to add or remove. Zero means no change. */
    val change: Int,
    /** Set while the last change is still being judged. No new change is offered before this date. */
    val nextCheck: LocalDate?,
) {
    companion object {
        private const val DAYS_BETWEEN_CHANGES = 7L

        fun nextChangeAllowed(lastChange: LocalDate): LocalDate = lastChange.plusDays(DAYS_BETWEEN_CHANGES)

        fun from(weighIns: List<WeighIn>, currentOffset: Int, lastChange: LocalDate?, today: LocalDate): CalorieAdvice? {
            val loss = WeightTrend.weeklyLossKg(weighIns, today) ?: return null
            val waitUntil = lastChange?.let(::nextChangeAllowed)?.takeIf { it.isAfter(today) }
            val change = if (waitUntil != null) 0 else PerformancePlan.safeChange(
                PerformancePlan.calorieAdjustment(loss, weighIns.filter { it.kilograms in Limits.weightKg }.maxBy { it.date }.kilograms), currentOffset,
            )
            return CalorieAdvice(loss, change, waitUntil)
        }
    }
}

fun adviceText(advice: CalorieAdvice): String = when {
    advice.nextCheck != null -> "Target changed. Next check from ${advice.nextCheck}."
    advice.change == 0 -> "Stay the course. No calorie change needed."
    else -> "Suggested change: ${if (advice.change > 0) "+" else ""}${advice.change} kcal a day"
}
