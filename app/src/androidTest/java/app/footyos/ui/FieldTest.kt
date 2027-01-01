package app.footyos.ui

import android.content.pm.ActivityInfo
import android.content.res.Configuration
import android.graphics.Bitmap
import android.os.Build
import androidx.activity.compose.setContent
import androidx.compose.runtime.key
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.ComposeTimeoutException
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotDisplayed
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.click
import androidx.compose.ui.test.hasAnyDescendant
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isDialog
import androidx.compose.ui.test.isDisplayed
import androidx.compose.ui.test.isEnabled
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipe
import androidx.compose.ui.test.swipeUp
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.toSize
import app.footyos.MainActivity
import app.footyos.data.local.WorkoutEntryEntity
import app.footyos.domain.ExerciseCatalog
import app.footyos.domain.FieldDrills
import app.footyos.domain.drillPlan
import app.footyos.ui.components.Demo
import app.footyos.ui.theme.FootyOsTheme
import java.time.LocalDate
import kotlin.math.abs
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Rule
import org.junit.Test

/**
 * The whole field on Today's second page, and the drills on it. The phone's animations are off
 * unless a test switches them on. Small screens and large text are only how the app is shown, so
 * the phone's own settings for them stay as they are.
 */
class FieldTest {
    @get:Rule(order = 0) val fresh = FreshData()
    @get:Rule(order = 1) val animations = AnimatorScale(0f)
    @get:Rule(order = 2) val compose = createAndroidComposeRule<MainActivity>()

    private var turned = false
    private var shows = 0

    @After fun upright() {
        if (turned) turn(Configuration.ORIENTATION_PORTRAIT, ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED)
    }

    // ---- To the field and back ----

