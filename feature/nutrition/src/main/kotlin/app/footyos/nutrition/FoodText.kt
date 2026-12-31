package app.footyos.nutrition

import app.footyos.domain.Amount
import app.footyos.domain.Macros
import app.footyos.domain.SessionKind
import app.footyos.domain.WeekPlan
import java.time.LocalDate
import java.time.format.TextStyle
import java.util.Locale

/** The words of the Food page, kept apart from its drawing so they can be tested. */
internal object FoodText {
    /** "Thursday, ball session day": the day and what the week's plan has on it. */
    fun dayLine(date: LocalDate): String {
        // English like the rest of the app's words, whatever language the phone is set to.
        val day = date.dayOfWeek.getDisplayName(TextStyle.FULL, Locale.ENGLISH)
        val kind = when (WeekPlan.on(date.dayOfWeek).kind) {
            SessionKind.Upper -> "upper body day"
            SessionKind.Power -> "strength and power day"
            SessionKind.Ball -> "ball session day"
            SessionKind.Match -> "match day"
            SessionKind.Rest -> "rest day"
        }
        return "$day, $kind"
    }

    /**
     * What is left of [amount] in two parts, for a large number with small words beside it:
     * "1,040" and "kcal left", or "120" and "kcal over". Together they are [Amount.text].
     */
    fun leftParts(amount: Amount, unit: String): Pair<String, String> {
        val whole = amount.text(unit)
        return whole.substringBefore(' ') to whole.substringAfter(' ')
    }

    fun eaten(calories: Amount): String = "${grouped(calories.eaten)} eaten"

    fun target(calories: Amount): String = "${grouped(calories.target)} today"

    /** "32 g protein, 74 g carbs, 11 g fat", under a meal's name. Its calories stand beside it. */
    fun macros(meal: Macros): String = "${meal.protein} g protein, ${meal.carbs} g carbs, ${meal.fat} g fat"

    // A fixed locale, so the thousands mark is the comma that Amount writes too.
    fun grouped(number: Int): String = String.format(Locale.US, "%,d", number)
}
