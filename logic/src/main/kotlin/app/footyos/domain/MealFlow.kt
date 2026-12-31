package app.footyos.domain

import java.util.Locale

/**
 * What a photo estimate says about a meal: its [name], its [macros], the range [low] to [high]
 * its calories most likely fall in, and the [foods] found, each with its amount ("170 g").
 */
data class MealEstimate(val name: String, val macros: Macros, val low: Int, val high: Int, val foods: List<Pair<String, String>>)

/**
 * Where adding a meal from a photo stands. Every step gives the next state and changes
 * nothing when it doesn't apply, so a tap that comes twice or an answer that comes late
 * can't put the screen in a state it shouldn't be in.
 */
data class MealFlow(
    val photo: String? = null,
    val stage: Stage = Stage.Empty,
    val estimate: MealEstimate? = null,
    val error: String? = null,
) {
    enum class Stage {
        /** No photo yet. */
        Empty,

        /** A photo that hasn't been sent anywhere. */
        Ready,

        /** The photo is with the estimator. */
        Loading,

        /** The estimate is here and waits to be saved. */
        Result,

        /** No estimate came, and [error] says why. */
        Failed,
    }

    /** Starts over with [photo]. Whatever was known about an earlier photo is dropped. */
    fun pick(photo: String): MealFlow = MealFlow(photo, Stage.Ready)

    /** Sends the photo off. This is the only step that leads from a new photo to a request. */
    fun estimate(): MealFlow = if (stage == Stage.Ready && photo != null) copy(stage = Stage.Loading) else this

    /** Takes the estimate for [photo]. An answer for a photo that is no longer waited for is ignored. */
    fun answer(photo: String, estimate: MealEstimate): MealFlow =
        if (waitsFor(photo)) copy(stage = Stage.Result, estimate = estimate, error = null) else this

    /** Takes the failure for [photo], with the same care as [answer]. */
    fun fail(photo: String, error: String): MealFlow =
        if (waitsFor(photo)) copy(stage = Stage.Failed, estimate = null, error = error) else this

    /** Sends the same photo again after a failure. Without a key there is nothing to try again with. */
    fun retry(): MealFlow =
        if (stage == Stage.Failed && photo != null && error != NO_KEY) copy(stage = Stage.Loading, error = null) else this

    fun clear(): MealFlow = MealFlow()

    private fun waitsFor(photo: String) = stage == Stage.Loading && this.photo == photo

    companion object {
        /** The [error] of a photo that can't be sent because no key is set up. */
        const val NO_KEY = "no_key"

        /**
         * What [meal] would leave of [day] once it is saved: "Leaves 1,040 kcal and 55 g protein
         * for today." A part the meal takes past its target reads "120 kcal over".
         */
        fun leaves(day: DayFood, meal: Macros): String {
            val calories = part(day.calories, meal.calories, "kcal")
            val protein = part(day.protein, meal.protein, "g protein")
            return "Leaves $calories and $protein for today."
        }

        private fun part(before: Amount, added: Int, unit: String): String {
            val after = before.copy(eaten = before.eaten + added)
            return if (after.over > 0) "${grouped(after.over)} $unit over" else "${grouped(after.left)} $unit"
        }

        // A fixed locale, so the thousands mark is a comma on every phone.
        private fun grouped(number: Int) = String.format(Locale.US, "%,d", number)
    }
}
