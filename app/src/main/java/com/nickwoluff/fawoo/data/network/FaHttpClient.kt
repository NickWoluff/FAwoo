package com.nickwoluff.fawoo.data.network

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.os.SystemClock
import com.nickwoluff.fawoo.BuildConfig
import com.nickwoluff.fawoo.notifications.FawNotifications
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.IOException
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import okhttp3.Dispatcher
import okhttp3.CookieJar
import okhttp3.FormBody
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.OkHttpClient
import okhttp3.Request

data class FaHttpResponse(
    val requestedUrl: String,
    val finalUrl: String,
    val statusCode: Int,
    val body: String,
    val contentType: String?,
    val cfMitigated: String? = null,
) {
    val isCloudflareChallenge: Boolean
        get() = cfMitigated.equals("challenge", ignoreCase = true) ||
            (body.contains("cf-chl", ignoreCase = true) &&
                body.contains("<title>Just a moment", ignoreCase = true))
}

class FaOfflineException : IOException("Offline")

enum class SiteAccessIssue { OFFLINE, RATE_LIMITED, NETWORK }

@Singleton
class FaHttpClient @Inject constructor(
    @ApplicationContext private val context: Context,
    cookieStore: CookieStore,
    systemProxySelector: SystemProxySelector,
    private val rateLimit: FaRateLimit,
) {
    private val requestLock = Mutex()
    private var lastRequestAt = 0L

    val okHttpClient: OkHttpClient = OkHttpClient.Builder()
        .cookieJar(cookieStore)
        .proxySelector(systemProxySelector)
        .dispatcher(Dispatcher().apply {
            // Coil 共享该 Dispatcher，瀑布流可并行显示图片，多个 CDN 域名共用并发额度。
            maxRequests = 6
            maxRequestsPerHost = 5
        })
        .followRedirects(true)
        .followSslRedirects(true)
        .addInterceptor { chain ->
            rateLimit.check(chain.request().url.host)
            val request = chain.request().newBuilder()
                .header(
                    "User-Agent",
                    cookieStore.webUserAgent() ?: "Mozilla/5.0 (Linux; Android 15) AppleWebKit/537.36 " +
                        "(KHTML, like Gecko) Chrome/131.0 Mobile Safari/537.36 FAwoo/${BuildConfig.VERSION_NAME}",
                )
                .header("Accept-Language", "en-US,en;q=0.8")
                .build()
            chain.proceed(request)
        }
        .addNetworkInterceptor(rateLimit::interceptExchange)
        .build()

    private val statusClient = okHttpClient.newBuilder()
        .cookieJar(CookieJar.NO_COOKIES)
        .followRedirects(false)
        .build()

    suspend fun get(pathOrUrl: String): FaHttpResponse {
        val url = absoluteUrl(pathOrUrl)
        val request = Request.Builder().url(url).get().build()
        return execute(request, okHttpClient)
    }

    suspend fun post(pathOrUrl: String, fields: Map<String, String>): FaHttpResponse {
        val body = FormBody.Builder().apply {
            fields.forEach { (name, value) -> add(name, value) }
        }.build()
        val request = Request.Builder().url(absoluteUrl(pathOrUrl)).post(body).build()
        return execute(request, okHttpClient)
    }

    suspend fun siteStatus(): FaHttpResponse =
        execute(Request.Builder().url(STATUS_URL).header("Accept", "application/json").get().build(), statusClient)

    suspend fun request(url: String): okhttp3.Response = withContext(Dispatchers.IO) {
        val request = Request.Builder().url(absoluteUrl(url)).get().build()
        checkOnline()
        throttle(request)
        okHttpClient.newCall(request).execute()
    }

    fun absoluteUrl(pathOrUrl: String, baseUrl: String = BASE_URL): String {
        val normalized = pathOrUrl.trim()
        return when {
            normalized.startsWith("https://") -> normalized
            normalized.startsWith("//") -> "https:$normalized"
            normalized.startsWith("/") -> "https://www.furaffinity.net$normalized"
            normalized.startsWith("http://") -> normalized.replaceFirst("http://", "https://")
            else -> baseUrl.toHttpUrl().resolve(normalized)?.toString() ?: BASE_URL
        }
    }

    private suspend fun execute(request: Request, client: OkHttpClient): FaHttpResponse = withContext(Dispatchers.IO) {
        checkOnline()
        throttle(request)
        client.newCall(request).execute().use { response ->
            val body = response.body?.string().orEmpty()
            FaHttpResponse(
                requestedUrl = request.url.toString(),
                finalUrl = response.request.url.toString(),
                statusCode = response.code,
                body = body,
                contentType = response.header("Content-Type"),
                cfMitigated = response.header("cf-mitigated"),
            ).also { result ->
                val faHost = request.url.host == "furaffinity.net" || request.url.host == "www.furaffinity.net"
                if (faHost && response.code in 200..399 && !result.isCloudflareChallenge) {
                    // 任意页面恢复正常即代表访问挑战已解除，清理后台留下的验证提醒。
                    FawNotifications.cancelChallenge(context)
                }
            }
        }
    }

    private suspend fun throttle(request: Request) {
        rateLimit.check(request.url.host)
        requestLock.withLock {
            val elapsed = SystemClock.elapsedRealtime() - lastRequestAt
            if (elapsed < MIN_REQUEST_INTERVAL_MS) {
                delay(MIN_REQUEST_INTERVAL_MS - elapsed)
            }
            rateLimit.check(request.url.host)
            lastRequestAt = SystemClock.elapsedRealtime()
        }
    }

    private fun checkOnline() {
        if (!isOnline()) throw FaOfflineException()
    }

    private fun isOnline(): Boolean {
        val manager = context.getSystemService(ConnectivityManager::class.java)
        val network = manager.activeNetwork ?: return false
        val capabilities = manager.getNetworkCapabilities(network) ?: return false
        return capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
    }

    companion object {
        const val BASE_URL = "https://www.furaffinity.net/"
        const val STATUS_URL = "https://status.furaffinity.net/api/v1/status/"
        private const val MIN_REQUEST_INTERVAL_MS = 1_000L
    }
}
