package app.footyos.ui

import android.Manifest
import android.accessibilityservice.AccessibilityServiceInfo
import android.app.PendingIntent
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Process
import android.view.accessibility.AccessibilityNodeInfo
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isOff
import androidx.compose.ui.test.isOn
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.performClick
import androidx.test.filters.SdkSuppress
import app.footyos.MainActivity
import app.footyos.domain.ReminderPlan
import app.footyos.domain.WeekPlan
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.FixMethodOrder
import org.junit.Rule
import org.junit.Test
import org.junit.runners.MethodSorters

/**
 * The reminder switches of the week screen. The refusal runs first: once the other test has
 * allowed notifications, Android takes that back only by stopping the app, and the test with it.
 */
@FixMethodOrder(MethodSorters.NAME_ASCENDING)
class RemindersTest {
    @get:Rule(order = 0) val fresh = FreshData()
    @get:Rule(order = 1) val compose = createAndroidComposeRule<MainActivity>()

    private val notifications = Manifest.permission.POST_NOTIFICATIONS
    private val app get() = appContext.packageName
    private val saturday = described("Remind me, Saturday")
    private val asksPermission = Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU

    @After fun askAgainNextTime() {
        if (asksPermission) shell("pm clear-permission-flags $app $notifications user-fixed user-set")
    }

    @SdkSuppress(minSdkVersion = Build.VERSION_CODES.TIRAMISU)
    @Test fun refusedPermissionTurnsSwitchOff() {
        if (allowed()) takeBackWithoutStopping()
        assertFalse(
            "Notifications are already allowed, so nothing can be refused. Before this class runs, run " +
                "\"adb shell pm revoke $app $notifications\", or install the app afresh.",
            allowed(),
        )
        // What "Don't allow" twice leaves behind: Android then answers no by itself, without a dialog.
        shell("pm set-permission-flags $app $notifications user-fixed")

        openWeek()
        compose.onNode(saturday and isOff()).assertExists()
        compose.onNode(saturday).performClick()
        val refusal = "Reminders need notifications. Allow them in the phone's Settings, under Apps, FootyOS, Notifications."
        compose.waitUntil("the refusal to come back", WAIT_MS) {
            // Asking pauses the app, even when Android answers by itself, so its screen is gone for a moment.
            if (compose.showsYet(hasText(refusal))) return@waitUntil true
            // Should this Android ask all the same, say no the way a person would.
            denyButton()?.performAction(AccessibilityNodeInfo.ACTION_CLICK)
            false
        }

        compose.awaitNode(saturday and isOff())
        assertFalse(allowed())
        assertTrue("nothing is stored for a day that was refused", days().isEmpty())
        assertNull(alarm())
        assertFalse(alarmTimes().contains(DayOfWeek.SATURDAY.name))
    }

    @Test fun saturdaySwitchSchedulesAndCancels() {
        if (asksPermission) {
            shell("pm clear-permission-flags $app $notifications user-fixed user-set")
            instrumentation.uiAutomation.grantRuntimePermission(app, notifications)
            waitFor("notifications to be allowed") { allowed() }
        }
        openWeek()
        compose.onNode(saturday and isOff()).assertExists()
        assertNull(alarm())

        val before = nextSaturday()
        compose.onNode(saturday).performClick()
        compose.awaitNode(saturday and isOn())
        compose.waitUntil("Saturday's alarm to be set", WAIT_MS) { alarm() != null && alarmTimes().contains(DayOfWeek.SATURDAY.name) }
        val after = nextSaturday()
        assertEquals(setOf(DayOfWeek.SATURDAY), days())

        // Half an hour before the session starts, on the next Saturday that still has that moment ahead of it.
        val at = Instant.ofEpochMilli(alarmTimes().getLong(DayOfWeek.SATURDAY.name, 0)).atZone(ZoneId.systemDefault()).toLocalDateTime()
        assertTrue("the alarm is set for $at, and should be for $before", at == before || at == after)
        val start = assertNotNullAnd(WeekPlan.on(DayOfWeek.SATURDAY).start)
        assertEquals(DayOfWeek.SATURDAY, at.dayOfWeek)
        assertEquals(start.minusMinutes(30), at.toLocalTime())
        assertEquals(LocalTime.of(6, 30), at.toLocalTime())
        assertTrue(at.isAfter(LocalDateTime.now()) && !at.isAfter(LocalDateTime.now().plusWeeks(1)))
        // Weekly: once this one has gone off, the next is the same time a week on.
        assertEquals(at.plusWeeks(1), ReminderPlan.next(DayOfWeek.SATURDAY, at))

        compose.onNode(saturday).performClick()
        compose.awaitNode(saturday and isOff())
        compose.waitUntil("Saturday's alarm to be taken away", WAIT_MS) { alarm() == null && !alarmTimes().contains(DayOfWeek.SATURDAY.name) }
        assertTrue(days().isEmpty())
    }

