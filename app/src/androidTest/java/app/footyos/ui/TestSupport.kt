package app.footyos.ui

import android.app.Instrumentation
import android.app.UiAutomation
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Rect
import android.net.Uri
import android.os.ParcelFileDescriptor
import android.os.SystemClock
import android.provider.Settings
import android.view.accessibility.AccessibilityNodeInfo
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.ScrollAxisRange
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasAnyDescendant
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isEnabled
import androidx.compose.ui.test.junit4.AndroidComposeTestRule
import androidx.compose.ui.test.junit4.ComposeTestRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.room.Room
import androidx.test.ext.junit.rules.ActivityScenarioRule
import androidx.test.platform.app.InstrumentationRegistry
import app.footyos.FootyOsApplication
import app.footyos.MainActivity
import app.footyos.data.AppContainer
import app.footyos.data.TrainingRepository
import app.footyos.data.local.FootyDatabase
import java.time.DayOfWeek
import java.util.concurrent.TimeoutException
import kotlin.math.abs
import kotlinx.coroutines.runBlocking
import org.junit.rules.ExternalResource

/** Long enough for a slow emulator to read its storage, start a video or answer a tap. */
internal const val WAIT_MS = 20_000L

/** More clearly differing pixels than this between two pictures of a clip means the figure in it moved. */
internal const val CLIP_MOVED = 200

/** Words that stand on Today and nowhere else, whatever day of the week the test runs on. */
internal const val ON_TODAY = "Weigh in"

internal val instrumentation: Instrumentation get() = InstrumentationRegistry.getInstrumentation()
internal val appContext: Context get() = instrumentation.targetContext
internal val container: AppContainer get() = (appContext.applicationContext as FootyOsApplication).container

/** The rule that runs the real app, as each test that needs it declares it. */
internal typealias AppRule = AndroidComposeTestRule<ActivityScenarioRule<MainActivity>, MainActivity>

/** Runs [command] as the phone's shell user and gives back what it printed. */
internal fun shell(command: String): String =
    ParcelFileDescriptor.AutoCloseInputStream(instrumentation.uiAutomation.executeShellCommand(command)).use { it.readBytes().decodeToString() }

/**
 * Puts the app's storage back to how a new install has it: no weigh-ins, meals, sets, tests
 * or matches, the food goals a new install starts with, every reminder off and the coach's
 * voice silent. The weekly calorie change is the one thing that can't be taken back from
 * here, so tests read it instead of assuming it.
 */
internal fun clearAppData() {
    // The container keeps its database to itself, and offers no way to empty it.
    val database = AppContainer::class.java.getDeclaredField("database").apply { isAccessible = true }.get(container) as FootyDatabase
    database.clearAllTables()
    runBlocking {
        container.settingsRepository.updateMacros(protein = 170, carbs = 250, fat = 70)
        DayOfWeek.entries.forEach { container.settingsRepository.setReminderDay(it, false) }
        // Takes the alarms of the days that were on away again.
        container.reminderScheduler.sync()
    }
    appContext.getSharedPreferences("training", 0).edit().clear().putBoolean("audio", false).commit()
}

/** Empties the app's storage before the app is opened, so no test sees what another one left. */
class FreshData : ExternalResource() {
    override fun before() = clearAppData()
}

/** A database of its own for a screen shown without the rest of the app. It is gone when the test ends. */
class OwnStorage : ExternalResource() {
    lateinit var database: FootyDatabase
        private set
    val training: TrainingRepository by lazy { TrainingRepository(database.trainingDao()) }

    override fun before() {
        database = Room.inMemoryDatabaseBuilder(appContext, FootyDatabase::class.java).build()
    }

    override fun after() = database.close()
}

/**
 * Sets how long the phone's animations last, as a multiple of normal, to [start] before the app
 * is opened and later to whatever a test [set]s. The phone gets its own setting back afterwards.
 * The app's theme reads it when it is first drawn.
 */
class AnimatorScale(private val start: Float) : ExternalResource() {
    private var phones = "null"

    override fun before() {
        phones = shell("settings get global $SETTING").trim()
        try {
            set(start)
        } catch (failed: Throwable) {
            // A rule that fails here isn't asked to clean up.
            after()
            throw failed
        }
    }

