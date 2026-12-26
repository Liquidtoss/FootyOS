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
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.core.app.NotificationManagerCompat
import app.footyos.reminders.ReminderRequest
import app.footyos.reminders.ReminderScheduler
import app.footyos.ui.components.Messages
import app.footyos.ui.components.PageHeading
import app.footyos.ui.components.PlanRow
import app.footyos.ui.components.ScreenColumn
import app.footyos.ui.components.SectionCard
import java.time.DayOfWeek
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter

@Composable
fun ScheduleScreen(reminders: ReminderScheduler, messages: Messages) {
    val context = LocalContext.current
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
            PlanRow("TUE", "Match night", "8–10 pm · 11v11")
            PlanRow("THU", "Winger development", "8 pm · Technique + speed")
            PlanRow("SAT", "Weekend football", "7–9 am · 11v11")
            PlanRow("SUN", "Back on the pitch", "7–9 am · 11v11")
        }
        SectionCard("Notifications") {
            Button(onClick = { askThenSay("Notifications are on") }) { Text("Enable reminders") }
            OutlinedButton(onClick = {
                val time = nextOccurrence(DayOfWeek.THURSDAY, 19, 30)
                reminders.schedule(
                    ReminderRequest(
                        id = 400,
                        title = "Winger development",
                        body = "Speed → left foot → first touch → 1v1 → finishing",
                        triggerAtMillis = time.toInstant().toEpochMilli(),
                        deepLink = "footyos://open/soccer",
                    ),
                )
                askThenSay("Reminder set for ${time.format(DateTimeFormatter.ofPattern("EEEE d MMMM, HH:mm"))}")
            }) { Text("Schedule next Thursday reminder") }
        }
        SectionCard("Calendar") {
            Button(onClick = {
                val draft = CalendarEventDraft(
                    title = "FootyOS • Winger development",
                    start = nextOccurrence(DayOfWeek.THURSDAY, 20, 0),
                    durationMinutes = 90,
                    deepLink = "footyos://open/soccer",
                )
                context.startActivity(CalendarEvents.insertIntent(context, draft))
            }) { Text("Add Thursday to calendar") }
            Text("Keep your next session close. Your reminder opens the session in FootyOS.")
        }
    }
}

private const val NOTIFICATIONS_OFF = "Notifications are off, so reminders can't appear. Turn them on for FootyOS in Android settings."

private fun nextOccurrence(day: DayOfWeek, hour: Int, minute: Int): ZonedDateTime {
    var date = ZonedDateTime.now().withHour(hour).withMinute(minute).withSecond(0).withNano(0)
    while (date.dayOfWeek != day || !date.isAfter(ZonedDateTime.now())) date = date.plusDays(1)
    return date
}
