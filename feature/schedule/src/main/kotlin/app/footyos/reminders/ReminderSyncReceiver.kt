package app.footyos.reminders

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

/**
 * Puts the alarms back in line with the stored days when Android has dropped them (a restart, an app
 * update) or when their times no longer fit (the clock or the time zone changed).
 */
class ReminderSyncReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action !in handled) return
        val app = context.applicationContext
        finishAfter { ReminderScheduler(app).sync() }
    }

    private companion object {
        val handled = setOf(
            Intent.ACTION_BOOT_COMPLETED,
            Intent.ACTION_MY_PACKAGE_REPLACED,
            Intent.ACTION_TIME_CHANGED,
            Intent.ACTION_TIMEZONE_CHANGED,
        )
    }
}
