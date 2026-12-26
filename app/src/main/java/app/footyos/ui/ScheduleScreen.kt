package app.footyos.ui

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.material3.Button
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalContext
import app.footyos.calendar.CalendarEventDraft
import app.footyos.reminders.ReminderRequest
import app.footyos.ui.components.PageHeading
import app.footyos.ui.components.PlanRow
import app.footyos.ui.components.ScreenColumn
import app.footyos.ui.components.SectionCard
import java.time.DayOfWeek
import java.time.ZonedDateTime

@Composable
internal fun ScheduleScreen(container: app.footyos.data.AppContainer) {
    val context = LocalContext.current
    val notificationPermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {}
    ScreenColumn {
        PageHeading("Make room for better", "YOUR WEEK")
        SectionCard("Weekly anchors") {
            PlanRow("TUE", "Match night", "8–10 pm · 11v11")
            PlanRow("THU", "Winger development", "8 pm · Technique + speed")
            PlanRow("SAT", "Weekend football", "7–9 am · 11v11")
            PlanRow("SUN", "Back on the pitch", "7–9 am · 11v11")
        }
        SectionCard("Notifications") {
            Button(onClick = {
                if (context.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
                    notificationPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
                }
            }) { Text("Enable reminders") }
            OutlinedButton(onClick = {
                val start = nextOccurrence(DayOfWeek.THURSDAY, 20, 0)
                container.reminderScheduler.schedule(
                    ReminderRequest(
                        id = 400,
                        title = "Winger development",
                        body = "Speed → left foot → first touch → 1v1 → finishing",
                        triggerAtMillis = start.minusMinutes(30).toInstant().toEpochMilli(),
                        deepLink = "footyos://open/soccer",
                    ),
                )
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
                context.startActivity(container.calendarRepository.insertIntent(draft))
            }) { Text("Add Thursday to calendar") }
            Text("Keep your next session close. Your reminder opens the session in FootyOS.")
        }
    }
}

private fun nextOccurrence(day: DayOfWeek, hour: Int, minute: Int): ZonedDateTime {
    var date = ZonedDateTime.now().withHour(hour).withMinute(minute).withSecond(0).withNano(0)
    while (date.dayOfWeek != day || !date.isAfter(ZonedDateTime.now())) date = date.plusDays(1)
    return date
}
