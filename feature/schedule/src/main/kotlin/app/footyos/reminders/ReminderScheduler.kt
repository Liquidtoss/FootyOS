package app.footyos.reminders

import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.net.Uri
import app.footyos.data.SettingsRepository
import app.footyos.domain.ReminderPlan
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDateTime
import java.time.ZoneId
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

/**
 * Keeps one weekly alarm for each day that is switched on. The stored days in the settings are the
 * truth. The alarms are only a copy of them, which [sync] puts right whenever Android may have dropped
 * or misplaced one: after a restart, an app update, or a change of clock or time zone.
 */
class ReminderScheduler(context: Context) {
    private val context = context.applicationContext
    private val alarmManager = this.context.getSystemService(AlarmManager::class.java)
    private val settings = SettingsRepository(this.context)

    /** The time each alarm was last set for. Android doesn't say, and [sync] needs it to leave a right alarm alone. */
    private val setFor = this.context.getSharedPreferences("reminder_alarms", Context.MODE_PRIVATE)

    init {
        val manager = this.context.getSystemService(NotificationManager::class.java)
        manager.createNotificationChannel(
            NotificationChannel(
                ReminderReceiver.channelId,
                "Training reminders",
                NotificationManager.IMPORTANCE_DEFAULT,
            ),
        )
    }

    /** The days that are switched on. */
    val days: Flow<Set<DayOfWeek>> = settings.reminderDays.onStart { locked { keepOldThursday() } }

    /** Stores the choice first, then brings the alarms in line with it. */
    suspend fun setOn(day: DayOfWeek, on: Boolean) = locked {
        keepOldThursday()
        settings.setReminderDay(day, on)
        matchAlarmsToDays()
    }

    /**
     * Sets the alarm of every day that is on and cancels the others. An alarm already set for
     * the right time stays as it is, and so does one whose time has passed without it going
     * off, for as long as Android may still hold it: it is on its way, and setting it again
     * would put it off by a week.
     */
    suspend fun sync() = locked {
        keepOldThursday()
        matchAlarmsToDays()
    }

    /**
     * Called when [day]'s alarm has gone off. Sets next week's and returns true,
     * or returns false and sets nothing when the day is switched off.
     */
    internal suspend fun wentOff(day: DayOfWeek): Boolean = locked {
        keepOldThursday()
        if (day !in settings.reminderDays.first()) return@locked false
        // The alarm that went off is used up, whatever the note of its time says, so this one is always set.
        set(day, keepIfRight = false)
        true
    }

    private suspend fun matchAlarmsToDays() {
        val on = settings.reminderDays.first()
        DayOfWeek.values().forEach { day -> if (day in on) set(day, keepIfRight = true) else cancel(day) }
    }

    /** The version before weekly reminders set one Thursday alarm and stored nothing. If it is still waiting, Thursday is on. */
    private suspend fun keepOldThursday() {
        if (waiting(DayOfWeek.THURSDAY) != null) settings.startReminderDays(setOf(DayOfWeek.THURSDAY))
    }

    private fun set(day: DayOfWeek, keepIfRight: Boolean) {
        val zone = ZoneId.systemDefault()
        // The time of an alarm that hasn't gone off yet. One that is late is still on its way, and keeps its time.
        val waitingFor = setFor.getLong(day.name, NEVER).takeIf { keepIfRight && it != NEVER && waiting(day) != null }
        val at = ReminderPlan.next(day, LocalDateTime.now(), waitingFor?.let { Instant.ofEpochMilli(it).atZone(zone).toLocalDateTime() })
            .atZone(zone).toInstant().toEpochMilli()
        if (waitingFor == at) return
        val code = ReminderPlan.requestCode(day)
        val alarm = PendingIntent.getBroadcast(
            context,
            code,
            receiverIntent().putExtra(ReminderReceiver.extraNotificationId, code),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        // Goes off at its time while the phone is in use. On a phone that lies idle Android may hold it
        // back, for up to an hour, where a plain or windowed alarm would wait until the phone is picked
        // up. It needs no permission.
        alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, alarm)
        setFor.edit().putLong(day.name, at).apply()
    }

    private fun cancel(day: DayOfWeek) {
        waiting(day)?.let {
            alarmManager.cancel(it)
            it.cancel()
        }
        if (setFor.contains(day.name)) setFor.edit().remove(day.name).apply()
    }

    /** The pending alarm for [day], or null when there is none. The old Thursday alarm is found the same way. */
    private fun waiting(day: DayOfWeek): PendingIntent? = PendingIntent.getBroadcast(
        context,
        ReminderPlan.requestCode(day),
        receiverIntent(),
        PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE,
    )

    // No action or data on it, like the old version's intent, so both name the same pending alarm.
    private fun receiverIntent() = Intent(context, ReminderReceiver::class.java)

    private suspend fun <T> locked(block: suspend () -> T): T = withContext(Dispatchers.IO) { lock.withLock { block() } }

    companion object {
        private const val NEVER = -1L

        // Shared by every instance: the app's own, and the ones the receivers make.
        private val lock = Mutex()

        fun contentIntent(context: Context, id: Int, deepLink: String): PendingIntent {
            val intent = Intent(Intent.ACTION_VIEW, Uri.parse(deepLink)).apply {
                setPackage(context.packageName)
                flags = Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
            }
            return PendingIntent.getActivity(
                context,
                id,
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )
        }
    }
}

/** Lets a receiver wait for stored settings: the broadcast stays open until [work] ends. */
internal fun BroadcastReceiver.finishAfter(work: suspend () -> Unit) {
    val broadcast = goAsync()
    CoroutineScope(Dispatchers.Default).launch {
        try {
            work()
        } finally {
            broadcast.finish()
        }
    }
}
