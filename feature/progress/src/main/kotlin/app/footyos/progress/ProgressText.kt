package app.footyos.progress

import app.footyos.data.local.PerformanceTestEntity
import app.footyos.data.local.WeightEntity
import app.footyos.domain.CalorieAdvice
import app.footyos.domain.Limits
import app.footyos.domain.TrendText
import app.footyos.domain.WeighIn
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.format.DateTimeParseException
import java.util.Locale
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.roundToLong

/** One of the four test results on Progress: what was measured, the newest result, and how it compares with the one before. */
internal data class TestColumn(val label: String, val value: String, val change: String)

/** The words of the Progress page, kept apart from its drawing so they can be tested. */
internal object ProgressText {
    /** What stands in place of a number that was never entered. */
    const val NONE = "–"

    /** How many matches the overview lists. */
    const val MATCHES_SHOWN = 5

    /** The matches the overview lists, out of [matches] with the newest first: the last [MATCHES_SHOWN]. */
    fun <T> newestMatches(matches: List<T>): List<T> = matches.take(MATCHES_SHOWN)

    /** "Planned to reach 67 kg around 22 September.", with the year when it isn't [today]'s. */
    fun planned(currentKg: Double, targetKg: Double, goalDate: LocalDate, today: LocalDate): String =
        if (currentKg <= targetKg) {
            "You are at your target weight of ${trimmed(targetKg)} kg."
        } else {
            "Planned to reach ${trimmed(targetKg)} kg around ${longDay(goalDate, today)}."
        }

    /** What the weekly check says about the calorie target. A change it suggests is offered with a button beside these words. */
    fun advice(advice: CalorieAdvice, today: LocalDate): String {
        val nextCheck = advice.nextCheck
        return when {
            nextCheck != null -> "Your calories changed this week. The next check is from ${longDay(nextCheck, today)}."
            advice.change == 0 -> "No change to your calories."
            advice.change < 0 -> "Suggested: ${-advice.change} kcal a day less."
            else -> "Suggested: ${advice.change} kcal a day more."
        }
    }

    /** The weigh-ins a chart can draw, oldest first: those with a date that reads and a weight a person can have. */
    fun weighIns(stored: List<WeightEntity>): List<WeighIn> = stored
        .mapNotNull { weight -> day(weight.date)?.let { WeighIn(it, weight.kilograms) } }
        .filter { it.kilograms in Limits.weightKg }
        .sortedBy { it.date }

    /** The chart in a sentence, for a screen reader: "Weight fell from 92.8 kg on 19 November to 88.6 kg on 31 December". */
    fun chartSummary(weighIns: List<WeighIn>, today: LocalDate): String {
        val first = weighIns.firstOrNull() ?: return "No weigh-ins yet"
        val last = weighIns.last()
        val latest = "${oneDecimal(last.kilograms)} kg on ${longDay(last.date, today)}"
        if (weighIns.size == 1) return "One weigh-in: $latest"
        // Judged in tenths, the way both ends are written.
        val moved = (last.kilograms * 10).roundToLong() - (first.kilograms * 10).roundToLong()
        if (moved == 0L) return "Weight was $latest, the same as on ${longDay(first.date, today)}"
        return "Weight ${if (moved < 0) "fell" else "rose"} from ${oneDecimal(first.kilograms)} kg on ${longDay(first.date, today)} to $latest"
    }

    /**
     * The whole kilograms a chart draws a line at, for weights from [lowest] to [highest]: a
     * round number apart, and at most five of them. From two kilograms of range up there are at least two.
     */
    fun gridLines(lowest: Double, highest: Double): List<Int> {
        for (step in GRID_STEPS) {
            val first = ceil(lowest / step).toInt() * step
            val last = floor(highest / step).toInt() * step
            val lines = (first..last step step).toList()
            if (lines.size <= MOST_GRID_LINES) return lines
        }
        return emptyList()
    }

