package app.footyos.ui

import android.content.Intent
import android.graphics.Rect
import android.net.Uri
import android.view.View
import android.view.ViewGroup
import android.view.WindowManager
import androidx.lifecycle.Lifecycle
import androidx.test.core.app.ActivityScenario
import app.footyos.MainActivity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Rule
import org.junit.Test

/**
 * Leaves a guided exercise while its clip plays, three times over, and expects the app to
 * be alive and the screen free to turn off afterwards.
 *
 * It uses the real frame clock, because leaving must close the player in the middle of a
 * frame, which Compose's test clock never does. So it reads and taps the screen the way a
 * screen reader does, and waits by looking again.
 */
class LeaveTrainingTest {
    @get:Rule val fresh = FreshData()

    @Test fun leavingTrainingWhileTheDemoPlaysKeepsTheAppAlive() {
        fun link(page: String) = Intent(Intent.ACTION_VIEW, Uri.parse("footyos://open/$page")).setPackage(appContext.packageName)
        fun follow(page: String) = appContext.startActivity(link(page).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP))

        ActivityScenario.launch<MainActivity>(link("training")).use { app ->
            // The test library knows its activity by the link that started it. The app keeps the last
            // link it was sent, so after a link to Today the library hears nothing more of it: not
            // that it is in front again, and not that it has closed.
            lateinit var first: Intent
            app.onActivity { first = it.intent }
            repeat(3) {
                // The player may still be open from the round before. Until it shows, the list of the
                // session is there, and its button takes a tap once the logged sets are read.
                waitFor("the exercise to open") {
                    if (!exerciseOpen()) Screen.tapNow("Start guided")
                    exerciseOpen()
                }
                awaitClipMoving()

                // A link away from a running exercise asks first. Saying yes closes the player with its clip.
                follow("today")
                Screen.tap("Leave")
                Screen.await(ON_TODAY)
                follow("training")
            }
            // Today is still on show until the last link has opened the training page again, so that comes first.
            waitFor("the training page") { exerciseOpen() || Screen.reading("Start guided") != null }
            follow("today")
            waitFor("Today, with or without a question first") { !Screen.tapNow("Leave") && Screen.reading(ON_TODAY) != null }

            app.onActivity {
                // So the activity says itself where it stands, and has its first link back for the library to close it by.
                it.intent = first
                assertEquals(Lifecycle.State.RESUMED, it.lifecycle.currentState)
                assertEquals("the screen must be able to turn off", 0, it.window.attributes.flags and WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
                assertFalse("nothing may still hold the screen on", holdsScreenOn(it.window.decorView))
            }
        }
    }

    private fun exerciseOpen() = Screen.reading("Close the exercise") != null

    /** Waits until the picture inside the clip changes, which only a playing video does. */
    private fun awaitClipMoving() {
        fun clip(): Rect? = Screen.find { it.contentDescription?.startsWith("Demonstration: ") == true }?.let { node -> Rect().also(node::getBoundsInScreen) }
        waitFor("the clip of the exercise") { clip()?.isEmpty == false }
        val place = inner(checkNotNull(clip()))
        val first = Screen.picture(place)
        waitFor("the clip to play") { difference(first, Screen.picture(place)) > CLIP_MOVED }
    }

    private fun holdsScreenOn(view: View): Boolean =
        view.keepScreenOn || (view is ViewGroup && (0 until view.childCount).any { holdsScreenOn(view.getChildAt(it)) })
}
