package app.footyos.nutrition

import app.footyos.domain.Macros
import app.footyos.domain.MealEstimate
import app.footyos.domain.MealFlow
import kotlin.math.roundToInt

/** The words and the small decisions of the meal photo screen, kept apart from its drawing so they can be tested. */
internal object MealText {
    /** "690 kcal", the largest text of a result. */
    fun calories(estimate: MealEstimate): String = "${FoodText.grouped(estimate.macros.calories)} kcal"

    /** "Photo estimate, likely 590 to 800": the range the calories most likely fall in. */
    fun range(estimate: MealEstimate): String =
        "Photo estimate, likely ${FoodText.grouped(estimate.low)} to ${FoodText.grouped(estimate.high)}"

    /**
     * [estimate] with the name and the four numbers that were typed over it, or null while
     * they can't be saved: a name left empty, or a number that is missing or above
     * [AMOUNT_MOST]. Nothing is worked out again: what was typed is what the meal holds.
     */
    fun edited(estimate: MealEstimate, name: String, kcal: String, protein: String, carbs: String, fat: String): MealEstimate? {
        val amounts = listOf(kcal, protein, carbs, fat).map { it.trim().toIntOrNull()?.takeIf { amount -> amount in 0..AMOUNT_MOST } ?: return null }
        if (name.isBlank()) return null
        return estimate.copy(name = name.trim(), macros = Macros(amounts[0], amounts[1], amounts[2], amounts[3]))
    }

    /** The digits of what was [typed] into a number of a meal, and no more of them than a number may have. */
    fun digits(typed: String): String = typed.filter(Char::isDigit).take(AMOUNT_DIGITS)

    /** The most a meal may hold of calories, or of grams of protein, carbs or fat. */
    const val AMOUNT_MOST = 10000

    /** The most characters of a meal's name. */
    const val NAME_MOST = 200

    private const val AMOUNT_DIGITS = 5

    /** How a meal from a photo is marked once it is saved: as it was estimated, or with numbers typed over the estimate. */
    fun source(estimate: MealEstimate, saved: MealEstimate): String =
        if (saved.name.trim() == estimate.name.trim() && saved.macros == estimate.macros) "gemini (user confirmed)" else "gemini (user edited)"

    /** What a result reads as in one sentence, for a screen reader. */
    fun spoken(estimate: MealEstimate): String =
        "${estimate.name}, ${calories(estimate)}. ${range(estimate)} kcal."

    /** The short line that heads a failure. */
    fun failureTitle(code: String?): String =
        if (code == MealFlow.NO_KEY) "Photo estimates are off" else "No estimate this time"

    /**
     * What went wrong and what to do about it, for the [code] a request ended with. It never
     * holds anything Google sent back, a key or a part of the photo: only these fixed sentences.
     */
    fun failure(code: String?): String = when (code) {
        MealFlow.NO_KEY -> "A photo is estimated with your own Gemini key, and none is set up. Open photo setup to add one, or type this meal in."
        "setup" -> "Your Gemini key couldn't be read. Save it again in photo setup, or type this meal in."
        "auth" -> "Google turned the key down. Replace it in photo setup, or type this meal in."
        "permission" -> "Google denied this key access to Gemini. Check the key's project, or type this meal in."
        "request", "model" -> "Google didn't accept the request. That is the app's fault and not your photo's, so type this meal in."
        "quota" -> "Gemini's request limit is reached for now. Try again later, or type this meal in."
        "server" -> "Google's service isn't answering right now. Try again in a moment, or type this meal in."
        "timeout" -> "Google took too long to answer. Check your connection and try again, or type this meal in."
        "offline" -> "Google couldn't be reached. Check your internet connection and try again, or type this meal in."
        "tls" -> "No secure connection to Google could be made. Check the phone's date and time, then try again."
        "network" -> "The connection to Google broke off. Try again, or type this meal in."
        "blocked" -> "Google wouldn't look at this photo. Take one that shows only the food, or type this meal in."
        "no_food" -> "No food was found in this photo. Take a clearer one, or type this meal in."
        "image_size" -> "This photo is too large to send. Take it again, or type this meal in."
        "expired" -> "This photo is too old to send. Take a new one, or type this meal in."
        "pending" -> "The request was cut off before an answer came. Try again, or type this meal in."
        "truncated", "invalid_output", "empty_output", "response_size" ->
            "The answer that came back couldn't be used. Try again, or type this meal in."
        else -> "The estimate didn't arrive. Try again, or type this meal in."
    }

