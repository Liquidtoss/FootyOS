package app.footyos.ui

import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import app.footyos.MainActivity
import app.footyos.data.local.MatchEntity
import java.time.LocalDate
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

/** What a match review stores when ratings are left alone, and what it shows of a match stored before. */
class MatchReviewTest {
    @get:Rule(order = 0) val fresh = FreshData()
    @get:Rule(order = 1) val compose = createAndroidComposeRule<MainActivity>()

    private val ratings = listOf("Overall", "Energy", "Speed", "First touch", "Scanning", "Left foot", "Dribbling")

    private fun stored(): List<MatchEntity> = runBlocking { container.matchRepository.matches.first() }

    @Test fun untouchedRatingsAreStoredEmpty() {
        compose.awaitText(ON_TODAY)
        compose.openTab("Progress")
        compose.tap("Log a match")
        compose.awaitText("How did it go?")
        // A new review starts with no rating at all, not with a 5 or a 0.
        ratings.forEach { compose.onNode(described(it) and saysState("Not rated")).assertExists() }
        repeat(2) { compose.onNode(described("More goals")).reach().performClick() }
        compose.tap("Save match")

        compose.waitUntil("the match to be stored", WAIT_MS) { stored().isNotEmpty() }
        val match = stored().single()
        assertEquals(LocalDate.now().toString(), match.date)
        assertEquals(2, match.goals)
        assertEquals(0, match.assists)
        assertEquals(90, match.minutes)
        assertEquals("", match.notes)
        assertEquals(
            "a rating nobody touched is stored empty",
            List(7) { null },
            listOf(match.rating, match.energy, match.speed, match.firstTouch, match.scanning, match.weakFoot, match.dribbling),
        )

        // Saving leads to Progress, where the match stands without a rating.
        compose.awaitText("Match saved")
        compose.awaitNode(hasText("2 goals") and hasContentDescription("not rated"))
    }

    @Test fun oldMatchOpensWithItsValues() {
        val old = MatchEntity(
            date = LocalDate.now().minusDays(10).toString(),
            minutes = 75,
            rating = 7, energy = 6, speed = 8, firstTouch = 5, scanning = 4, weakFoot = 1, dribbling = 9,
            goals = 3, assists = 2,
            notes = "Check my shoulder before the ball comes",
        )
        val id = runBlocking { container.matchRepository.saveMatch(old) }
        val values = listOf(7, 6, 8, 5, 4, 1, 9)

        compose.awaitText(ON_TODAY)
        compose.openTab("Progress")
        compose.awaitNode(hasText("3 goals, 2 assists") and hasContentDescription("rated 7 out of 10"))
        compose.tap(hasText("3 goals, 2 assists") and hasClickAction())

        // Its own numbers, not those of a new review. The sliders keep their numbers for a screen reader only,
        // so the three numbers found as text are the goals, the assists and the minutes.
        compose.awaitText("How did it go?")
        compose.awaitText("75")
        compose.onAllNodes(hasText("3")).assertCountEquals(1)
        compose.onAllNodes(hasText("2")).assertCountEquals(1)
        ratings.zip(values).forEach { (label, value) -> compose.onNode(described(label) and saysState(value.toString())).assertExists() }
        compose.onNode(described("One thing to improve") and hasText(old.notes)).assertExists()

        // Saving a change keeps it one match, with everything that wasn't touched.
        compose.onNode(described("More assists")).reach().performClick()
        compose.tap("Save match")
        compose.waitUntil("the change to be stored", WAIT_MS) { stored().singleOrNull()?.assists == 3 }
        assertEquals(old.copy(id = id, assists = 3), stored().single())
        compose.awaitNode(hasText("3 goals, 3 assists") and hasContentDescription("rated 7 out of 10"))
        compose.onNodeWithText("Add a weigh-in").assertExists()
    }
}
