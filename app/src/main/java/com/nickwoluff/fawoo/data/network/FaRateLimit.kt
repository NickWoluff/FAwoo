package com.nickwoluff.fawoo.data.network

import android.content.Context
import android.os.SystemClock
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.InterruptedIOException
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import javax.inject.Inject
import javax.inject.Singleton
import okhttp3.Interceptor
import okhttp3.Response

internal class FaRateLimitedException : InterruptedIOException("Fur Affinity HTTP 429")

@Singleton
class FaRateLimit internal constructor(
    private val elapsedMillis: () -> Long,
    private val wallMillis: () -> Long,
    restore: (String) -> Long,
    private val persist: (String, Long) -> Unit,
) {
    @Inject
    constructor(@ApplicationContext context: Context) : this(
        SystemClock::elapsedRealtime,
        System::currentTimeMillis,
        { key -> context.getSharedPreferences(PREFERENCES, Context.MODE_PRIVATE).getLong(key, 0L) },
        { key, until -> context.getSharedPreferences(PREFERENCES, Context.MODE_PRIVATE).edit().putLong(key, until).apply() },
    )

    private class Cooldown(var until: Long, var retryDelay: Long = INITIAL_DELAY)

    private val cooldowns = listOf(UNTIL, STATUS_UNTIL).associateWith { key ->
        Cooldown(elapsedMillis() + (restore(key) - wallMillis()).coerceAtLeast(0))
    }

    @Synchronized
    fun remainingMillis(host: String?): Long =
        (cooldowns[cooldownKey(host)]?.until?.minus(elapsedMillis()) ?: 0).coerceAtLeast(0)

    internal fun check(host: String?) {
        if (remainingMillis(host) > 0) throw FaRateLimitedException()
    }

    @Synchronized
    fun recordTooManyRequests(host: String?, retryAfter: String?) {
        val key = cooldownKey(host) ?: return
        val cooldown = cooldowns.getValue(key)
        val now = elapsedMillis()
        val fallback = if (now >= cooldown.until) {
            val delay = cooldown.retryDelay
            cooldown.retryDelay = (cooldown.retryDelay * 2).coerceAtMost(MAX_DELAY)
            delay
        } else cooldown.until - now
        val wait = maxOf(fallback, parseRetryAfter(retryAfter))
        val deadline = now + wait
        if (deadline > cooldown.until) {
            cooldown.until = deadline
            persist(key, wallMillis() + wait)
        }
    }

    internal fun interceptExchange(chain: Interceptor.Chain): Response {
        val request = chain.request()
        val host = request.url.host
        val key = cooldownKey(host) ?: return chain.proceed(request)
        check(host)
        val started = elapsedMillis()
        val response = chain.proceed(request)
        if (response.code == 429) {
            recordTooManyRequests(host, response.header("Retry-After"))
            response.close()
            throw FaRateLimitedException()
        } else if (response.isSuccessful) {
            synchronized(this) {
                val cooldown = cooldowns.getValue(key)
                if (started >= cooldown.until) cooldown.retryDelay = INITIAL_DELAY
            }
        }
        return response
    }

    private fun parseRetryAfter(header: String?): Long {
        val value = header?.trim() ?: return 0
        val seconds = value.toLongOrNull()
        if (seconds != null) return seconds.coerceIn(0, MAX_HEADER_SECONDS) * 1000
        return runCatching {
            (ZonedDateTime.parse(value, DateTimeFormatter.RFC_1123_DATE_TIME).toInstant().toEpochMilli() - wallMillis())
                .coerceIn(0, MAX_HEADER_SECONDS * 1000)
        }.getOrDefault(0)
    }

    private fun cooldownKey(host: String?): String? = when {
        host.equals("status.furaffinity.net", ignoreCase = true) -> STATUS_UNTIL
        host.equals("furaffinity.net", ignoreCase = true) || host?.endsWith(".furaffinity.net", ignoreCase = true) == true -> UNTIL
        else -> null
    }

    private companion object {
        const val PREFERENCES = "faw_network"
        const val UNTIL = "fa_retry_after"
        const val STATUS_UNTIL = "fa_status_retry_after"
        const val INITIAL_DELAY = 30_000L
        const val MAX_DELAY = 900_000L
        const val MAX_HEADER_SECONDS = 2_147_483_647L
    }
}
