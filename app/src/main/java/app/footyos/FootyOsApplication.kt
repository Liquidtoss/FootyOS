package app.footyos

import android.app.Application
import app.footyos.data.AppContainer
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class FootyOsApplication : Application() {
    override fun onCreate() {
        super.onCreate()
        val scheduler = getSystemService(android.app.job.JobScheduler::class.java)
        val component = android.content.ComponentName(this, app.footyos.photos.PhotoCleanupService::class.java)
        if (scheduler.getPendingJob(3001) == null) {
            scheduler.schedule(android.app.job.JobInfo.Builder(3001, component)
                .setPeriodic(24 * 60 * 60 * 1000L).setPersisted(true).build())
        }
        scheduler.schedule(android.app.job.JobInfo.Builder(3002, component).setMinimumLatency(0).build())
        restoreReminders()
    }

    /**
     * Sets again the reminder alarms Android has dropped, which it does when the app is force-stopped.
     * The stored days are read and the alarms set away from the main thread, so opening the app
     * doesn't wait for it. An alarm that is still right is left alone.
     */
    private fun restoreReminders() {
        CoroutineScope(Dispatchers.Default).launch {
            try {
                container.reminderScheduler.sync()
            } catch (cancel: CancellationException) {
                throw cancel
            } catch (_: Exception) {
                // A missed reminder is no reason to stop the app from opening. The next start tries again.
            }
        }
    }

    val container by lazy { AppContainer(this) }
}
