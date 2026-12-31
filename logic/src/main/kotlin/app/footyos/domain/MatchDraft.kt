package app.footyos.domain

/** What a player rates after a match: the match as a whole, then six parts of their game. */
enum class MatchSkill { Overall, Energy, Speed, FirstTouch, Scanning, LeftFoot, Dribbling }

/**
 * A match review while it is being filled in. Each edit gives back a new draft with [changed]
 * set, so a screen knows there is something to lose. A skill that was never rated has no entry
 * in [ratings], which is different from a low rating. A draft made from a stored match holds
 * that match's numbers as they are, also those an edit here could never produce. Such a number
 * above its limit comes down a step at a time like any other, and only can't be raised.
 */
data class MatchDraft(
    val goals: Int = 0,
    val assists: Int = 0,
    val minutes: Int = 90,
    val ratings: Map<MatchSkill, Int> = emptyMap(),
    val note: String = "",
    val changed: Boolean = false,
) {
    /** [delta] more goals, or fewer for a negative one, never below 0 and never raised above [MAX_COUNT]. */
    fun goals(delta: Int): MatchDraft = copy(goals = moved(goals, delta.toLong(), MAX_COUNT), changed = true)

    /** [delta] more assists, or fewer for a negative one, never below 0 and never raised above [MAX_COUNT]. */
    fun assists(delta: Int): MatchDraft = copy(assists = moved(assists, delta.toLong(), MAX_COUNT), changed = true)

    /** Minutes played, moved by [steps] steps of [MINUTE_STEP], never below 0 and never raised above [MAX_MINUTES]. */
    fun minutes(steps: Int): MatchDraft =
        copy(minutes = moved(minutes, steps.toLong() * MINUTE_STEP, MAX_MINUTES), changed = true)

    /** The goals as a number typed in, held between 0 and [MAX_COUNT]. */
    fun goalsTyped(count: Int): MatchDraft = copy(goals = count.coerceIn(0, MAX_COUNT), changed = true)

    /** The assists as a number typed in, held between 0 and [MAX_COUNT]. */
    fun assistsTyped(count: Int): MatchDraft = copy(assists = count.coerceIn(0, MAX_COUNT), changed = true)

    /** The minutes as a number typed in, any minute between 0 and [MAX_MINUTES]. */
    fun minutesTyped(minutes: Int): MatchDraft = copy(minutes = minutes.coerceIn(0, MAX_MINUTES), changed = true)

    /** Rates [skill]. A [value] below [RATING_MIN] counts as that, and one above [RATING_MAX] as that. */
    fun rate(skill: MatchSkill, value: Int): MatchDraft =
        copy(ratings = ratings + (skill to value.coerceIn(RATING_MIN, RATING_MAX)), changed = true)

    fun note(text: String): MatchDraft = copy(note = text, changed = true)

    /** The rating of [skill] exactly as it is held, or null while it has none. */
    fun rating(skill: MatchSkill): Int? = ratings[skill]

    /** The rating of [skill] as a screen writes it: its number, or a dash while it has none. */
    fun ratingText(skill: MatchSkill): String = rating(skill)?.toString() ?: NO_RATING

    companion object {
        /** The most goals, and the most assists, a review can hold. */
        const val MAX_COUNT: Int = 20

        /** The longest a match can be entered as, which leaves room for extra time. */
        const val MAX_MINUTES: Int = 120

        /** How many minutes one press of plus or minus is worth. */
        const val MINUTE_STEP: Int = 5

        const val RATING_MIN: Int = 1
        const val RATING_MAX: Int = 10

        /** What stands in place of a rating that was never given. */
        const val NO_RATING: String = "–"

        // Added as a Long, so no number of steps can wrap around to the other end. A stored value
        // above [max] is its own upper end: a step down leaves from where it stands, not from [max].
        private fun moved(value: Int, by: Long, max: Int): Int = (value + by).coerceIn(0L, maxOf(max, value).toLong()).toInt()
    }
}
