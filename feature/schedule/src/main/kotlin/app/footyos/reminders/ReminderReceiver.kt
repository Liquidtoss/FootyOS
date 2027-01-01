package app.footyos.reminders

import android.Manifest
import android.app.NotificationManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import androidx.core.app.ActivityCompat
import androidx.core.app.NotificationCompat
import app.footyos.domain.ReminderPlan
import app.footyos.domain.WeekPlan
import java.time.DayOfWeek

/** Runs when a day's alarm goes off. Its name and package must stay: alarms set by earlier versions point here. */
class ReminderReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        // The old Thursday alarm carries the same extra with Thursday's code, so it is read the same way.
        val code = intent.getIntExtra(extraNotificationId, 0)
        val day = DayOfWeek.values().firstOrNull { ReminderPlan.requestCode(it) == code } ?: return
        val app = context.applicationContext
        finishAfter {
            // Next week's alarm comes first, so it is set even when the notification can't be shown.
            if (ReminderScheduler(app).wentOff(day)) notify(app, day)
        }
    }

    private fun notify(context: Context, day: DayOfWeek) {
        if (
            ActivityCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) !=
            PackageManager.PERMISSION_GRANTED
        ) return

        val plan = WeekPlan.on(day)
        val id = ReminderPlan.requestCode(day)
        val notification = NotificationCompat.Builder(context, channelId)
            .setSmallIcon(android.R.drawable.ic_dialog_info)
            .setContentTitle(plan.title)
            .setContentText(plan.timeText)
            .setContentIntent(ReminderScheduler.contentIntent(context, id, "footyos://open/${plan.link}"))
            .setAutoCancel(true)
            .build()

        context.getSystemService(NotificationManager::class.java).notify(id, notification)
    }

    companion object {
        const val channelId = "footyos_reminders"
        const val extraNotificationId = "notification_id"
    }
}