    @Test fun swipeShowsElevenDrills() {
        compose.awaitNumbers()
        compose.onNodeWithText(ON_FIELD).assertIsNotDisplayed()
        compose.onRoot().performTouchInput { swipe(Offset(centerX, height * 0.75f), Offset(centerX, height * 0.35f), durationMillis = 250) }
        compose.onNodeWithText(ON_FIELD).assertIsDisplayed()
        compose.onNodeWithText(ON_TODAY).assertIsNotDisplayed()
        compose.onNode(button("All")).assertIsSelected()

        val top = compose.onNode(button("All")).fetchSemanticsNode().boundsInRoot.bottom
        for (words in ELEVEN) {
            val spot = described(words) and SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Button)
            for ((what, matcher) in listOf("the dot" to spot, "the name" to nameOf(words))) {
                val place = assertWhole("$what of $words", matcher)
                assertTrue("$what of $words starts at ${place.top}, over the choices, which end at $top", place.top >= top)
            }
        }
        assertNamesStandFree("this phone")
    }

    @Test fun lettingGoHalfwaySettlesOnTheNearerView() {
        compose.awaitNumbers()
        val before = compose.onNodeWithText(ON_TODAY).fetchSemanticsNode().positionInRoot.y
        drag(0.3f)
        val during = compose.onNodeWithText(ON_TODAY).fetchSemanticsNode().positionInRoot.y
        val height = compose.onRoot().fetchSemanticsNode().size.height
        assertTrue("the page moves with the finger, also with the animations off: from $before to $during", before - during > height * 0.2f)
        letGo()
        compose.onNodeWithText(ON_TODAY).assertIsDisplayed()
        compose.onNodeWithText(ON_FIELD).assertIsNotDisplayed()

        drag(0.7f)
        letGo()
        compose.onNodeWithText(ON_FIELD).assertIsDisplayed()
        compose.onNodeWithText(ON_TODAY).assertIsNotDisplayed()
    }

    /**
     * A flick of 300 dp in a quarter of a second. On a screen this small the first page is taller
     * than the screen, so the flick starts on a page that scrolls by itself.
     */
    @Test fun aFlickFromTheEndOfASmallFirstPageReachesTheField() {
        fun flick() {
            val dp = pixelsPerDp()
            compose.onRoot().performTouchInput { swipe(Offset(180 * dp, 450 * dp), Offset(180 * dp, 150 * dp), durationMillis = 250) }
        }
        for (animated in listOf(false, true)) {
            val how = "animations ${if (animated) "on" else "off"}"
            show(SMALL_PHONE, animated = animated)
            compose.toEndOfFirstPage()
            compose.onNode(described("Drills on the field")).assertIsDisplayed()
            flick()
            assertTrue("one flick from the end of the first page must reach the field, $how", compose.onNodeWithText(ON_FIELD).isDisplayed())

            show(SMALL_PHONE, animated = animated)
            compose.awaitNumbers()
            flick()
            compose.waitForIdle()
            compose.mainClock.advanceTimeBy(1_000)
            flick()
            assertTrue("two flicks from the top of the first page must reach the field, $how", compose.onNodeWithText(ON_FIELD).isDisplayed())
        }
    }

    /** So short that only its speed can turn the page: 100 dp in 70 ms. */
    @Test fun aQuickFlickTurnsThePageBothWays() {
        fun flick(down: Boolean) = compose.onRoot().performTouchInput {
            val way = if (down) 100.dp.toPx() else -100.dp.toPx()
            swipe(center, center + Offset(0f, way), durationMillis = 70)
        }
        for (animated in listOf(false, true)) {
            val how = "animations ${if (animated) "on" else "off"}"
            show(animated = animated)
            compose.awaitNumbers()
            flick(down = false)
            assertTrue("a flick up must reach the field, $how", compose.onNodeWithText(ON_FIELD).isDisplayed())
            assertFalse("the first page must be gone, $how", compose.onNodeWithText(ON_TODAY).isDisplayed())
            flick(down = true)
            assertTrue("a flick down must reach the first page, $how", compose.onNodeWithText(ON_TODAY).isDisplayed())
            assertFalse("the field's page must be gone, $how", compose.onNodeWithText(ON_FIELD).isDisplayed())
        }
    }

    @Test fun backGoesDrillFieldTodayOut() {
        compose.openField()
        compose.tap("Shoot")
        open(FAR_POST)
        back()
        compose.onNodeWithText("Useful here").assertDoesNotExist()
        compose.onNodeWithText(ON_FIELD).assertIsDisplayed()
        compose.onNode(button("Shoot")).assertIsSelected()
        assertEquals(SHOOT, onTheField())
        back()
        compose.onNodeWithText(ON_TODAY).assertIsDisplayed()
        compose.onNodeWithText(ON_FIELD).assertIsNotDisplayed()
        compose.runOnUiThread { assertFalse("the next Back leaves the app", compose.activity.onBackPressedDispatcher.hasEnabledCallbacks()) }
    }

    @Test fun theTodayTabStartsOverAndBackFromAnotherTabDoesNot() {
        compose.openField()
        compose.tap("Receive")
        compose.openTab("Train")
        back()
        compose.onNodeWithText(ON_FIELD).assertIsDisplayed()
        compose.onNode(button("Receive")).assertIsSelected()
        assertEquals(listOf(HALF_TURN, FIRST_TOUCH), onTheField())

        open(HALF_TURN)
        compose.openTab("Today")
        compose.onNodeWithText(ON_TODAY).assertIsDisplayed()
        compose.onNodeWithText("Useful here").assertDoesNotExist()
        compose.openField()
        compose.onNode(button("All")).assertIsSelected()
        assertEquals(ELEVEN, onTheField())
    }

    @Test fun aLinkToTodayShowsItsFirstScreen() {
        compose.openField()
        compose.follow("today")
        assertFirstScreen("from the field")

        compose.openField()
        open(HALF_TURN)
        compose.follow("today")
        assertFirstScreen("from an open drill")

        compose.openField()
        open(HALF_TURN)
        compose.openTab("Food")
        compose.follow("today")
        assertFirstScreen("from another tab, with a drill left open")
    }

    @Test fun aFinishedSessionLeadsToTheFirstScreen() {
        // All but one exercise is logged, so saving that one ends the session.
        runBlocking {
            ExerciseCatalog.wednesday.mapNotNull(ExerciseCatalog::byId).filter { it.id != "swing" }.forEach {
                container.trainingRepository.saveWorkout(WorkoutEntryEntity(date = LocalDate.now().toString(), exerciseId = it.id, loadLb = null, sets = it.drillPlan().sets, reps = null, rpe = null))
            }
        }
        compose.openField()
        open(HALF_TURN)
        compose.openTab("Train")
        compose.openTab("Power")
        compose.awaitNode(button("Just log") and isEnabled())
        compose.tap("Just log")
        compose.tapUntil("Save and finish") { compose.shows(hasText("Back to Today")) }
        compose.tap("Back to Today")
        assertFirstScreen("after a finished session")
    }

    // ---- A drill ----

    /** One finger lifts from the button back up, and another from a drill while the pages are on their way. */
    @Test fun noDrillOpensWhileThePagesLeaveTheField() {
        show(animated = true)
        compose.openField()
        fun middle(words: String) = compose.onNode(described(words)).fetchSemanticsNode().boundsInRoot.center
        val up = middle("Back to today")
        val dot = middle(HALF_TURN)
        compose.onRoot().performTouchInput {
            down(0, up)
            down(1, dot)
            advanceEventTime(60)
            up(0)
            advanceEventTime(50)
            up(1)
        }
        assertFirstScreen("after the button back up")
    }

    @Test fun shootThenFarPostFinish() {
        compose.openField()
        compose.tap("Shoot")
        assertEquals(SHOOT, onTheField())
        open(FAR_POST)
        compose.onNodeWithText("Start here").assertIsDisplayed()
        compose.onNodeWithText("Useful here").assertIsDisplayed()
        compose.onNode(heading("Far-post finish")).assertIsDisplayed()
        for (words in listOf(
            "Right side, 2 × 5 shots",
            "Put a cone level with the penalty spot, 12 m to the right of it.",
            "Start 33 m from the goal line. Dribble fast and pass the cone on the outside.",
            "Shoot low across the goal with your right foot, inside the far post.",
            "In a match",
            "When you are behind the left back and the keeper guards the near post.",
        )) compose.onNodeWithText(words).reach().assertIsDisplayed()
    }

    @Test fun flippedToTheLeft() {
        compose.openField()
        open(FAR_POST)
        val middle = compose.onRoot().fetchSemanticsNode().size.width / 2f
        fun startHere() = compose.onNodeWithText("Start here").fetchSemanticsNode().boundsInRoot.center.x
        assertTrue("it starts on the right", startHere() > middle)

        compose.tap("Show on the left side")
        assertTrue("flipped, it starts on the left", startHere() < middle)
        compose.onNodeWithText("Left side, 2 × 5 shots").assertExists()
        compose.onNodeWithText("Put a cone level with the penalty spot, 12 m to the left of it.").assertExists()
        compose.onNodeWithText("Shoot low across the goal with your left foot, inside the far post.").assertExists()
        compose.onNodeWithText("When you are behind the right back and the keeper guards the near post.").assertExists()
        compose.tap("Show on the right side")
        compose.onNodeWithText("Right side, 2 × 5 shots").assertExists()
        assertTrue("flipped back, it starts on the right", startHere() > middle)

        // One in the middle has no other side. A tap on the name opens a drill too.
        compose.tap(described("Close"))
        compose.onNode(nameOf(BOX_EDGE)).performClick()
        compose.onNodeWithText("In the middle, 2 × 5 shots").assertExists()
        assertFalse(compose.shows(hasText("Show on the", substring = true)))
    }

    @Test fun watchTheMoveOnlyWhereThereIsAClip() {
        compose.openField()
        for (words in ELEVEN) {
            val name = words.substringBefore(',')
            val clip = clipOf(FieldDrills.all.single { it.name == name })
            assertEquals("a clip of $words", words in WITH_CLIP && Demo.moves.isNotEmpty(), clip != null)
            open(words)
            assertEquals("a button to the clip of $words", clip != null, compose.shows(button("Watch the move")))
            if (clip != null) {
                watch(clip.name)
                // It opens on the side the drill is shown on.
                compose.onNode(button(if (words.endsWith("right side")) "Right wing" else "Left wing")).assertIsSelected()
                compose.tap("Close")
                compose.onNode(isDialog()).assertDoesNotExist()
                compose.tap(button("Show on the", substring = true))
                watch(clip.name)
                compose.onNode(button(if (words.endsWith("right side")) "Left wing" else "Right wing")).assertIsSelected()
                compose.tap("Close")
            }
            compose.tap(described("Close"))
        }
    }

    /** The finger comes down where the next drill stands, again and again from the moment the first one is told to close. */
    @Test fun aTapRightAfterClosingADrillOpensTheNext() {
        show(animated = true)
        compose.openField()
        val next = compose.onNode(described(CUT_INSIDE)).fetchSemanticsNode().boundsInRoot.center
        open(FAR_POST)
        compose.mainClock.autoAdvance = false
        compose.onNode(described("Close")).performClick()
        var waited = 0
        while (!compose.shows(heading("Cut inside"))) {
            // Closing takes 300 ms.
            assertTrue("no tap counted in the first $waited ms after closing", waited < 500)
            compose.mainClock.advanceTimeBy(100)
            waited += 100
            compose.onRoot().performTouchInput { click(next) }
            compose.mainClock.advanceTimeByFrame()
            compose.mainClock.advanceTimeByFrame()
        }
        compose.mainClock.autoAdvance = true
        compose.onNode(heading("Cut inside")).assertIsDisplayed()
        compose.onNodeWithText("Left side, 2 × 5 shots").assertExists()
        compose.onNode(heading("Far-post finish")).assertDoesNotExist()
    }

    @Test fun stillAtOnceWithAnimationsOff() {
        compose.toEndOfFirstPage()
        compose.waitForIdle()
        // From here the test moves the clock itself, one frame at a time, to catch each change on its first frame.
        compose.mainClock.autoAdvance = false
        atOnce("coming to the field", described("Drills on the field")) { compose.onNodeWithText(ON_FIELD).isDisplayed() }
        atOnce("opening a drill", described(FAR_POST)) { compose.shows(hasText("Useful here")) }
        atOnce("closing it", described("Close")) { !compose.shows(hasText("Useful here")) }
        atOnce("going back to the first screen", described("Back to today")) { compose.onNodeWithText(ON_TODAY).isDisplayed() }
    }

    // ---- Turning the phone ----

    @Test fun turningThePhoneKeepsTheDrill() {
        compose.openField()
        compose.tap("Shoot")
        open(FAR_POST)
        compose.tap("Show on the left side")

        turn(Configuration.ORIENTATION_LANDSCAPE, ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE)
        compose.awaitText("Left side, 2 × 5 shots")
        compose.onNodeWithText("Start here").assertIsDisplayed()
        compose.onNodeWithText("Left side, 2 × 5 shots").reach().assertIsDisplayed()
        compose.tap(described("Close"))
        compose.onNodeWithText(ON_FIELD).assertExists()
        compose.onNode(button("Shoot")).assertIsSelected()
        assertEquals(SHOOT, onTheField())
        // On its side the phone is too low for the field, so its page scrolls to the drills.
        open(CUT_INSIDE)

        turn(Configuration.ORIENTATION_PORTRAIT, ActivityInfo.SCREEN_ORIENTATION_PORTRAIT)
        compose.awaitNode(heading("Cut inside"))
        assertWhole("the panel's name", heading("Cut inside"))
        compose.tap(described("Close"))
        compose.onNodeWithText(ON_FIELD).assertIsDisplayed()
        assertEquals(SHOOT, onTheField())
    }

    @Test fun turningThePhoneKeepsTheClipOpen() {
        assumeTrue("built without the private clips", Demo.cutInside != null)
        val clip = checkNotNull(Demo.cutInside).name
        compose.openField()
        open(CUT_INSIDE)
        compose.tap("Show on the right side")
        watch(clip)

        turn(Configuration.ORIENTATION_LANDSCAPE, ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE)
        awaitClip(clip)
        compose.onNode(button("Right wing")).assertIsSelected()
        compose.tap("Close")
        compose.onNode(isDialog()).assertDoesNotExist()
        compose.onNodeWithText("Right side, 2 × 5 shots").assertExists()

        turn(Configuration.ORIENTATION_PORTRAIT, ActivityInfo.SCREEN_ORIENTATION_PORTRAIT)
        compose.awaitText("Right side, 2 × 5 shots")
        compose.onNode(isDialog()).assertDoesNotExist()
    }

    // ---- Small screens, large text and screen readers ----

    @Test fun smallScreenAndLargeText() {
        for (text in listOf(1f, 2f)) {
            val screen = "360 x 640 dp, text at ${(text * 100).toInt()} %"
            show(SMALL_PHONE, text)
            compose.openField()
            // The choices run off the side and scroll there.
            compose.tap("Receive")
            assertEquals(listOf(HALF_TURN, FIRST_TOUCH), onTheField())
            compose.tap("All")
            assertNamesStandFree(screen)
            val lines = compose.onNode(nameOf(FIRST_TOUCH)).fetchSemanticsNode().config[SemanticsProperties.Text].single().text.lines().size
            assertEquals("lines of the longest name, $screen", if (text == 1f) 1 else 2, lines)
            for (words in ELEVEN) {
                compose.bringDrill(words)
                assertWhole("the dot of $words, $screen", described(words))
                assertWhole("the name of $words, $screen", nameOf(words))
                open(words)
                assertWhole("the panel's name for $words, $screen", heading(words.substringBefore(',')))
                val cross = assertWhole("the cross for $words, $screen", described("Close"))
                for (label in listOf("Start here", "Useful here")) {
                    val place = assertWhole("$label for $words, $screen", hasText(label))
                    assertTrue("$label for $words lies under the panel, $screen", place.bottom <= cross.top)
                }
                compose.onNode(described("Close")).performClick()
                compose.onNodeWithText("Useful here").assertDoesNotExist()
            }
        }

        // And on this phone with large text.
        show(text = 2f)
        compose.openField()
        assertNamesStandFree("this phone, text at 200 %")
        for (words in ELEVEN) {
            compose.bringDrill(words)
            assertWhole("the dot of $words, this phone, text at 200 %", described(words))
            assertWhole("the name of $words, this phone, text at 200 %", nameOf(words))
        }
    }

    @Test fun aSmallPanelScrollsUnderItsNameAndCross() {
        show(SMALL_PHONE, text = 2f)
        compose.openField()
        // The field page is taller than this screen too, and a finger scrolls it.
        val dp = pixelsPerDp()
        compose.onRoot().performTouchInput { swipe(Offset(180 * dp, 400 * dp), Offset(180 * dp, 250 * dp), durationMillis = 400) }
        assertTrue("a finger scrolls the field page", scrolled(hasText(ON_FIELD)) > 0f)

        open(FIRST_TOUCH)
        val name = heading("First touch away")
        val last = button("Show on the right side")
        val nameAt = assertWhole("the panel's name", name)
        val crossAt = assertWhole("the cross", described("Close"))
        assertFalse("the words are longer than the panel", compose.onNode(last).isDisplayed())

        compose.onNode(scrollsUpAndDown() and hasAnyDescendant(last)).performTouchInput { swipeUp() }
        assertTrue("a finger scrolls the panel", scrolled(last) > 0f)
        compose.scrollPage(last) { it.maxValue() }
        assertWhole("the panel's last button", last)
        assertEquals("the name stays where it is", nameAt, assertWhole("the panel's name", name))
        assertEquals("the cross stays where it is", crossAt, assertWhole("the cross", described("Close")))
        compose.onNode(described("Close")).performClick()
        compose.onNodeWithText("Useful here").assertDoesNotExist()
        assertEquals(ELEVEN, onTheField())
    }

    @Test fun aScreenReaderFindsNothingOfTheFieldBehindADrill() {
        compose.openField()
        val field = ELEVEN + listOf(ON_FIELD, "Back to today", "All", "Shoot", "Dribble", "Pass", "Receive")
        // The last choice can be off the side.
        awaitRead("the field") { read -> (field - "Receive").filter { it !in read } }

        open(FAR_POST)
        awaitRead("the drill") { read -> listOf("Far-post finish", "Close", "Start here", "Useful here").filter { it !in read } }
        awaitRead("the field being gone behind the drill") { read -> field.filter { it in read } }

        compose.onNode(described("Close")).performClick()
        awaitRead("the field after the drill") { read -> (field - "Receive").filter { it !in read } }
    }

    // ---- What the tests share ----

    /**
     * Opens the app anew in place of what is on show: as on a screen of this [size], or of this
     * phone without one, and with this size of [text].
     */
    private fun show(size: DpSize? = null, text: Float = 1f, animated: Boolean = false) {
        animations.set(if (animated) 1f else 0f)
        val show = ++shows
        compose.runOnUiThread {
            compose.activity.setContent { key(show) { FootyOsTheme { AsOnPhone(size, text) { FootyOsApp(link = null, onLinkOpened = {}) } } } }
        }
    }

    /** How many pixels a dp is on the [SMALL_PHONE]. */
    private fun pixelsPerDp(): Float = compose.onRoot().fetchSemanticsNode().size.let { minOf(it.width / SMALL_PHONE.width.value, it.height / SMALL_PHONE.height.value) }

    private fun open(words: String) {
        compose.bringDrill(words).performClick()
        compose.onNode(heading(words.substringBefore(','))).assertIsDisplayed()
    }

    private fun assertFirstScreen(how: String) {
        compose.awaitText(ON_TODAY)
        assertTrue("the first screen must show $how", compose.onNodeWithText(ON_TODAY).isDisplayed())
        assertFalse("the field's page must be gone $how", compose.onNodeWithText(ON_FIELD).isDisplayed())
        assertFalse("no drill may be open $how", compose.shows(hasText("Useful here")))
    }

    private fun back() {
        compose.waitForIdle()
        compose.runOnUiThread { compose.activity.onBackPressedDispatcher.onBackPressed() }
    }

    private fun watch(clip: String) {
        compose.tap("Watch the move")
        awaitClip(clip)
    }

    /** Waits until the clip is open and shows its first picture. */
    private fun awaitClip(name: String) {
        compose.awaitNode(described("Demonstration: $name"))
        compose.waitUntil("the clip $name to show its first picture", WAIT_MS) { !compose.shows(hasText("Loading demo…")) }
        compose.onNodeWithText("Retry demo").assertDoesNotExist()
    }

    /** Moves a finger up by this [share] of the screen and keeps it there. */
    private fun drag(share: Float) = compose.onRoot().performTouchInput {
        down(Offset(centerX, height * 0.85f))
        repeat(20) { moveBy(Offset(0f, -height * share / 20)) }
    }

    /** Lifts the finger of [drag] after it has stood still, so it has no speed. */
    private fun letGo() = compose.onRoot().performTouchInput {
        advanceEventTime(200)
        up()
    }

    /** Turns the phone by asking for an [orientation] the way an app can, and waits until the screen [lies] so. */
    private fun turn(lies: Int, orientation: Int) {
        turned = true
        compose.waitForIdle()
        compose.runOnUiThread { compose.activity.requestedOrientation = orientation }
        waitFor("the phone to turn") {
            var now = Configuration.ORIENTATION_UNDEFINED
            compose.activityRule.scenario.onActivity { now = it.resources.configuration.orientation }
            now == lies
        }
    }

    /** Taps what matches [tap] and compares the first frame on which the change is [there] with the screen a second later. */
    private fun atOnce(change: String, tap: SemanticsMatcher, there: () -> Boolean) {
        compose.onNode(tap).performClick()
        waitFor(change) {
            compose.mainClock.advanceTimeByFrame()
            there()
        }
        val first = picture()
        compose.mainClock.advanceTimeBy(1_000)
        assertEquals("$change must be finished on its first frame", 0, difference(first, picture()))
    }

    private fun picture(): Bitmap = compose.onRoot().captureToImage().asAndroidBitmap().copy(Bitmap.Config.ARGB_8888, false)

    /** The drills that stand on the field now. Behind an open drill they are composed, but have no place. */
    private fun onTheField(): List<String> =
        ELEVEN.filter { words -> compose.onAllNodes(described(words)).fetchSemanticsNodes().any { it.layoutInfo.isPlaced } }

    private fun scrolled(holding: SemanticsMatcher): Float =
        compose.onNode(scrollsUpAndDown() and hasAnyDescendant(holding)).fetchSemanticsNode().config[SemanticsProperties.VerticalScrollAxisRange].value()

    /** Fails unless all of the node that matches is on the screen and over the tabs. Gives back where it lies. */
    private fun assertWhole(what: String, matcher: SemanticsMatcher): Rect {
        val node = compose.onNode(matcher).fetchSemanticsNode()
        assertTrue("$what has no place on the screen", node.layoutInfo.isPlaced)
        val seen = node.boundsInRoot
        val size = node.size
        assertTrue("$what is cut off: $seen shows of $size", abs(seen.width - size.width) <= 1 && abs(seen.height - size.height) <= 1)
        val bar = compose.barTop()
        assertTrue("$what ends at ${seen.bottom}, under the tabs, which start at $bar", seen.bottom <= bar + 1)
        return seen
    }

    /**
     * Fails where a name on the field leaves the page at the side, or touches a dot or another
     * name. It counts a name as the library places it, with what it keeps free above and below
     * the letters. A pixel is left for rounding.
     */
    private fun assertNamesStandFree(screen: String) {
        fun whole(node: SemanticsNode) = Rect(node.positionInRoot, node.size.toSize())
        val page = whole(compose.onNode(scrollsUpAndDown() and hasAnyDescendant(hasText(ON_FIELD))).fetchSemanticsNode())
        val spots = ELEVEN.map { whole(compose.onNode(described(it)).fetchSemanticsNode()) }
        val names = ELEVEN.map { whole(compose.onNode(nameOf(it)).fetchSemanticsNode()) }
        names.forEachIndexed { index, name ->
            val what = "the name of ${ELEVEN[index]}, $screen,"
            assertTrue("$what leaves the page: $name in $page", name.left >= page.left && name.right <= page.right)
            names.forEachIndexed { other, place -> if (other > index) assertFalse("$what lies on the name of ${ELEVEN[other]}", name.deflate(1f).overlaps(place)) }
            spots.forEachIndexed { other, spot ->
                val nearest = Offset(spot.center.x.coerceIn(name.left, name.right), spot.center.y.coerceIn(name.top, name.bottom))
                // The dot is 32 dp across, in the middle of the 48 dp that take the touch.
                assertTrue("$what lies on the dot of ${ELEVEN[other]}", (spot.center - nearest).getDistance() >= spot.width / 3 - 1)
            }
        }
    }

    /**
     * Waits until [missing] finds nothing wrong with all the words a screen reader gets from the
     * screen, and otherwise says what was wrong at the last look.
     */
    private fun awaitRead(what: String, missing: (Set<String>) -> List<String>) {
        var wrong = emptyList<String>()
        try {
            compose.waitUntil(WAIT_MS) {
                wrong = missing(read())
                wrong.isEmpty()
            }
        } catch (_: ComposeTimeoutException) {
            // Said below, with the words.
        }
        assertEquals("$what, as a screen reader gets it, is wrong in", emptyList<String>(), wrong)
    }

    /** All the words and descriptions that a screen reader finds on the screen now. */
    private fun read(): Set<String> = buildSet {
        // Otherwise Android may answer with what it kept from before the last change.
        if (Build.VERSION.SDK_INT >= 34) instrumentation.uiAutomation.clearCache()
        Screen.find { node ->
            node.text?.let { add(it.toString()) }
            node.contentDescription?.let { add(it.toString()) }
            false
        }
    }

    private fun button(text: String, substring: Boolean) = hasText(text, substring = substring) and SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Button)

    /** The name of an open drill, on its panel. */
    private fun heading(name: String) = hasText(name) and SemanticsMatcher.keyIsDefined(SemanticsProperties.Heading)

    /** The name on the field beside the dot that a screen reader names [words]. It may be on two lines, and is kept from the screen reader. */
    private fun nameOf(words: String): SemanticsMatcher {
        val name = words.substringBefore(',')
        return SemanticsMatcher("is the name \"$name\" on the field") { node ->
            SemanticsProperties.HideFromAccessibility in node.config &&
                node.config.getOrNull(SemanticsProperties.Text).orEmpty().any { it.text.replace('\n', ' ') == name }
        }
    }

    private companion object {
        const val CUT_INSIDE = "Cut inside, shoot, left side"
        const val BOX_EDGE = "Box-edge shot, shoot, in the middle"
        const val FAR_POST = "Far-post finish, shoot, right side"
        const val CRUYFF_TURN = "Cruyff turn, dribble, right side"
        const val HALF_TURN = "Half turn, receive, in the middle"
        const val FIRST_TOUCH = "First touch away, receive, left side"

        val SHOOT = listOf(CUT_INSIDE, BOX_EDGE, FAR_POST)

        /** The drills that have a clip in a build with the private clips. Without those none has. */
        val WITH_CLIP = listOf(
            CUT_INSIDE, "Body feint, dribble, left side", "Stop and go, dribble, left side", CRUYFF_TURN,
            FAR_POST, "Cross, pass, right side", FIRST_TOUCH,
        )

        /** Every drill, as a screen reader names its dot. */
        val ELEVEN = SHOOT + listOf(
            "Body feint, dribble, left side", "Stop and go, dribble, left side", CRUYFF_TURN,
            "Cross, pass, right side", "Switch of play, pass, right side", "Overlap, pass, right side",
            HALF_TURN, FIRST_TOUCH,
        )
    }
}
