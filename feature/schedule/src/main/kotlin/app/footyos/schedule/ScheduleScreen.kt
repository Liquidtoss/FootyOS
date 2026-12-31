package app.footyos.schedule

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.material3.Button
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.core.app.NotificationManagerCompat
import app.footyos.domain.PlanDay
import app.footyos.domain.ReminderPlan
import app.footyos.domain.WeekPlan
import app.footyos.reminders.ReminderScheduler
import app.footyos.ui.components.Messages
import app.footyos.ui.components.PageHeading
import app.footyos.ui.components.PlanRow
import app.footyos.ui.components.ScreenColumn
import app.footyos.ui.components.SectionCard
import java.time.DayOfWeek
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import kotlinx.coroutines.launch

@Composable
fun ScheduleScreen(reminders: ReminderScheduler, messages: Messages) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    // Saved, so the answer to Android's notification question still gets its message after a rotation.
    var successMessage by rememberSaveable { mutableStateOf("") }
    fun report(allowed: Boolean) = messages.show(if (allowed) successMessage else NOTIFICATIONS_OFF)
    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { report(it) }
    fun askThenSay(success: String) {
        successMessage = success
        when {
            NotificationManagerCompat.from(context).areNotificationsEnabled() -> report(true)
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU -> permission.launch(Manifest.permission.POST_NOTIFICATIONS)
            else -> report(false)
        }
    }
    ScreenColumn {
        PageHeading("Make room for better", "YOUR WEEK")
        SectionCard("Weekly anchors") {
            anchors.forEach { PlanRow(it.day.name.take(3), it.title, it.timeText) }
        }
        SectionCard("Notifications") {
            Button(onClick = { askThenSay("Notifications are on") }) { Text("Enable reminders") }
            OutlinedButton(onClick = {
                scope.launch {
                    reminders.setOn(thursday.day, true)
                    val next = ReminderPlan.next(thursday.day, LocalDateTime.now())
                    askThenSay("Thursday reminders are on. Next: ${next.format(DateTimeFormatter.ofPattern("d MMMM, HH:mm"))}")
                }
            }) { Text("Remind me every Thursday") }
        }
        SectionCard("Calendar") {
            Button(onClick = {
                val draft = CalendarEventDraft(
                    title = "FootyOS • ${thursday.title}",
                    start = nextOccurrence(thursday.day, thursdayStart),
                    durationMinutes = 90,
                    deepLink = thursdayLink,
                )
                context.startActivity(CalendarEvents.insertIntent(context, draft))
            }) { Text("Add Thursday to calendar") }
            Text("Keep your next session close. Your reminder opens the session in FootyOS.")
        }
    }
}

private const val NOTIFICATIONS_OFF = "Notifications are off, so reminders can't appear. Turn them on for FootyOS in Android settings."

/** The days with a set hour, which are the ones the week is planned around. */
private val anchors: List<PlanDay> = WeekPlan.days.filter { it.start != null }

private val thursday: PlanDay = WeekPlan.on(DayOfWeek.THURSDAY)
private val thursdayStart: LocalTime = checkNotNull(thursday.start) { "Thursday's session needs a start time" }
private val thursdayLink = "footyos://open/${thursday.link}"

private fun nextOccurrence(day: DayOfWeek, at: LocalTime): ZonedDateTime {
    var date = ZonedDateTime.now().with(at)
    while (date.dayOfWeek != day || !date.isAfter(ZonedDateTime.now())) date = date.plusDays(1)
    return date
}
