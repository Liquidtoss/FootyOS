package app.footyos.training

import app.footyos.domain.FinishSummary
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The rows of the finish page. The headline counts the bests, so each of them has to be on the
 * page, and however many there are, the sets and the time are still there.
 */
class FinishRowsTest {
    private val swing = "Kettlebell swing: Weight PB • +2 lb"
    private val squat = "Goblet squat: Sets PB • 4 sets"
    private val split = "Split squat: Weight PB • +5 lb"

    private fun summary(vararg bests: String) = FinishSummary(done = 6, total = 6, sets = 25, minutes = 48, bests = bests.toList())

    private fun names(rows: List<Pair<String, String>>) = rows.map { it.first }

    @Test fun twoBestsDoNotPushTheTimeOffThePage() {
        val rows = FinishText.results(summary(swing, squat), 25)
        assertTrue("rows were $rows", "Time" to "48 min" in rows)
        assertTrue("rows were $rows", "Sets finished" to "25 of 25" in rows)
    }

    @Test fun everyBestTheHeadlineCountsIsListed() {
        val three = summary(swing, squat, split)
        assertEquals("Session done, with 3 new bests.", three.headline)
        val rows = FinishText.results(three, 25)
        assertEquals("rows were $rows", 3, rows.count { it.second.contains("PB") })
        assertEquals(listOf("Kettlebell swing", "Goblet squat", "Split squat", "Sets finished", "Time"), names(rows))
    }

    @Test fun theSetsAndTheTimeAreThereWithAnyNumberOfBests() {
        // As many bests as a session has exercises.
        for (count in 0..8) {
            val bests = (1..count).map { "Exercise $it: Sets PB • 4 sets" }
            val rows = FinishText.results(summary(*bests.toTypedArray()), 25)
            assertEquals("$count bests", count + 2, rows.size)
            assertEquals("$count bests", (1..count).map { "Exercise $it" }, names(rows).take(count))
            assertEquals("$count bests", listOf("Sets finished", "Time"), names(rows).takeLast(2))
        }
    }
}
