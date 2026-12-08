package com.nickwoluff.fawoo.data.local

import java.util.concurrent.TimeUnit

enum class CacheCategory(
    val key: String,
    val defaultSizeMiB: Long,
    val defaultDays: Long,
) {
    PAGES("pages", 64, 30),
    AVATARS("avatars", 32, 90),
    IMAGES("images", 250, 30),
}

data class CachePolicy(val sizeMiB: Long, val days: Long) {
    val maxBytes: Long get() = sizeMiB * 1024 * 1024
    fun cutoff(now: Long): Long = if (days == 0L) Long.MIN_VALUE else now - TimeUnit.DAYS.toMillis(days)
}

internal data class CacheEntry(val key: String, val size: Long, val updatedAt: Long)

internal const val MAX_CACHE_SIZE_MIB = 4096L
internal const val MAX_CACHE_DAYS = 3650L

internal fun evictCacheEntries(
    entries: List<CacheEntry>,
    policy: CachePolicy,
    now: Long,
    additionalBytes: Long = 0,
    remove: (CacheEntry) -> Boolean,
) {
    val cutoff = policy.cutoff(now)
    val limit = policy.maxBytes
    var remaining = entries.sumOf { it.size } + additionalBytes
    entries.sortedWith(compareBy(CacheEntry::updatedAt, CacheEntry::key)).forEach { entry ->
        if (entry.updatedAt <= cutoff || (limit > 0 && remaining > limit)) {
            if (remove(entry)) remaining -= entry.size
        }
    }
}
