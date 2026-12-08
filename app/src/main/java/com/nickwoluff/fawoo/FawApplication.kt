package com.nickwoluff.fawoo

import android.app.Application
import android.app.NotificationChannel
import android.app.NotificationManager
import coil.ImageLoader
import coil.ImageLoaderFactory
import com.nickwoluff.fawoo.data.FaRepository
import com.nickwoluff.fawoo.data.local.CacheStorage
import com.nickwoluff.fawoo.data.preferences.AppPreferences
import com.nickwoluff.fawoo.worker.CacheCleanupWorker
import dagger.hilt.android.HiltAndroidApp
import javax.inject.Inject

@HiltAndroidApp
class FawApplication : Application(), ImageLoaderFactory {
    @Inject lateinit var repository: FaRepository
    @Inject lateinit var preferences: AppPreferences
    @Inject lateinit var cacheStorage: CacheStorage

    override fun onCreate() {
        super.onCreate()
        instance = this
        createNotificationChannel()
        CacheCleanupWorker.schedule(this)
    }

    override fun newImageLoader(): ImageLoader = cacheStorage.imageLoader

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
