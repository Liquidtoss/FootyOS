package app.footyos.ui

import android.content.Intent
import android.net.Uri
import android.os.SystemClock
import android.view.WindowManager
import androidx.lifecycle.Lifecycle
import androidx.test.core.app.ActivityScenario
import androidx.test.platform.app.InstrumentationRegistry
import app.footyos.MainActivity
import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * Uses the real frame clock: the crash this guards against needs the 3D view to close in the
 * middle of a frame, which Compose's test clock never does.
 */
class LeaveTrainingTest {
    @Test fun leavingTrainingWhile3dPlaysKeepsTheAppAlive() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        context.getSharedPreferences("training", 0).edit().putBoolean("guided", true).commit()
        fun link(page: String) = Intent(Intent.ACTION_VIEW, Uri.parse("footyos://open/$page")).setPackage(context.packageName)
        ActivityScenario.launch<MainActivity>(link("training")).use { app ->
            SystemClock.sleep(4_000)
            repeat(3) {
                for (page in listOf("today", "training")) {
                    context.startActivity(link(page).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP))
                    SystemClock.sleep(2_500)
                }
            }
            assertEquals(Lifecycle.State.RESUMED, app.state)
            app.onActivity {
                assertEquals("the screen must be able to turn off", 0, it.window.attributes.flags and WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
            }
        }
    }
}
