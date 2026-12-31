package app.footyos.ui

import android.graphics.Color
import android.graphics.Rect
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isDialog
import androidx.compose.ui.test.isEnabled
import androidx.compose.ui.test.junit4.accessibility.disableAccessibilityChecks
import androidx.compose.ui.test.junit4.accessibility.enableAccessibilityChecks
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.tryPerformAccessibilityChecks
import androidx.test.filters.SdkSuppress
import app.footyos.data.local.MatchEntity
import app.footyos.data.local.MealEntryEntity
import app.footyos.data.local.PerformanceTestEntity
import app.footyos.data.local.WeightEntity
import app.footyos.data.local.WorkoutEntryEntity
import app.footyos.domain.ExerciseCatalog
import app.footyos.domain.drillPlan
import app.footyos.ui.theme.FootyOsTheme
import com.google.android.apps.common.testing.accessibility.framework.AccessibilityCheckResult.AccessibilityCheckResultType
import com.google.android.apps.common.testing.accessibility.framework.AccessibilityViewCheckResult
import com.google.android.apps.common.testing.accessibility.framework.checks.TextContrastCheck
import com.google.android.apps.common.testing.accessibility.framework.checks.TouchTargetSizeCheck
import com.google.android.apps.common.testing.accessibility.framework.integrations.espresso.AccessibilityValidator
import java.time.LocalDate
import java.util.Locale
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

/**
 * Walks through every screen and dialog of the app in the light and in the dark colors, and
 * has Android's accessibility checks measure each one as it is drawn: text against what is
 * behind it (4.5 to 1, or 3 to 1 for large text), and the size of everything that takes a tap
 * (48 by 48 dp). Everything found is gathered and reported at the end, so one run shows all
 * of it.
 *
 * The app is drawn by its own theme and shell in a bare activity, so the test can hand the
 * theme the colors to use. The checks need Android 14. The meal photo page isn't walked: it
 * only opens with a photo from the camera or the gallery.
 */
@SdkSuppress(minSdkVersion = 34)
class LooksTest {
    @get:Rule(order = 0) val fresh = FreshData()
    @get:Rule(order = 1) val compose = createAndroidComposeRule<ComponentActivity>()

    private var dark by mutableStateOf(false)
    private var colors = "light"
    private var screen = ""

    /** What the checks found, each thing once. */
    private val found = LinkedHashMap<String, String>()

    /** The parts of the screen that scroll up and down, and the band the bottom bar lies in, when a check starts. */
    private var scrolling = emptyList<Rect>()
    private var bar: Rect? = null

    private val validator = AccessibilityValidator()
        .setRunChecksFromRootView(true)
        // Nothing stops at the first find. They are gathered instead.
        .setThrowExceptionForErrors(false)
        .addCheckListener(AccessibilityValidator.AccessibilityCheckListener { _, results -> results.forEach(::note) })

    @Test fun contrastAndTapSizesInLightAndDark() {
        compose.activityRule.scenario.onActivity {
            // Under the system bars, like the real activity.
            it.enableEdgeToEdge(SystemBarStyle.auto(Color.TRANSPARENT, Color.TRANSPARENT), SystemBarStyle.auto(Color.TRANSPARENT, Color.TRANSPARENT))
        }
        compose.setContent {
            FootyOsTheme(dark = dark) {
                // Each pass starts the app over, on Today.
                key(dark) { FootyOsApp(link = null, onLinkOpened = {}) }
            }
        }
        for (pass in listOf(false, true)) {
            colors = if (pass) "dark" else "light"
            seed()
            compose.runOnUiThread { dark = pass }
            walk()
        }
        assertTrue("${found.size} findings:\n" + found.values.joinToString("\n"), found.isEmpty())
    }

    /** Something on every screen: a trend, a test, a match, a meal, and a session with one exercise left. */
    private fun seed() {
        clearAppData()
        val today = LocalDate.now()
        runBlocking {
            listOf(82.4, 82.1, 82.3, 81.9, 81.6).forEachIndexed { index, kilograms ->
                container.weightRepository.saveWeight(WeightEntity(today.minusDays(28L - index * 7).toString(), kilograms))
            }
            container.trainingRepository.savePerformanceTest(PerformanceTestEntity(date = today.minusDays(3).toString(), sprint10 = 1.82, sprint20 = 3.1, sprint30 = 4.3, broadJumpCm = 240.0))
            container.matchRepository.saveMatch(
                MatchEntity(
                    date = today.minusDays(10).toString(), minutes = 75,
                    rating = 7, energy = 6, speed = 8, firstTouch = 5, scanning = 4, weakFoot = 1, dribbling = 9,
                    goals = 3, assists = 2, notes = "Check my shoulder before the ball comes",
                ),
            )
            container.nutrition.repository.saveMeal(MealEntryEntity("looks", today.toString(), "Looks lunch", null, 640, 45, 70, 18), null)
            ExerciseCatalog.wednesday.mapNotNull(ExerciseCatalog::byId).filter { it.id != "swing" }.forEach {
                container.trainingRepository.saveWorkout(WorkoutEntryEntity(date = today.toString(), exerciseId = it.id, loadLb = 35.0, sets = it.drillPlan().sets, reps = 8, rpe = 7))
            }
        }
    }