    /**
     * The three sprints and the jump, each with its newest result and the change since the
     * result before it. A test may leave a result out, so each column looks back on its own.
     */
    fun tests(all: List<PerformanceTestEntity>): List<TestColumn> {
        val inOrder = all.sortedWith(compareBy({ it.date }, { it.id }))
        fun sprint(label: String, result: (PerformanceTestEntity) -> Double?): TestColumn {
            val results = inOrder.mapNotNull(result)
            val now = results.lastOrNull() ?: return TestColumn(label, NONE, "")
            return TestColumn(label, "${twoDecimals(now)} s", TrendText.change(now, results.dropLast(1).lastOrNull(), "s", lowerIsBetter = true))
        }
        val jumps = inOrder.mapNotNull { it.broadJumpCm }
        val jump = jumps.lastOrNull()?.let { now ->
            TestColumn("Jump", "${trimmed(now)} cm", TrendText.change(now, jumps.dropLast(1).lastOrNull(), "cm", lowerIsBetter = false))
        } ?: TestColumn("Jump", NONE, "")
        return listOf(sprint("10 m") { it.sprint10 }, sprint("20 m") { it.sprint20 }, sprint("30 m") { it.sprint30 }, jump)
    }

    /** "Tue 29 Dec" for a match stored as 2026-12-29, with its year when that isn't [today]'s. */
    fun matchDay(stored: String, today: LocalDate): String {
        // A date in a form this version doesn't know is still better shown than hidden.
        val date = day(stored) ?: return stored
        return (if (date.year == today.year) ShortDay else ShortDayWithYear).format(date)
    }

    /** "1 goal", "2 assists", "1 goal, 2 assists" or "No goals or assists". */
    fun matchDetail(goals: Int, assists: Int): String {
        val parts = listOfNotNull(
            counted(goals, "goal").takeIf { goals > 0 },
            counted(assists, "assist").takeIf { assists > 0 },
        )
        return if (parts.isEmpty()) "No goals or assists" else parts.joinToString(", ")
    }

    /** A match's overall rating as the list writes it: the number, or a dash while it has none. */
    fun rating(overall: Int?): String = overall?.toString() ?: NONE

    /** The same rating as a screen reader says it: "rated 7 out of 10", or "not rated". */
    fun ratingSpoken(overall: Int?): String = if (overall == null) "not rated" else "rated $overall out of 10"

    /** A weight to one decimal, as the chart and the messages write it: "88.6". */
    fun oneDecimal(value: Double): String = String.format(Locale.US, "%.1f", value)

    /** A whole number without its ".0", anything else to one decimal: "67", "67.5". */
    fun trimmed(value: Double): String {
        val tenths = (value * 10).roundToLong()
        return if (tenths % 10 == 0L) (tenths / 10).toString() else oneDecimal(value)
    }

    /** "19 Nov", for under the chart, with the year when it isn't [today]'s. */
    fun chartDay(date: LocalDate, today: LocalDate): String =
        (if (date.year == today.year) ChartDay else ChartDayWithYear).format(date)

    /** What was typed into a weight or result field as a number within [range], or null. A comma counts as the point. */
    fun number(typed: String, range: ClosedFloatingPointRange<Double>): Double? =
        typed.replace(',', '.').toDoubleOrNull()?.takeIf { it in range }

    private fun twoDecimals(value: Double): String = String.format(Locale.US, "%.2f", value)

    private fun counted(count: Int, one: String): String = if (count == 1) "$count $one" else "$count ${one}s"

    private fun longDay(date: LocalDate, today: LocalDate): String =
        (if (date.year == today.year) LongDay else LongDayWithYear).format(date)

    private fun day(stored: String): LocalDate? = try {
        LocalDate.parse(stored)
    } catch (_: DateTimeParseException) {
        null
    }

    private val GRID_STEPS = listOf(1, 2, 5, 10, 20, 50, 100)
    private const val MOST_GRID_LINES = 5

    // English like the rest of the app's words, whatever language the phone is set to.
    private val LongDay = DateTimeFormatter.ofPattern("d MMMM", Locale.ENGLISH)
    private val LongDayWithYear = DateTimeFormatter.ofPattern("d MMMM yyyy", Locale.ENGLISH)
    private val ShortDay = DateTimeFormatter.ofPattern("EEE d MMM", Locale.ENGLISH)
    private val ShortDayWithYear = DateTimeFormatter.ofPattern("EEE d MMM yyyy", Locale.ENGLISH)
    private val ChartDay = DateTimeFormatter.ofPattern("d MMM", Locale.ENGLISH)
    private val ChartDayWithYear = DateTimeFormatter.ofPattern("d MMM yyyy", Locale.ENGLISH)
}