    fun set(scale: Float) {
        shell("settings put global $SETTING $scale")
        waitFor("the phone's animations to be at $scale") { Settings.Global.getFloat(appContext.contentResolver, SETTING, 1f) == scale }
    }

    override fun after() {
        if (phones.toFloatOrNull() == null) shell("settings delete global $SETTING") else shell("settings put global $SETTING $phones")
    }

    private companion object {
        const val SETTING = Settings.Global.ANIMATOR_DURATION_SCALE
    }
}

/** Waits until [condition] holds, looking again every few milliseconds. For what Compose's own waiting can't see. */
internal fun waitFor(what: String, timeout: Long = WAIT_MS, condition: () -> Boolean) {
    val end = SystemClock.uptimeMillis() + timeout
    while (!condition()) {
        if (SystemClock.uptimeMillis() > end) throw AssertionError("Waited ${timeout / 1000} s for $what")
        // The pause between two looks, not a wait of its own.
        SystemClock.sleep(25)
    }
}

// ---- Compose ----

internal fun ComposeTestRule.shows(matcher: SemanticsMatcher): Boolean = onAllNodes(matcher).fetchSemanticsNodes().isNotEmpty()

/**
 * [shows] for a wait that looks again. While another window lies over the app, such as a
 * question Android asks, the app is paused and the test library finds no screen of it at all,
 * which it reports by throwing. To a wait that only means "not there yet".
 */
internal fun ComposeTestRule.showsYet(matcher: SemanticsMatcher): Boolean = try {
    shows(matcher)
} catch (covered: IllegalStateException) {
    if (covered.message?.startsWith(NO_SCREEN) != true) throw covered
    false
}

/** How the test library's complaint starts when no screen of the app is in front. */
private const val NO_SCREEN = "No compose hierarchies found in the app"

/** Screens draw once their storage is read, which Compose's own idle check doesn't wait for. */
internal fun ComposeTestRule.awaitNode(matcher: SemanticsMatcher, timeout: Long = WAIT_MS) =
    waitUntil("a node that ${matcher.description}", timeout) { showsYet(matcher) }

internal fun ComposeTestRule.awaitText(text: String, timeout: Long = WAIT_MS) = awaitNode(hasText(text), timeout)

/** Something to tap that reads [text]. */
internal fun button(text: String): SemanticsMatcher = hasText(text) and hasClickAction()

/** Something to tap that a screen reader names [description]. */
internal fun described(description: String): SemanticsMatcher = hasContentDescription(description)

/** An entry of the bottom bar or of the Train switch. Both are tabs to a screen reader. */
internal fun isTab(): SemanticsMatcher = SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Tab)

internal fun tab(name: String): SemanticsMatcher = hasText(name) and isTab()

/** What a slider or a switch says its value is. */
internal fun saysState(value: String): SemanticsMatcher = SemanticsMatcher.expectValue(SemanticsProperties.StateDescription, value)

/** Brings the node into view where it lies in something that scrolls, and leaves it alone where it doesn't. */
internal fun SemanticsNodeInteraction.reach(): SemanticsNodeInteraction = apply {
    try {
        performScrollTo()
    } catch (_: AssertionError) {
        // Nothing around it scrolls, so it is where it will be.
    }
}

/** Waits for the one node that matches, scrolls to it and taps it. */
internal fun ComposeTestRule.tap(matcher: SemanticsMatcher) {
    awaitNode(matcher)
    onNode(matcher).reach().performClick()
}

internal fun ComposeTestRule.tap(text: String) = tap(button(text))

internal fun ComposeTestRule.openTab(name: String) = tap(tab(name))

/**
 * Taps the button reading [text] until [done]. The session screens pass over a tap that comes
 * within a moment of their button changing, so that a double tap can't count twice. A test
 * taps faster than that, so one tap may not be enough.
 */
internal fun ComposeTestRule.tapUntil(text: String, timeout: Long = WAIT_MS, done: () -> Boolean) {
    val wanted = button(text) and isEnabled()
    waitUntil("a tap on \"$text\" to count", timeout) {
        if (done()) return@waitUntil true
        if (shows(wanted)) onAllNodes(wanted)[0].reach().performClick()
        done()
    }
}

