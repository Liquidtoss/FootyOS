package app.footyos.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant

class SessionFinishTest {
    private data class Logged(
        override val exerciseId: String,
        override val sets: Int,
        override val loadLb: Double? = null,
        override val reps: Int? = null,
        override val date: String = TODAY,
        override val id: Long = 0,
    ) : WorkoutRecord

    private val planned = listOf("swing", "goblet_squat", "split_squat")
    private val now: Instant = Instant.parse("2026-12-30T20:00:00Z")
    private fun minutesAgo(minutes: Long): Instant = now.minusSeconds(minutes * 60)

    private fun summary(today: List<WorkoutRecord>, earlier: List<WorkoutRecord> = emptyList(), start: Instant = minutesAgo(48)) =
        SessionFinish.summary(planned, today, earlier, start, now)

    @Test fun countsExercisesSetsAndBests() {
        val earlier = listOf(
            Logged("swing", sets = 4, loadLb = 53.0, reps = 8, date = BEFORE),
            Logged("goblet_squat", sets = 3, loadLb = 35.0, reps = 8, date = BEFORE),
        )
        val today = listOf(
            Logged("swing", sets = 4, loadLb = 55.0, reps = 8),
            Logged("goblet_squat", sets = 3, loadLb = 35.0, reps = 8),
        )
        val result = summary(today, earlier)
        assertEquals(2, result.done)
        assertEquals(3, result.total)
        assertEquals(7, result.sets)
        assertEquals(48, result.minutes)
        assertEquals(listOf("Kettlebell swing: Weight PB • +2 lb"), result.bests)
        // Two of the three: not done, whatever was set on the way.
        assertEquals("Session ended early, with one new best. The rest stays on the list.", result.headline)
    }

    @Test fun nothingLoggedIsAnEmptySummary() {
        assertEquals(FinishSummary(done = 0, total = 3, sets = 0, minutes = 48, bests = emptyList()), summary(emptyList()))
    }

    @Test fun recordsOfOtherExercisesArePassedOver() {
        val today = listOf(Logged("swing", sets = 4), Logged("floor_press", sets = 3, loadLb = 80.0, reps = 12))
        val earlier = listOf(Logged("floor_press", sets = 3, loadLb = 20.0, reps = 8, date = BEFORE))
        val result = summary(today, earlier)
        assertEquals(1, result.done)
        assertEquals(4, result.sets)
        assertEquals(emptyList<String>(), result.bests)
    }

    @Test fun anExerciseLoggedTwiceCountsOnceWithAllItsSets() {
        val result = summary(listOf(Logged("swing", sets = 4, id = 1), Logged("swing", sets = 2, id = 2)))
        assertEquals(1, result.done)
        assertEquals(6, result.sets)
    }

    @Test fun aRecordWithoutASetIsNotDone() {
        assertEquals(0, summary(listOf(Logged("swing", sets = 0))).done)
    }

    @Test fun aFirstSessionIsNoBest() {
        val result = summary(listOf(Logged("swing", sets = 4, loadLb = 53.0, reps = 8)))
        assertEquals(emptyList<String>(), result.bests)
        assertEquals("Session ended early. The rest stays on the list.", result.headline)
    }

    @Test fun aLoadThatOnlyMatchesTheBestIsNoBest() {
        val earlier = listOf(Logged("swing", sets = 4, loadLb = 53.0, reps = 8, date = BEFORE))
        assertEquals(emptyList<String>(), summary(listOf(Logged("swing", sets = 4, loadLb = 53.0, reps = 8)), earlier).bests)
    }

    @Test fun theLoadMustBeatEveryEarlierRecord() {
        val earlier = listOf(
            Logged("swing", sets = 4, loadLb = 62.0, reps = 8, date = "2026-12-01"),
            Logged("swing", sets = 4, loadLb = 53.0, reps = 8, date = BEFORE),
        )
        assertEquals(emptyList<String>(), summary(listOf(Logged("swing", sets = 4, loadLb = 55.0, reps = 5)), earlier).bests)
    }

