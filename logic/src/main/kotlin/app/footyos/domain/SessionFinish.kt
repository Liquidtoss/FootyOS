package app.footyos.domain

import java.time.Duration
import java.time.Instant

/**
 * What a finished session comes to: [done] of [total] exercises, the [sets] logged for them,
 * the [minutes] it took, and one line in [bests] for each exercise that set a personal best.
 */
data class FinishSummary(val done: Int, val total: Int, val sets: Int, val minutes: Int, val bests: List<String>) {
    /**
     * The one sentence under the count. Only a session with every exercise logged is done.
     * One that was left before that ended early, and says where the open exercises are.
     */
    val headline: String
        get() {
            val bests = when (bests.size) {
                0 -> ""
                1 -> ", with one new best"
                else -> ", with ${bests.size} new bests"
            }
            return if (done >= total) "Session done$bests." else "Session ended early$bests. The rest stays on the list."
        }
}

/** Works a session's summary out of what is stored, so nothing but its start has to be remembered. */
object SessionFinish {
    // In the order they matter: a heavier load says more than a longer set, and that more than one more set.
    private val BESTS = listOf("Weight PB", "Rep PB", "Sets PB")

    /**
     * [planned] is the session's exercise ids, [today] what was logged today and [earlier] what
     * was logged on any day before. Records of other exercises are passed over. An exercise
     * counts once however often it was logged, and so does its best. A minute only counts
     * once it is over, and a clock that was set back gives none.
     */
    fun summary(
        planned: List<String>,
        today: List<WorkoutRecord>,
        earlier: List<WorkoutRecord>,
        startedAt: Instant,
        now: Instant,
    ): FinishSummary {
        val ids = planned.distinct()
        val logged = ids.associateWith { id -> TrainingRecords.history(id, today) }.filterValues { it.isNotEmpty() }
        return FinishSummary(
            done = logged.size,
            total = ids.size,
            sets = logged.values.sumOf { records -> records.sumOf { it.sets } },
            minutes = Duration.between(startedAt, now).toMinutes().coerceIn(0L, Int.MAX_VALUE.toLong()).toInt(),
            bests = logged.mapNotNull { (id, records) -> best(id, records, earlier) },
        )
    }

    /** The best [records] of one exercise set against [earlier], as "Kettlebell swing: Weight PB • +2 lb", or null. */
    private fun best(id: String, records: List<WorkoutRecord>, earlier: List<WorkoutRecord>): String? {
        // The heaviest first, so that of two new weight bests on one day the larger step is the one named.
        val lines = records.sortedByDescending { it.loadLb ?: 0.0 }.flatMap { TrainingRecords.achievements(it, earlier) }
        val line = BESTS.firstNotNullOfOrNull { kind -> lines.firstOrNull { it.startsWith(kind) } } ?: return null
        return "${ExerciseCatalog.byId(id)?.name ?: id}: $line"
    }
}