/**
 * A page, a list or a panel that scrolls up and down right now. The pager of Today turns whole
 * pages and isn't one, and neither is a page that is locked behind an open drill.
 */
internal fun scrollsUpAndDown(): SemanticsMatcher = SemanticsMatcher("scrolls up and down") {
    SemanticsProperties.VerticalScrollAxisRange in it.config && SemanticsActions.ScrollBy in it.config && SemanticsActions.PageDown !in it.config
}

/**
 * Scrolls the page around the node that matches [holding] by the pixels that [by] answers for
 * where it stands, and never past its ends, because the rest would turn the pages of Today.
 */
internal fun ComposeTestRule.scrollPage(holding: SemanticsMatcher, by: (ScrollAxisRange) -> Float) {
    val page = onNode(scrollsUpAndDown() and hasAnyDescendant(holding))
    val range = page.fetchSemanticsNode().config[SemanticsProperties.VerticalScrollAxisRange]
    val distance = by(range).coerceIn(-range.value(), range.maxValue() - range.value())
    if (distance != 0f) page.performSemanticsAction(SemanticsActions.ScrollBy) { it(0f, distance) }
}

/** Sends the running app the link footyos://open/[page], the way a reminder or the calendar does. */
internal fun AppRule.follow(page: String) {
    val link = Intent(Intent.ACTION_VIEW, Uri.parse("footyos://open/$page"))
    runOnUiThread {
        val original = activity.intent
        instrumentation.callActivityOnNewIntent(activity, link)
        // The test library finds its activity by the intent that started it.
        activity.intent = original
    }
}

// ---- Today and its field ----

/** The title of the page with the whole field. */
internal const val ON_FIELD = "Train by position"

/** The smallest phone the app is made for. */
internal val SMALL_PHONE = DpSize(360.dp, 640.dp)

/**
 * Shows [content] the way a phone of this [size] does, or this phone without one, set to this
 * size of [text]. Only what is in here is changed, so there is nothing to put back.
 */
@Composable
internal fun AsOnPhone(size: DpSize?, text: Float, content: @Composable () -> Unit) {
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val density = if (size == null) LocalDensity.current.density else minOf(constraints.maxWidth / size.width.value, constraints.maxHeight / size.height.value)
        CompositionLocalProvider(LocalDensity provides Density(density, text)) {
            Box(if (size == null) Modifier.fillMaxSize() else Modifier.size(size)) { content() }
        }
    }
}

/** Waits for the numbers on Today. They can make its first page longer, so a test that scrolls needs them there. */
internal fun ComposeTestRule.awaitNumbers() = awaitNode(hasContentDescription("g protein", substring = true))

/** Scrolls Today's first page to its end, where the button to the field stands clear of the tabs. */
internal fun ComposeTestRule.toEndOfFirstPage() {
    awaitNumbers()
    scrollPage(hasText(ON_TODAY)) { it.maxValue() }
}

/** From Today's first page to the whole field, by the button. */
internal fun ComposeTestRule.openField() {
    toEndOfFirstPage()
    onNode(described("Drills on the field")).performClick()
    onNodeWithText(ON_FIELD).assertIsDisplayed()
}

/** The top edge of the bar of tabs, in pixels from the top of the screen. */
internal fun ComposeTestRule.barTop(): Float = onNode(tab("Today")).fetchSemanticsNode().boundsInRoot.top

/**
 * The drill that a screen reader names [words], scrolled as near to the middle of the field
 * page as it goes. [reach] would leave it at the bottom edge of the screen, under the tabs.
 */
internal fun ComposeTestRule.bringDrill(words: String): SemanticsNodeInteraction {
    val drill = onNode(described(words))
    val middle = drill.fetchSemanticsNode().let { it.positionInRoot.y + it.size.height / 2f }
    val bar = barTop()
    scrollPage(hasText(ON_FIELD)) { middle - bar / 2 }
    return drill
}

// ---- The screen as the phone shows it ----

/**
 * Saves a picture of the screen for a person to look at afterwards, as
 * /data/local/tmp/footyos-[name].png. That folder stays when the app is removed after the tests.
 */