    /** Said under a result that stays because estimating it again failed. */
    fun kept(code: String?): String = failure(code).substringBefore(". ") + ". Your earlier estimate is kept."

    /** What "Fix foods" sends along with the photo: the user's own foods and cooking details, to be believed over what the photo shows. */
    fun correction(foods: String, assumptions: String): String =
        "Re-estimate using these user-corrected ingredients and portions in preference to visual guesses:\n" +
            foods + "\nUser-corrected cooking details and assumptions:\n" + assumptions
}

/** The estimate as the screen shows it: whole numbers, and each of [foods] with its amount ("170 g"). */
internal fun GeminiMealResult.toEstimate(foods: List<Pair<String, String>>): MealEstimate {
    val (calories, protein, carbs, fat) = nutrients.rounded()
    return MealEstimate(name, Macros(calories, protein, carbs, fat), lowerCalories.roundToInt(), upperCalories.roundToInt(), foods)
}

/**
 * The flow as it shows while a key is or isn't [configured]. Without a key a new photo has
 * nowhere to go, so it shows as failed for that reason at once, and it is ready again as soon
 * as a key is there.
 */
internal fun MealFlow.withKey(configured: Boolean): MealFlow {
    val photo = photo ?: return this
    return when {
        !configured && stage == MealFlow.Stage.Ready -> estimate().fail(photo, MealFlow.NO_KEY)
        configured && stage == MealFlow.Stage.Failed && error == MealFlow.NO_KEY -> pick(photo)
        else -> this
    }
}

/** The flow as plain strings, to be kept while the app is in the background. [flowOf] reads it back. */
internal fun MealFlow.saved(): List<String?> {
    val head = listOf(photo, stage.name, error)
    val estimate = estimate ?: return head
    val numbers = with(estimate.macros) { listOf(calories, protein, carbs, fat) } + estimate.low + estimate.high
    return head + estimate.name + numbers.map(Int::toString) + estimate.foods.flatMap { listOf(it.first, it.second) }
}

/**
 * The flow that [saved] wrote. Anything that doesn't add up gives an empty flow: a state kept
 * by another version of the app must never stop this one from opening.
 */
internal fun flowOf(saved: List<String?>): MealFlow {
    val photo = saved.getOrNull(0) ?: return MealFlow()
    val stage = MealFlow.Stage.entries.firstOrNull { it.name == saved.getOrNull(1) } ?: return MealFlow()
    val estimate = estimateOf(saved.drop(HEAD))
    return when (stage) {
        MealFlow.Stage.Empty -> MealFlow()
        MealFlow.Stage.Ready, MealFlow.Stage.Loading -> MealFlow(photo, stage)
        MealFlow.Stage.Result -> if (estimate == null) MealFlow() else MealFlow(photo, stage, estimate)
        MealFlow.Stage.Failed -> MealFlow(photo, stage, error = saved.getOrNull(2) ?: "failed")
    }
}

private fun estimateOf(saved: List<String?>): MealEstimate? {
    val name = saved.getOrNull(0) ?: return null
    val numbers = saved.drop(1).take(NUMBERS).map { it?.toIntOrNull() ?: return null }
    if (numbers.size < NUMBERS) return null
    val foods = saved.drop(1 + NUMBERS).chunked(2).map { (it.getOrNull(0) ?: return null) to (it.getOrNull(1) ?: return null) }
    return MealEstimate(name, Macros(numbers[0], numbers[1], numbers[2], numbers[3]), numbers[4], numbers[5], foods)
}

// The photo, the stage and the error come first. Calories, protein, carbs, fat, low and high follow the name.
private const val HEAD = 3
private const val NUMBERS = 6