    private fun openWeek() {
        compose.awaitText(ON_TODAY)
        compose.onNode(described("Your week")).performClick()
        compose.awaitNode(saturday)
        compose.onNode(saturday).reach()
    }

    private fun allowed() = appContext.checkSelfPermission(notifications) == PackageManager.PERMISSION_GRANTED

    private fun days(): Set<DayOfWeek> = runBlocking { container.settingsRepository.reminderDays.first() }

    private fun nextSaturday(): LocalDateTime = ReminderPlan.next(DayOfWeek.SATURDAY, LocalDateTime.now())

    /** Saturday's waiting alarm, found the way the app finds it, or null when there is none. */
    private fun alarm(): PendingIntent? = PendingIntent.getBroadcast(
        appContext,
        ReminderPlan.requestCode(DayOfWeek.SATURDAY),
        Intent().setClassName(appContext, "app.footyos.reminders.ReminderReceiver"),
        PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE,
    )

    /** Where the app notes the moment each alarm is set for. */
    private fun alarmTimes() = appContext.getSharedPreferences("reminder_alarms", 0)

    private fun <T : Any> assertNotNullAnd(value: T?): T {
        assertNotNull(value)
        return value!!
    }

    /**
     * Takes the permission back the one way that leaves the app running, which Android keeps
     * for tests. Where that way is closed nothing changes, and the test says what to do instead.
     */
    private fun takeBackWithoutStopping() {
        val automation = instrumentation.uiAutomation
        try {
            automation.adoptShellPermissionIdentity("android.permission.REVOKE_POST_NOTIFICATIONS_WITHOUT_KILL")
            val manager = appContext.getSystemService("permission")
            manager.javaClass
                .getMethod("revokePostNotificationPermissionWithoutKillForTest", String::class.java, Int::class.javaPrimitiveType)
                .invoke(manager, app, Process.myUserHandle().hashCode())
            waitFor("the permission to be taken back", 5_000) { !allowed() }
        } catch (_: ReflectiveOperationException) {
        } catch (_: SecurityException) {
        } catch (_: AssertionError) {
        } finally {
            automation.dropShellPermissionIdentity()
        }
    }

    /** The "Don't allow" button of Android's own question, when it is on the screen. After a first no it goes by its second name. */
    private fun denyButton(): AccessibilityNodeInfo? {
        val automation = instrumentation.uiAutomation
        val info = automation.serviceInfo
        if (info != null && info.flags and AccessibilityServiceInfo.FLAG_REPORT_VIEW_IDS == 0) {
            info.flags = info.flags or AccessibilityServiceInfo.FLAG_REPORT_VIEW_IDS
            automation.serviceInfo = info
        }
        return Screen.find { it.viewIdResourceName in DENY_BUTTONS }
    }

    private companion object {
        val DENY_BUTTONS = setOf(
            "com.android.permissioncontroller:id/permission_deny_button",
            "com.android.permissioncontroller:id/permission_deny_and_dont_ask_again_button",
        )
    }
}