internal fun ComposeTestRule.capture(name: String) {
    waitForIdle()
    // Compose being idle doesn't cover a dialog's window still moving in, so wait until the screen has stopped reporting changes.
    try {
        instrumentation.uiAutomation.waitForIdle(300, 3_000)
    } catch (_: TimeoutException) {
        // A countdown or a clip keeps reporting. The picture is taken anyway.
    }
    shell("screencap -p /data/local/tmp/footyos-$name.png")
}

/**
 * What is on the phone's screen, read and tapped the way a screen reader does it. For tests
 * that run on the real frame clock, and for windows that aren't the app's own.
 */
internal object Screen {
    private val automation: UiAutomation get() = instrumentation.uiAutomation

    /** The first node of the window in front that [fits], or null. */
    fun find(fits: (AccessibilityNodeInfo) -> Boolean): AccessibilityNodeInfo? {
        val root = try {
            automation.rootInActiveWindow
        } catch (_: IllegalStateException) {
            null
        } ?: return null
        val waiting = ArrayDeque(listOf(root))
        while (waiting.isNotEmpty()) {
            val node = waiting.removeFirst()
            if (fits(node)) return node
            for (index in 0 until node.childCount) node.getChild(index)?.let(waiting::add)
        }
        return null
    }

    /** The node that reads [words], or that a screen reader names so. */
    fun reading(words: String): AccessibilityNodeInfo? = find { it.text?.toString() == words || it.contentDescription?.toString() == words }

    fun await(words: String, timeout: Long = WAIT_MS): AccessibilityNodeInfo {
        waitFor("\"$words\" on the screen", timeout) { reading(words) != null }
        return checkNotNull(reading(words)) { "\"$words\" left the screen again" }
    }

    /**
     * What takes the tap for [node]: the node itself, or the nearest thing around it that can
     * be tapped. Compose gives the words of a button a node of their own inside the button,
     * and that inner node takes no tap.
     */
    private fun tappable(node: AccessibilityNodeInfo): AccessibilityNodeInfo? = generateSequence(node) { it.parent }.firstOrNull { it.isClickable }

    /** Taps what reads [words] if it is there and can be tapped right now. True when the tap was taken. */
    fun tapNow(words: String): Boolean {
        val target = reading(words)?.let(::tappable) ?: return false
        return target.isEnabled && target.performAction(AccessibilityNodeInfo.ACTION_CLICK)
    }

    /** Taps what reads [words], once it is there and can be tapped. */
    fun tap(words: String, timeout: Long = WAIT_MS) = waitFor("\"$words\" to take a tap", timeout) { tapNow(words) }

    /** A picture of the part of the screen inside [bounds]. */
    fun picture(bounds: Rect): Bitmap {
        val shot = automation.takeScreenshot()
        val whole = shot.copy(Bitmap.Config.ARGB_8888, false).also { shot.recycle() }
        val left = bounds.left.coerceIn(0, whole.width - 1)
        val top = bounds.top.coerceIn(0, whole.height - 1)
        val width = bounds.width().coerceIn(1, whole.width - left)
        val height = bounds.height().coerceIn(1, whole.height - top)
        return Bitmap.createBitmap(whole, left, top, width, height).also { if (it !== whole) whole.recycle() }
    }
}

/** How many pixels differ clearly between two pictures of the same place. Dithering and tone mapping don't count. */
internal fun difference(a: Bitmap, b: Bitmap): Int {
    if (a.width != b.width || a.height != b.height) return a.width * a.height
    fun pixels(bitmap: Bitmap) = IntArray(bitmap.width * bitmap.height).also { bitmap.getPixels(it, 0, bitmap.width, 0, 0, bitmap.width, bitmap.height) }
    val before = pixels(a)
    val after = pixels(b)
    return before.indices.count { i -> listOf(16, 8, 0).sumOf { abs(((before[i] shr it) and 255) - ((after[i] shr it) and 255)) } > 45 }
}

/** [bounds] without a margin of a twentieth all round, so nothing lying on its edge counts. */
internal fun inner(bounds: Rect): Rect {
    val inset = bounds.width() / 20
    return Rect(bounds.left + inset, bounds.top + inset, bounds.right - inset, bounds.bottom - inset)
}
