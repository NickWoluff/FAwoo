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
import com.nickwoluff.fawoo.data.model.NotificationItem
import com.nickwoluff.fawoo.data.model.RepoResult
import com.nickwoluff.fawoo.notifications.ActivityNotificationChannel
import com.nickwoluff.fawoo.notifications.FawNotifications
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.flow.first

class NotificationWorker(
    appContext: Context,
    params: WorkerParameters,
) : CoroutineWorker(appContext, params) {
    override suspend fun doWork(): Result {
        val app = FawApplication.instance
        if (!app.preferences.termsAccepted.first() || !app.repository.hasSession()) return Result.success()

        val activity = when (val result = app.repository.submissionNotifications()) {
            is RepoResult.Failure -> {
                if (result.error is AppError.ChallengeRequired) notifyChallenge()
                return failureResult(result.error)
            }
            is RepoResult.Success -> result.value
        }
        val notes = when (val result = app.repository.notes()) {
            is RepoResult.Failure -> {
                if (result.error is AppError.ChallengeRequired) notifyChallenge()
                return failureResult(result.error)
            }
            is RepoResult.Success -> result.value
        }

        val activityIds = activity.map { it.id }.toSet()
        val seenActivity = app.preferences.notificationSeenIds.first()
        val freshActivityIds = activityIds - seenActivity
        val freshActivity = activity.filter { it.id in freshActivityIds }
        if (seenActivity.isNotEmpty() && freshActivity.isNotEmpty()) notifyActivity(freshActivity)

        val noteIds = notes.map { "note:${it.id}" }.toSet()
        val seenNotes = app.preferences.notificationNoteSeenIds.first()
        val freshNoteCount = (noteIds - seenNotes).size
        if (seenNotes.isNotEmpty() && freshNoteCount > 0) notifyCategory(ActivityNotificationChannel.NOTES, freshNoteCount)

        app.preferences.setNotificationSeenIds((activityIds + seenActivity).take(300).toSet())
        app.preferences.setNotificationNoteSeenIds((noteIds + seenNotes).take(300).toSet())
        app.preferences.setNotificationWatermark(System.currentTimeMillis())
        FawNotifications.cancelChallenge(applicationContext)
        return Result.success()
    }

    private fun failureResult(error: AppError): Result =
        if (error is AppError.Network || error is AppError.Offline) Result.retry() else Result.success()

    private fun notifyActivity(items: List<NotificationItem>) {
        items.groupBy { FawNotifications.activityChannelForKind(it.kind) }
            .forEach { (category, grouped) -> notifyCategory(category, grouped.size) }
    }

    private fun notifyCategory(category: ActivityNotificationChannel, count: Int) {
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
            category.requestCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val notification = NotificationCompat.Builder(
            applicationContext,
            category.channelId,
        )
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(applicationContext.getString(category.titleRes))
            .setContentText(
                applicationContext.resources.getQuantityString(category.countRes, count, count),
            )
            .setContentIntent(pending)
            .setAutoCancel(true)
            .setGroup(FawNotifications.GROUP_ID)
            .build()
        NotificationManagerCompat.from(applicationContext).notify(category.notificationId, notification)
    }

    private fun notifyChallenge() {
        if (
            ContextCompat.checkSelfPermission(applicationContext, Manifest.permission.POST_NOTIFICATIONS) !=
            PackageManager.PERMISSION_GRANTED
        ) return
        val pending = PendingIntent.getActivity(
            applicationContext,
            19,
            Intent(applicationContext, MainActivity::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val notification = NotificationCompat.Builder(
            applicationContext,
            FawNotifications.VERIFICATION_CHANNEL_ID,
        )
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(applicationContext.getString(R.string.notification_challenge_title))
            .setContentText(applicationContext.getString(R.string.notification_challenge_body))
            .setContentIntent(pending)
            .setAutoCancel(true)
            .setGroup(FawNotifications.GROUP_ID)
            .build()
        NotificationManagerCompat.from(applicationContext)
            .notify(FawNotifications.CHALLENGE_NOTIFICATION_ID, notification)
    }

    companion object {
        private const val UNIQUE_WORK = "fawoo_notification_poll"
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
