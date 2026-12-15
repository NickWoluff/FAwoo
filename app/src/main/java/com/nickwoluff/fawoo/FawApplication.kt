package com.nickwoluff.fawoo

import android.app.Application
import coil.ImageLoader
import coil.ImageLoaderFactory
import com.nickwoluff.fawoo.data.FaRepository
import com.nickwoluff.fawoo.data.local.CacheStorage
import com.nickwoluff.fawoo.data.preferences.AppPreferences
import com.nickwoluff.fawoo.notifications.FawNotifications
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
        FawNotifications.createChannels(this)
        CacheCleanupWorker.schedule(this)
    }

    override fun newImageLoader(): ImageLoader = cacheStorage.imageLoader

    companion object {
        lateinit var instance: FawApplication
            private set
    }
}