    private fun walk() {
        compose.awaitText(ON_TODAY)
        check("Today")
        compose.onNode(described("Your week")).performClick()
        compose.awaitText("Add to calendar")
        check("Your week")
        compose.onNode(described("Back")).performClick()
        compose.awaitText(ON_TODAY)

        compose.openTab("Train")
        compose.openTab("Ball")
        compose.awaitText("Winger session")
        check("Train, ball session")
        compose.tap(described("Play Cut inside"))
        compose.awaitNode(isDialog())
        check("A move of the ball session")
        closeDialogs()

        compose.openTab("Upper")
        compose.awaitText("Upper body")
        compose.awaitNode(button("Start guided") and isEnabled())
        check("Train, upper body")
        compose.openTab("Power")
        compose.awaitText("Strength and power")
        compose.awaitNode(button("Start guided") and isEnabled())
        check("Train, strength and power")
        compose.tap("Kettlebell swing")
        compose.awaitText("Form cues")
        check("How an exercise is done")
        compose.tap("Personal bests and history")
        compose.awaitText("Personal bests")
        check("Personal bests")
        closeDialogs()

        compose.tap("Start guided")
        compose.awaitText("Start set 1")
        check("Guided, getting set")
        compose.onNode(described("All exercises")).performClick()
        compose.awaitText("2. Goblet squat")
        check("Guided, all exercises")
        closeDialogs()
        compose.tapUntil("Start set 1") { compose.shows(hasText("Set done")) }
        check("Guided, in a set")
        compose.tapUntil("Set done") { compose.shows(hasText("Add 15 s")) }
        check("Guided, resting")
        compose.onNode(described("Close the exercise")).performClick()
        compose.awaitText("Leave this exercise?")
        check("Guided, leaving")
        compose.tap("Log 1 set")
        compose.awaitNode(described("More load"))
        check("Guided, load and reps")
        compose.onNode(described("Close the exercise")).performClick()
        compose.tap("Leave without saving")
        compose.awaitNode(button("Just log") and isEnabled())

        compose.tap("Just log")
        compose.awaitNode(button("Save and finish") and isEnabled())
        check("Logging without the timer")
        compose.tapUntil("Save and finish") { compose.shows(hasText("Back to Today")) }
        check("Session finished")
        compose.tap("Back to Today")
        compose.awaitText(ON_TODAY)

        compose.openTab("Food")
        compose.awaitText("Photograph a meal")
        // A meal opened, so its delete button is measured too.
        compose.tap("Looks lunch")
        compose.awaitText("Delete meal")
        check("Food")
        compose.tap("Type it in")
        compose.awaitText("Save meal")
        check("Typing in a meal")
        compose.onNode(described("Back to Food")).performClick()
        compose.awaitText("Photograph a meal")
        compose.onNode(described("Food goals and photo setup")).performClick()
        compose.awaitText("Save goals")
        compose.tap("Gemini setup")
        compose.awaitText("Close setup")
        check("Food goals and photo setup")
        compose.onNode(described("Back to Food")).performClick()
        compose.awaitText("Photograph a meal")

        compose.openTab("Progress")
        compose.awaitText("Add a weigh-in")
        check("Progress")
        compose.tap("Add a weigh-in")
        compose.awaitText("Save weigh-in")
        check("Adding a weigh-in")
        compose.onNode(described("Back to Progress")).performClick()
        compose.tap("Add a test")
        compose.awaitText("Save test")
        check("Adding a test")
        compose.onNode(described("Back to Progress")).performClick()
        compose.tap(hasText("3 goals, 2 assists") and hasClickAction())
        compose.awaitText("How did it go?")
        check("Match review")
        compose.onNode(described("Back")).performClick()
        compose.awaitText("Add a weigh-in")
    }

