package app.footyos.ui

import app.footyos.data.WeightSummary
import app.footyos.domain.Amount
import app.footyos.domain.Limits
import app.footyos.domain.SessionKind
import app.footyos.domain.TrendText
import app.footyos.domain.WeekPlan
import app.footyos.domain.WeighIn
import app.footyos.domain.WeightTrend
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.format.DateTimeParseException
import java.time.format.TextStyle
import java.util.Locale

/** The words of Today, kept apart from its drawing. English like the rest of the app, whatever language the phone is set to. */
internal object TodayText {
    /** "Thursday 31 December". */
    fun date(date: LocalDate): String =
        "${date.dayOfWeek.getDisplayName(TextStyle.FULL, Locale.ENGLISH)} ${date.dayOfMonth} ${date.month.getDisplayName(TextStyle.FULL, Locale.ENGLISH)}"

    /** The one line under the title: what [day]'s session is made of, or how to spend a day without one. */
    fun line(day: DayOfWeek): String = when (WeekPlan.on(day).kind) {
        SessionKind.Ball -> "75–90 min of speed, left foot and finishing. Today’s move: show outside, cut inside."
        SessionKind.Upper -> "Kettlebell presses, rows and carries, then hamstrings and calves."
        SessionKind.Power -> "Kettlebell swings, squats and single-leg work, then a press and a row."
        SessionKind.Match -> "Play first. Afterwards, rate how it went while it is still fresh."
        SessionKind.Rest -> "30–60 min easy walking pad + ~10 min mobility. No hard HIIT, sprinting, or heavy vest walking."
    }

    /** "Thu", over the kind of session in the row of seven days. */
    fun shortDay(day: DayOfWeek): String = day.getDisplayName(TextStyle.SHORT, Locale.ENGLISH)

    /** The row of seven days in one sentence, for a screen reader: "This week: Monday Upper, … Today is Thursday." */
    fun week(today: DayOfWeek): String {
        fun name(day: DayOfWeek) = day.getDisplayName(TextStyle.FULL, Locale.ENGLISH)
        return WeekPlan.days.joinToString(", ", prefix = "This week: ", postfix = ". Today is ${name(today)}.") { "${name(it.day)} ${it.kind.name}" }
    }

    /**
     * What is left of [amount] in two parts, for a large number with small words beside it:
     * "1,040" and "kcal left", or "120" and "kcal over". Together they are [Amount.text].
     */
    fun left(amount: Amount, unit: String): Pair<String, String> {
        val whole = amount.text(unit)
        return whole.substringBefore(' ') to whole.substringAfter(' ')
    }

    /**
     * The newest weight and how it is moving, in two parts that read on as one line: "88.6 kg"
     * and ", 0.7 kg a week, on plan". Before the first weigh-in there is no weight to show, and
     * the second part alone says what to do.
     */
    fun weight(summary: WeightSummary, today: LocalDate): Pair<String, String> {
        val weighIns = summary.weights
            .mapNotNull { stored -> day(stored.date)?.let { WeighIn(it, stored.kilograms) } }
            .filter { it.kilograms in Limits.weightKg }
        val trend = TrendText.title(WeightTrend.weeklyLossKg(weighIns, today), summary.currentKg, hasWeighIns = weighIns.isNotEmpty())
        if (weighIns.isEmpty()) return "" to trend
        // The trend is a title of its own on Progress. Here it carries on after the weight.
        return "${String.format(Locale.US, "%.1f", summary.currentKg)} kg" to ", ${trend.replaceFirstChar { it.lowercase(Locale.ENGLISH) }}"
    }

    // A weigh-in whose date doesn't read is left out, so one bad row can't take Today down.
    private fun day(stored: String): LocalDate? = try {
        LocalDate.parse(stored)
    } catch (_: DateTimeParseException) {
        null
    }
}
