package com.nickwoluff.fawoo.notifications

import android.app.NotificationChannel
import android.app.NotificationChannelGroup
import android.app.NotificationManager
import android.content.Context
import androidx.annotation.PluralsRes
import androidx.annotation.StringRes
import androidx.core.app.NotificationManagerCompat
import com.nickwoluff.fawoo.R
import java.util.Locale

internal enum class ActivityNotificationChannel(
    val channelId: String,
    @StringRes val nameRes: Int,
    @StringRes val descriptionRes: Int,
    @StringRes val titleRes: Int,
    @PluralsRes val countRes: Int,
    val notificationId: Int,
    val requestCode: Int,
) {
    SUBMISSIONS(
        "fawoo_watched_submissions",
        R.string.notification_channel_submissions_name,
        R.string.notification_channel_submissions_description,
        R.string.notification_new_submissions_title,
        R.plurals.notification_new_submissions_count,
        2101,
        11,
    ),
    COMMENTS(
        "fawoo_comments",
        R.string.notification_channel_comments_name,
        R.string.notification_channel_comments_description,
        R.string.notification_new_comments_title,
        R.plurals.notification_new_comments_count,
        2102,
        12,
    ),
    JOURNALS(
        "fawoo_journals",
        R.string.notification_channel_journals_name,
        R.string.notification_channel_journals_description,
        R.string.notification_new_journals_title,
        R.plurals.notification_new_journals_count,
        2103,
        13,
    ),
    SHOUTS(
        "fawoo_shouts",
        R.string.notification_channel_shouts_name,
        R.string.notification_channel_shouts_description,
        R.string.notification_new_shouts_title,
        R.plurals.notification_new_shouts_count,
        2104,
        14,
    ),
    NOTES(
        "fawoo_notes",
        R.string.notification_channel_notes_name,
        R.string.notification_channel_notes_description,
        R.string.notification_new_notes_title,
        R.plurals.notification_new_notes_count,
        2105,
        15,
    ),
    OTHER(
        "fawoo_other_activity",
        R.string.notification_channel_other_name,
        R.string.notification_channel_other_description,
        R.string.notification_new_other_title,
        R.plurals.notification_new_other_count,
        2106,
        16,
    ),
}

internal object FawNotifications {
    const val GROUP_ID = "fawoo_notifications"
    const val VERIFICATION_CHANNEL_ID = "fawoo_verification"
    const val CHALLENGE_NOTIFICATION_ID = 1002

    private const val LEGACY_ACTIVITY_CHANNEL_ID = "fawoo_activity"

    fun createChannels(context: Context) {
        val manager = context.getSystemService(NotificationManager::class.java)
        manager.createNotificationChannelGroup(
            NotificationChannelGroup(GROUP_ID, context.getString(R.string.notification_channel_group_name)),
        )
        val channels = ActivityNotificationChannel.entries.map { category ->
            NotificationChannel(
                category.channelId,
                context.getString(category.nameRes),
                NotificationManager.IMPORTANCE_DEFAULT,
            ).apply {
                description = context.getString(category.descriptionRes)
                group = GROUP_ID
            }
        } + NotificationChannel(
            VERIFICATION_CHANNEL_ID,
            context.getString(R.string.notification_channel_verification_name),
            NotificationManager.IMPORTANCE_DEFAULT,
        ).apply {
            description = context.getString(R.string.notification_channel_verification_description)
            group = GROUP_ID
        }
        manager.createNotificationChannels(channels)
        // 旧版本把所有活动混在一个渠道中，升级后移除，避免设置页残留无效选项。
        manager.deleteNotificationChannel(LEGACY_ACTIVITY_CHANNEL_ID)
    }

    fun activityChannelForKind(kind: String): ActivityNotificationChannel {
        val normalized = kind.lowercase(Locale.ROOT)
        return when {
            normalized.contains("comment") -> ActivityNotificationChannel.COMMENTS
            normalized.contains("journal") -> ActivityNotificationChannel.JOURNALS
            normalized.contains("shout") -> ActivityNotificationChannel.SHOUTS
            normalized.contains("note") || normalized.contains("pms") -> ActivityNotificationChannel.NOTES
            normalized == "watches" ||
                normalized.contains("watch") ||
                normalized == "submission" ||
                normalized == "submissions" -> ActivityNotificationChannel.SUBMISSIONS
            else -> ActivityNotificationChannel.OTHER
        }
    }

    fun cancelChallenge(context: Context) {
        NotificationManagerCompat.from(context).cancel(CHALLENGE_NOTIFICATION_ID)
    }
}
