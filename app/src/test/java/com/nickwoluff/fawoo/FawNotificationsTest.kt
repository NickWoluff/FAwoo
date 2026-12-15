package com.nickwoluff.fawoo

import com.google.common.truth.Truth.assertThat
import com.nickwoluff.fawoo.notifications.ActivityNotificationChannel
import com.nickwoluff.fawoo.notifications.FawNotifications
import org.junit.Test

class FawNotificationsTest {
    @Test
    fun activityKindsRouteToTheirOwnChannels() {
        assertThat(FawNotifications.activityChannelForKind("watches"))
            .isEqualTo(ActivityNotificationChannel.SUBMISSIONS)
        assertThat(FawNotifications.activityChannelForKind("comments-submission"))
            .isEqualTo(ActivityNotificationChannel.COMMENTS)
        assertThat(FawNotifications.activityChannelForKind("journals"))
            .isEqualTo(ActivityNotificationChannel.JOURNALS)
        assertThat(FawNotifications.activityChannelForKind("shouts"))
            .isEqualTo(ActivityNotificationChannel.SHOUTS)
        assertThat(FawNotifications.activityChannelForKind("pms"))
            .isEqualTo(ActivityNotificationChannel.NOTES)
        assertThat(FawNotifications.activityChannelForKind("favorites"))
            .isEqualTo(ActivityNotificationChannel.OTHER)
    }

    @Test
    fun channelAndNotificationIdentifiersAreStableAndDistinct() {
        val categories = ActivityNotificationChannel.entries
        assertThat(categories.map { it.channelId }.toSet()).hasSize(categories.size)
        assertThat(categories.map { it.notificationId }.toSet()).hasSize(categories.size)
        assertThat(categories.map { it.requestCode }.toSet()).hasSize(categories.size)
    }
}
