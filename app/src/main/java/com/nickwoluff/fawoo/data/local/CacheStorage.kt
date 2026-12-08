package com.nickwoluff.fawoo.data.local

import android.content.Context
import androidx.room.withTransaction
import coil.ImageLoader
import coil.annotation.ExperimentalCoilApi
import coil.disk.DiskCache
import coil.memory.MemoryCache
import coil.request.CachePolicy as ImageCachePolicy
import com.nickwoluff.fawoo.data.network.FaHttpClient
import com.nickwoluff.fawoo.data.preferences.AppPreferences
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.IOException
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

@Singleton
@OptIn(ExperimentalCoilApi::class)
class CacheStorage @Inject constructor(
    @ApplicationContext private val context: Context,
    private val database: FawDatabase,
    private val preferences: AppPreferences,
    private val http: FaHttpClient,
) {
    private val pages = database.pageCacheDao()
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val images by lazy { imageStore(CacheCategory.IMAGES) }
    private val avatars by lazy { imageStore(CacheCategory.AVATARS) }
    private val legacyCleanup = Mutex()
    private var legacyCleared = false

    val imageLoader: ImageLoader get() = images.loader
    val avatarLoader: ImageLoader get() = avatars.loader

    suspend fun get(key: String): CachedPageEntity? {
        val category = if (key.startsWith("avatar:")) CacheCategory.AVATARS else CacheCategory.PAGES
        val cutoff = preferences.cachePolicies.first().getValue(category).cutoff(System.currentTimeMillis())
        return pages.get(key)?.takeIf { it.updatedAt > cutoff }
    }

    fun observeAvatar(key: String) = pages.observe(key).combine(preferences.cachePolicies) { entry, policies ->
        entry?.takeIf { it.updatedAt > policies.getValue(CacheCategory.AVATARS).cutoff(System.currentTimeMillis()) }?.payload
    }

    suspend fun store(entry: CachedPageEntity, onlyIfAbsent: Boolean = false) {
        val avatar = entry.cacheKey.startsWith("avatar:")
        val policy = preferences.cachePolicies.first().getValue(if (avatar) CacheCategory.AVATARS else CacheCategory.PAGES)
        database.withTransaction {
            pages.deleteExpired(avatar, policy.cutoff(System.currentTimeMillis()))
            if (onlyIfAbsent) pages.putIfAbsent(entry) else pages.put(entry)
            if (policy.maxBytes > 0 && pages.sizeBytes(avatar) > policy.maxBytes) {
                pages.trimToSize(avatar, policy.maxBytes)
            }
        }
        if (avatar) avatars.requestTrim()
    }

    suspend fun sizes(): Map<CacheCategory, Long> = withContext(Dispatchers.IO) {
        mapOf(
            CacheCategory.PAGES to pages.sizeBytes(false),
            CacheCategory.AVATARS to pages.sizeBytes(true) + avatars.disk.size,
            CacheCategory.IMAGES to images.disk.size,
        )
    }

    suspend fun clear(category: CacheCategory) = withContext(Dispatchers.IO) {
        when (category) {
            CacheCategory.PAGES -> pages.clear(false)
            CacheCategory.AVATARS -> {
                pages.clear(true)
                avatars.disk.clear()
            }
            CacheCategory.IMAGES -> images.disk.clear()
        }
    }

    suspend fun trim(category: CacheCategory? = null) = withContext(Dispatchers.IO) {
        clearLegacyImages()
        val policies = preferences.cachePolicies.first()
        (category?.let(::listOf) ?: CacheCategory.entries).forEach { target ->
            val policy = policies.getValue(target)
            if (target != CacheCategory.IMAGES) {
                val avatar = target == CacheCategory.AVATARS
                database.withTransaction {
                    pages.deleteExpired(avatar, policy.cutoff(System.currentTimeMillis()))
                    if (policy.maxBytes > 0) pages.trimToSize(avatar, policy.maxBytes)
                }
            }
            if (target != CacheCategory.PAGES) {
                val disk = if (target == CacheCategory.AVATARS) avatars.disk else images.disk
                disk.policy = policy
                disk.trim(if (target == CacheCategory.AVATARS) pages.sizeBytes(true) else 0)
            }
        }
    }

    private suspend fun clearLegacyImages() = legacyCleanup.withLock {
        if (legacyCleared) return@withLock
        // 旧版共用的 Coil 缓存没有分类索引。通过 Coil 安全释放这些可重新获取的图片。
        val directory = context.cacheDir.resolve("image_cache")
        if (directory.isDirectory) DiskCache.Builder().directory(directory).build().clear()
        legacyCleared = true
    }

    private fun imageStore(category: CacheCategory): ImageStore {
        val memory = MemoryCache.Builder(context).apply {
            if (category == CacheCategory.AVATARS) maxSizeBytes(8 * 1024 * 1024)
        }.build()
        val disk = ManagedImageCache(
            DiskCache.Builder()
                .directory(context.cacheDir.resolve("fawoo_${category.key}"))
                .maxSizeBytes(Long.MAX_VALUE)
                .build(),
            index = context.cacheDir.resolve("fawoo_${category.key}_index"),
            memory = memory,
        )
        val changes = Channel<Unit>(Channel.CONFLATED)
        disk.onWrite = { changes.trySend(Unit) }
        scope.launch {
            for (change in changes) {
                delay(750)
                try {
                    val policy = preferences.cachePolicies.first().getValue(category)
                    disk.policy = policy
                    val addressBytes = if (category == CacheCategory.AVATARS) pages.sizeBytes(true) else 0
                    if (policy.maxBytes > 0 && disk.size + addressBytes > policy.maxBytes) {
                        disk.trim(addressBytes)
                    }
                } catch (_: IOException) {
                    // 后台维护任务会重试。
                }
            }
        }
        val loader = ImageLoader.Builder(context)
            .okHttpClient(http.okHttpClient)
            .memoryCache(memory)
            .diskCache(disk)
            .components {
                add { chain ->
                    val policy = preferences.cachePolicies.first().getValue(category)
                    disk.policy = policy
                    val request = chain.request
                    val expired = withContext(Dispatchers.IO) {
                        disk.isExpired(request.diskCacheKey ?: request.data.toString())
                    }
                    chain.proceed(
                        if (expired) request.newBuilder().memoryCachePolicy(ImageCachePolicy.WRITE_ONLY).build()
                        else request,
                    )
                }
            }
            .crossfade(true)
            .respectCacheHeaders(false)
            .build()
        return ImageStore(loader, disk) { changes.trySend(Unit) }
    }

    private class ImageStore(
        val loader: ImageLoader,
        val disk: ManagedImageCache,
        val requestTrim: () -> Unit,
    )
}