    @Test fun oneExerciseGivesOneBestAndTheLoadComesFirst() {
        // Heavier, and one set more than ever: still one line, the one about the load.
        val earlier = listOf(Logged("swing", sets = 3, loadLb = 53.0, reps = 8, date = BEFORE))
        val result = summary(listOf(Logged("swing", sets = 4, loadLb = 55.0, reps = 8)), earlier)
        assertEquals(1, result.bests.size)
        assertTrue(result.bests.single(), result.bests.single().startsWith("Kettlebell swing: Weight PB"))
    }

    @Test fun moreRepsAtTheSameLoadIsABestToo() {
        val earlier = listOf(Logged("goblet_squat", sets = 3, loadLb = 35.0, reps = 8, date = BEFORE))
        val result = summary(listOf(Logged("goblet_squat", sets = 3, loadLb = 35.0, reps = 10)), earlier)
        assertEquals(listOf("Goblet squat: Rep PB • +2 reps/set at the same load"), result.bests)
    }

    @Test fun bestsFollowTheOrderOfTheSession() {
        val earlier = listOf(
            Logged("swing", sets = 4, loadLb = 53.0, reps = 8, date = BEFORE),
            Logged("goblet_squat", sets = 3, loadLb = 35.0, reps = 8, date = BEFORE),
        )
        val today = listOf(
            Logged("goblet_squat", sets = 3, loadLb = 44.0, reps = 8),
            Logged("swing", sets = 4, loadLb = 62.0, reps = 8),
        )
        val result = summary(today, earlier)
        assertEquals(listOf("Kettlebell swing: Weight PB • +9 lb", "Goblet squat: Weight PB • +9 lb"), result.bests)
        assertEquals("Session ended early, with 2 new bests. The rest stays on the list.", result.headline)
    }

    @Test fun headlineCountsTheBests() {
        fun headline(bests: List<String>) = FinishSummary(done = 1, total = 1, sets = 1, minutes = 1, bests = bests).headline
        assertEquals("Session done.", headline(emptyList()))
        assertEquals("Session done, with one new best.", headline(listOf("a")))
        assertEquals("Session done, with 2 new bests.", headline(listOf("a", "b")))
        assertEquals("Session done, with 3 new bests.", headline(listOf("a", "b", "c")))
    }

    @Test fun onlyASessionWithEveryExerciseLoggedIsDone() {
        fun headline(done: Int, total: Int, bests: List<String> = emptyList()) =
            FinishSummary(done = done, total = total, sets = done * 3, minutes = 2, bests = bests).headline
        val early = "Session ended early. The rest stays on the list."
        assertEquals(early, headline(done = 2, total = 8))
        assertEquals(early, headline(done = 7, total = 8))
        assertEquals(early, headline(done = 0, total = 8))
        assertEquals("Session done.", headline(done = 8, total = 8))
        assertEquals("Session ended early, with one new best. The rest stays on the list.", headline(2, 8, listOf("a")))
        assertEquals("Session ended early, with 3 new bests. The rest stays on the list.", headline(2, 8, listOf("a", "b", "c")))
    }

    @Test fun everyExerciseLoggedThroughTheSummaryIsDone() {
        val today = planned.map { Logged(it, sets = 3) }
        val result = summary(today)
        assertEquals(3, result.done)
        assertEquals("Session done.", result.headline)
    }

    @Test fun minutesRoundDown() {
        assertEquals(0, summary(emptyList(), start = now.minusSeconds(59)).minutes)
        assertEquals(1, summary(emptyList(), start = now.minusSeconds(60)).minutes)
        assertEquals(47, summary(emptyList(), start = now.minusSeconds(48 * 60 - 1)).minutes)
    }

    @Test fun aStartInTheFutureGivesNoMinutes() {
        assertEquals(0, summary(emptyList(), start = now.plusSeconds(600)).minutes)
    }

    @Test fun anExerciseNotInTheCatalogueGoesByItsId() {
        val result = SessionFinish.summary(
            planned = listOf("sled_push"),
            today = listOf(Logged("sled_push", sets = 3, loadLb = 100.0)),
            earlier = listOf(Logged("sled_push", sets = 3, loadLb = 90.0, date = BEFORE)),
            startedAt = minutesAgo(10),
            now = now,
        )
        assertEquals(listOf("sled_push: Weight PB • +10 lb"), result.bests)
    }

    private companion object {
        const val TODAY = "2026-12-30"
        const val BEFORE = "2026-12-23"
    }
}
