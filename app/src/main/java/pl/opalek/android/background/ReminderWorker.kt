package pl.opalek.android.background

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import dagger.hilt.android.EntryPointAccessors
import kotlinx.coroutines.flow.first
import pl.opalek.android.BackgroundDependencies
import pl.opalek.android.MainActivity
import pl.opalek.android.R
import pl.opalek.android.domain.statistics
import java.time.LocalDate
import java.time.ZoneId
import java.time.temporal.ChronoUnit
import java.util.concurrent.TimeUnit

class ReminderWorker(context: Context, parameters: WorkerParameters) : CoroutineWorker(context, parameters) {
    override suspend fun doWork(): Result {
        val dependencies = EntryPointAccessors.fromApplication(
            applicationContext, BackgroundDependencies::class.java,
        )
        val limit = dependencies.preferences().settings.first().reminderDays ?: return Result.success()
        val journal = dependencies.journal().activeJournal() ?: return Result.success()
        val lastDate = journal.statistics().lastEntry
            ?: journal.season.createdAt.atZone(ZoneId.systemDefault()).toLocalDate()
        val days = ChronoUnit.DAYS.between(lastDate, LocalDate.now())
        val manager = applicationContext.getSystemService(NotificationManager::class.java)
        if (days <= limit) {
            manager.cancel(NOTIFICATION)
            return Result.success()
        }
        if (Build.VERSION.SDK_INT >= 33 && ContextCompat.checkSelfPermission(
                applicationContext, Manifest.permission.POST_NOTIFICATIONS,
            ) != PackageManager.PERMISSION_GRANTED
        ) return Result.success()

        manager.createNotificationChannel(
            NotificationChannel(CHANNEL, "Przypomnienia o wpisie", NotificationManager.IMPORTANCE_DEFAULT),
        )
        val open = PendingIntent.getActivity(
            applicationContext, 0, Intent(applicationContext, MainActivity::class.java),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        manager.notify(
            NOTIFICATION,
            NotificationCompat.Builder(applicationContext, CHANNEL)
                .setSmallIcon(R.drawable.ic_bag_mono)
                .setContentTitle("Czas zapisać zużycie opału?")
                .setContentText(
                    if (journal.entries.isEmpty()) "W aktywnym sezonie nie ma jeszcze wpisów."
                    else "Od ostatniego wpisu minęło ${days} dni.",
                )
                .setContentIntent(open)
                .setAutoCancel(true)
                .setOnlyAlertOnce(true)
                .build(),
        )
        return Result.success()
    }

    companion object {
        private const val WORK = "entry-reminder"
        private const val CHANNEL = "entry-reminders"
        const val NOTIFICATION = 1

        fun schedule(manager: WorkManager, days: Int?) {
            if (days == null) {
                manager.cancelUniqueWork(WORK)
            } else {
                manager.enqueueUniquePeriodicWork(
                    WORK, ExistingPeriodicWorkPolicy.KEEP,
                    PeriodicWorkRequestBuilder<ReminderWorker>(1, TimeUnit.DAYS).build(),
                )
            }
        }
    }
}
