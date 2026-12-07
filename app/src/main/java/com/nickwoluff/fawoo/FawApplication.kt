package com.nickwoluff.fawoo

import android.app.Application
import android.app.NotificationChannel
import android.app.NotificationManager
import coil.ImageLoader
import coil.ImageLoaderFactory
import com.nickwoluff.fawoo.data.FaRepository
import com.nickwoluff.fawoo.data.network.FaHttpClient
import com.nickwoluff.fawoo.data.preferences.AppPreferences
import dagger.hilt.android.HiltAndroidApp
import javax.inject.Inject

@HiltAndroidApp
class FawApplication : Application(), ImageLoaderFactory {
    @Inject lateinit var repository: FaRepository
    @Inject lateinit var preferences: AppPreferences
    @Inject lateinit var http: FaHttpClient

    override fun onCreate() {
        super.onCreate()
        instance = this
        createNotificationChannel()
    }

    override fun newImageLoader(): ImageLoader = ImageLoader.Builder(this)
        .okHttpClient(http.okHttpClient)
        .crossfade(true)
        .respectCacheHeaders(false)
        .build()

    private fun createNotificationChannel() {
        val manager = getSystemService(NotificationManager::class.java)
        manager.createNotificationChannel(
            NotificationChannel(
                NOTIFICATION_CHANNEL_ID,
                getString(R.string.notification_channel_name),
                NotificationManager.IMPORTANCE_DEFAULT,
            ).apply {
                description = getString(R.string.notification_channel_description)
            },
        )
    }

    companion object {
        lateinit var instance: FawApplication
            private set
        const val NOTIFICATION_CHANNEL_ID = "fawoo_activity"
    }
}
