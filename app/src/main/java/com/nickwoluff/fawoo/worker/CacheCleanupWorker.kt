package com.nickwoluff.fawoo.worker

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.nickwoluff.fawoo.FawApplication
import java.io.IOException
import java.util.concurrent.TimeUnit

class CacheCleanupWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result = try {
        FawApplication.instance.cacheStorage.trim()
        Result.success()
    } catch (_: IOException) {
        Result.retry()
    }

    companion object {
        fun schedule(context: Context) {
            WorkManager.getInstance(context).enqueueUniquePeriodicWork(
                "fawoo_cache_cleanup",
                ExistingPeriodicWorkPolicy.KEEP,
                PeriodicWorkRequestBuilder<CacheCleanupWorker>(6, TimeUnit.HOURS).build(),
            )
        }
    }
}