    /** Measures the screen as it stands, then each further part of whatever scrolls in front. */
    private fun check(name: String) {
        screen = name
        measure()
        val scroller = if (compose.shows(isDialog())) scrollsVertically and hasAnyAncestor(isDialog()) else scrollsVertically
        repeat(MOST_STEPS) {
            val nodes = compose.onAllNodes(scroller).fetchSemanticsNodes()
            val index = nodes.indexOfFirst { node -> node.config[SemanticsProperties.VerticalScrollAxisRange].let { it.value() < it.maxValue() - 1f } }
            if (index < 0) return
            // Half of what is in view at a time, so everything stands whole in at least one of the steps.
            val step = nodes[index].size.height / 2f
            compose.onAllNodes(scroller)[index].performSemanticsAction(SemanticsActions.ScrollBy) { it(0f, step) }
            measure()
        }
    }

    private fun measure() {
        compose.waitForIdle()
        scrolling = compose.onAllNodes(scrollsVertically).fetchSemanticsNodes().map(::onScreen)
        bar = compose.onAllNodes(tab("Today")).fetchSemanticsNodes().firstOrNull()?.let(::onScreen)?.let { Rect(0, it.top, Int.MAX_VALUE, Int.MAX_VALUE) }
        // While switched on, the checks would also run with every tap the test makes, under the wrong name.
        compose.enableAccessibilityChecks(validator)
        try {
            // Every window the app has open is measured, whichever node this is called on.
            compose.onRoot(useUnmergedTree = true).tryPerformAccessibilityChecks()
        } finally {
            compose.disableAccessibilityChecks()
        }
    }

    private fun note(result: AccessibilityViewCheckResult) {
        val check = result.sourceCheckClass
        val contrast = check == TextContrastCheck::class.java
        if (!contrast && check != TouchTargetSizeCheck::class.java) return
        val failed = result.type == AccessibilityCheckResultType.ERROR || result.type == AccessibilityCheckResultType.WARNING
        // A contrast nobody could measure isn't a pass either.
        val unmeasured = contrast && result.resultId in NOT_MEASURED
        if (!failed && !unmeasured) return

        val element = result.element
        val says = element?.text?.toString()?.takeIf(String::isNotBlank) ?: element?.contentDescription?.toString() ?: element?.className?.toString() ?: "?"
        val place = element?.boundsInScreen?.let { Rect(it.left, it.top, it.right, it.bottom) }
        if (place != null && cutOff(place, says)) return
        val size = place?.let { "${it.width()} by ${it.height()} px at ${it.left}, ${it.top}" } ?: "nowhere"
        found.getOrPut("$colors ${check.simpleName} ${result.resultId} $says ${place?.width()} ${place?.height()}") {
            val what = if (unmeasured && !failed) "contrast not measured. " else ""
            "$colors, $screen: \"$says\" ($size): $what${result.getMessage(Locale.ENGLISH)}"
        }
    }

    /**
     * True for something that isn't whole on the screen: cut by the edge of the part that scrolls it, or
     * lying under the bottom bar. It is measured in another step, where it stands free.
     */
    private fun cutOff(place: Rect, says: String): Boolean {
        val band = bar
        if (band != null && place.bottom > band.top && says !in BAR_TABS) return true
        return scrolling.any { part -> Rect.intersects(part, place) && (place.top <= part.top + 1 || place.bottom >= part.bottom - 1) && place.height() < part.height() }
    }

    private fun closeDialogs() {
        val close = hasText("Close") and hasClickAction()
        compose.waitUntil("the dialogs to close", WAIT_MS) {
            if (!compose.shows(isDialog())) return@waitUntil true
            if (compose.shows(close)) compose.onAllNodes(close)[0].performClick()
            !compose.shows(isDialog())
        }
    }

    /** Where the visible part of [node] lies on the screen, in pixels. */
    private fun onScreen(node: SemanticsNode): Rect {
        val window = node.positionOnScreen - node.positionInWindow
        val bounds = node.boundsInWindow
        return Rect((bounds.left + window.x).toInt(), (bounds.top + window.y).toInt(), (bounds.right + window.x).toInt(), (bounds.bottom + window.y).toInt())
    }

    private companion object {
        const val MOST_STEPS = 8
        val BAR_TABS = setOf("Today", "Train", "Food", "Progress")

        /** The contrast check's ways of saying it had no picture to measure in, or found only one color where the text is. */
        val NOT_MEASURED = setOf(
            TextContrastCheck.RESULT_ID_HEURISTIC_COULD_NOT_GET_SCREENCAPTURE,
            TextContrastCheck.RESULT_ID_SCREENCAPTURE_DATA_HIDDEN,
            TextContrastCheck.RESULT_ID_SCREENCAPTURE_UNIFORM_COLOR,
        )
        val scrollsVertically = SemanticsMatcher.keyIsDefined(SemanticsProperties.VerticalScrollAxisRange)
    }
}
