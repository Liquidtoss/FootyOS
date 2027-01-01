package app.footyos.ui

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipe
import app.footyos.MainActivity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

/** Swipes sideways between the tabs, with the phone's animations as long as they normally are. */
class SwipeTabsTest {
    @get:Rule(order = 0) val fresh = FreshData()
    @get:Rule(order = 1) val animations = AnimatorScale(1f)
    @get:Rule(order = 2) val compose = createAndroidComposeRule<MainActivity>()

    @Test fun swipesLeadThroughTheTabsAndBack() {
        compose.awaitNumbers()
        swipe(-1)
        on("Train")
        swipe(-1)
        on("Food")
        compose.awaitText("Photograph a meal")
        swipe(-1)
        on("Progress")
        compose.awaitText("Add a weigh-in")
        // Nothing comes after the last tab.
        swipe(-1)
        on("Progress")
        swipe(1)
        on("Food")
        swipe(1)
        on("Train")
        swipe(1)
        on("Today")
        compose.awaitText(ON_TODAY)
        swipe(1)
        on("Today")
        // Only one page is left once they are at rest.
        compose.onAllNodes(hasText("Photograph a meal")).assertCountEquals(0)
    }

    @Test fun aPageFollowsTheFingerAndGoesBackWhenLetGoEarly() {
        compose.awaitNumbers()
        val before = compose.onNodeWithText(ON_TODAY).fetchSemanticsNode().positionInRoot.x
        compose.onRoot().performTouchInput {
            down(Offset(width * 0.7f, height * 0.2f))
            repeat(10) { moveBy(Offset(-width * 0.03f, 0f), delayMillis = 50) }
        }
        compose.waitForIdle()
        val moved = before - compose.onNodeWithText(ON_TODAY).fetchSemanticsNode().positionInRoot.x
        val screen = compose.onRoot().fetchSemanticsNode().size.width
        assertTrue("the page moved by $moved of $screen", moved > screen * 0.2f && moved <= screen * 0.31f)
        // The next tab is beside it already.
        assertTrue(compose.shows(tab("Ball")))
        compose.onRoot().performTouchInput { advanceEventTime(500); up() }
        on("Today")
        assertEquals(before, compose.onNodeWithText(ON_TODAY).fetchSemanticsNode().positionInRoot.x, 0.5f)
        compose.onAllNodes(tab("Ball")).assertCountEquals(0)
    }

    @Test fun theFieldIsStillThereAfterASwipeAwayAndBack() {
        compose.openField()
        swipe(-1)
        on("Train")
        swipe(1)
        on("Today")
        compose.onNodeWithText(ON_FIELD).assertIsDisplayed()
        // A tap on the tab still starts Today over.
        swipe(-1)
        compose.openTab("Today")
        compose.onNodeWithText(ON_TODAY).assertExists()
        compose.waitUntil(WAIT_MS) { !compose.shows(hasText("Useful here")) }
    }

    @Test fun theSessionPickedInTrainIsStillThereAfterASwipeAwayAndBack() {
        compose.openTab("Train")
        for (session in listOf("Ball", "Upper")) {
            compose.tap(tab(session))
            swipe(-1)
            on("Food")
            swipe(1)
            on("Train")
            compose.onNode(tab(session)).assertIsSelected()
        }
    }

    @Test fun anOpenDrillAndAChoiceKeepSidewaysMovesToThemselves() {
        compose.openField()
        val choices = compose.onNodeWithText("Dribble").fetchSemanticsNode().boundsInRoot.center
        compose.onRoot().performTouchInput { swipe(choices, choices - Offset(width * 0.4f, 0f), durationMillis = 120) }
        on("Today")
        compose.onNodeWithText(ON_FIELD).assertIsDisplayed()
        compose.tap(described("Far-post finish, shoot, right side"))
        compose.awaitText("Useful here")
        swipe(-1)
        swipe(-1, height = 0.7f)
        on("Today")
        compose.onNodeWithText("Useful here").assertExists()
    }

    @Test fun whatWasTypedIsStillThereAfterASwipeAwayAndBack() {
        compose.openTab("Progress")
        compose.tap("Add a weigh-in")
        compose.awaitNode(hasSetTextAction())
        compose.onAllNodes(hasSetTextAction())[0].performTextReplacement("81.5")
        swipe(1)
        on("Food")
        swipe(-1)
        on("Progress")
        compose.onAllNodes(hasSetTextAction())[0].assertTextContains("81.5")
    }

    @Test fun aCoverAndASessionInProgressStay() {
        compose.follow("schedule")
        compose.awaitText("Add to calendar")
        swipe(-1)
        compose.onNodeWithText("Add to calendar").assertExists()
        compose.onAllNodes(isTab()).assertCountEquals(0)

        compose.follow("training/upper")
        compose.tap("Start guided")
        compose.awaitNode(described("Close the exercise"))
        swipe(-1)
        compose.onNode(described("Close the exercise")).assertIsDisplayed()
    }

    /** A quick swipe over a third of the screen: to the left with a [way] of -1, to the right with 1. */
    private fun swipe(way: Int, height: Float = 0.2f) {
        compose.onRoot().performTouchInput {
            val from = Offset(centerX - way * width * 0.17f, this.height * height)
            swipe(from, from + Offset(way * width * 0.34f, 0f), durationMillis = 120)
        }
        compose.waitForIdle()
    }

    private fun on(tab: String) {
        compose.onNode(tab(tab)).assertIsSelected()
    }
}
