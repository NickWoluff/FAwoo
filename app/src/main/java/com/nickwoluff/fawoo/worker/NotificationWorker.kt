package com.nickwoluff.fawoo.worker

import android.Manifest
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.NetworkType
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import androidx.work.Constraints
import com.nickwoluff.fawoo.FawApplication
import com.nickwoluff.fawoo.MainActivity
import com.nickwoluff.fawoo.R
import com.nickwoluff.fawoo.data.model.AppError
import com.nickwoluff.fawoo.data.model.RepoResult
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.flow.first

class NotificationWorker(
    appContext: Context,
    params: WorkerParameters,
) : CoroutineWorker(appContext, params) {
    override suspend fun doWork(): Result {
        val app = FawApplication.instance
        if (!app.preferences.termsAccepted.first() || !app.repository.hasSession()) return Result.success()

        return when (val result = app.repository.submissionNotifications()) {
            is RepoResult.Failure -> {
                if (result.error is AppError.ChallengeRequired) notifyChallenge()
                if (result.error is AppError.Network || result.error is AppError.Offline) {
                    Result.retry()
                } else {
                    Result.success()
                }
            }
            is RepoResult.Success -> {
                val current = result.value.map { it.id }.toSet()
                val seen = app.preferences.notificationSeenIds.first()
                val fresh = current - seen
                if (seen.isNotEmpty() && fresh.isNotEmpty()) notifyActivity(fresh.size)
                app.preferences.setNotificationSeenIds((current + seen).take(300).toSet())
                app.preferences.setNotificationWatermark(System.currentTimeMillis())
                Result.success()
            }
        }
    }

    private fun notifyActivity(count: Int) {
        if (
            ContextCompat.checkSelfPermission(applicationContext, Manifest.permission.POST_NOTIFICATIONS) !=
            PackageManager.PERMISSION_GRANTED
        ) return
        val intent = Intent(applicationContext, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra(MainActivity.EXTRA_OPEN_INBOX, true)
        }
        val pending = PendingIntent.getActivity(
            applicationContext,
            0,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val notification = NotificationCompat.Builder(
            applicationContext,
            FawApplication.NOTIFICATION_CHANNEL_ID,
        )
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(applicationContext.getString(R.string.notification_new_activity))
            .setContentText(applicationContext.getString(R.string.notification_new_count, count))
            .setContentIntent(pending)
            .setAutoCancel(true)
            .build()
        NotificationManagerCompat.from(applicationContext).notify(NOTIFICATION_ID, notification)
    }

    private fun notifyChallenge() {
        if (
            ContextCompat.checkSelfPermission(applicationContext, Manifest.permission.POST_NOTIFICATIONS) !=
            PackageManager.PERMISSION_GRANTED
        ) return
        val pending = PendingIntent.getActivity(
            applicationContext,
            1,
            Intent(applicationContext, MainActivity::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val notification = NotificationCompat.Builder(
            applicationContext,
            FawApplication.NOTIFICATION_CHANNEL_ID,
        )
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(applicationContext.getString(R.string.notification_challenge_title))
            .setContentText(applicationContext.getString(R.string.notification_challenge_body))
            .setContentIntent(pending)
            .setAutoCancel(true)
            .build()
        NotificationManagerCompat.from(applicationContext).notify(CHALLENGE_NOTIFICATION_ID, notification)
    }

    companion object {
        private const val UNIQUE_WORK = "fawoo_notification_poll"
        private const val NOTIFICATION_ID = 1001
        private const val CHALLENGE_NOTIFICATION_ID = 1002

        fun schedule(context: Context) {
            val request = PeriodicWorkRequestBuilder<NotificationWorker>(60, TimeUnit.MINUTES)
                .setConstraints(
                    Constraints.Builder()
                        .setRequiredNetworkType(NetworkType.CONNECTED)
                        .build(),
                )
                .build()
            WorkManager.getInstance(context).enqueueUniquePeriodicWork(
                UNIQUE_WORK,
                ExistingPeriodicWorkPolicy.UPDATE,
                request,
            )
        }

        fun cancel(context: Context) {
            WorkManager.getInstance(context).cancelUniqueWork(UNIQUE_WORK)
        }
    }
}
