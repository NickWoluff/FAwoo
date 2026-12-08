package com.nickwoluff.fawoo.data.network

import android.annotation.SuppressLint
import android.content.Context
import android.net.Uri
import android.webkit.CookieManager
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebView
import com.nickwoluff.fawoo.data.model.SiteNews
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import org.json.JSONObject
import kotlin.coroutines.resume

class FaNewsDismissal @Inject constructor(
    @ApplicationContext private val context: Context,
    private val cookies: CookieStore,
    private val rateLimit: FaRateLimit,
) {
    @SuppressLint("SetJavaScriptEnabled")
    suspend fun dismiss(news: SiteNews): Boolean = withContext(Dispatchers.Main) {
        val uri = Uri.parse(news.pageUrl)
        if (!isSitePage(uri) || rateLimit.remainingMillis(uri.host) > 0) return@withContext false
        val manager = CookieManager.getInstance()
        cookies.applyToWebView(manager)
        val web = WebView(context)
        try {
            web.settings.javaScriptEnabled = true
            web.settings.domStorageEnabled = true
            web.settings.loadsImagesAutomatically = false
            cookies.webUserAgent()?.let { web.settings.userAgentString = it }
            val loaded = CompletableDeferred<Boolean>()
            web.webViewClient = object : RateLimitedFaWebClient(rateLimit, onBlocked = { loaded.complete(false) }) {
                override fun shouldOverrideUrlLoading(view: WebView, request: WebResourceRequest): Boolean =
                    request.isForMainFrame && !isSitePage(request.url)

                override fun onPageFinished(view: WebView, url: String) {
                    if (isSitePage(Uri.parse(url))) loaded.complete(true)
                }

                override fun onReceivedError(view: WebView, request: WebResourceRequest, error: WebResourceError) {
                    if (request.isForMainFrame) loaded.complete(false)
                }

                override fun onReceivedHttpError(
                    view: WebView,
                    request: WebResourceRequest,
                    errorResponse: WebResourceResponse,
                ) {
                    super.onReceivedHttpError(view, request, errorResponse)
                    if (request.isForMainFrame) loaded.complete(false)
                }
            }
            val completed = withTimeoutOrNull(12_000) {
                web.loadUrl(news.pageUrl)
                if (!loaded.await()) return@withTimeoutOrNull false
                val pageUrl = web.url?.takeIf { isSitePage(Uri.parse(it)) } ?: return@withTimeoutOrNull false
                if (rateLimit.remainingMillis(Uri.parse(pageUrl).host) > 0) return@withTimeoutOrNull false
                val before = cookies.readWebCookies(manager, pageUrl)
                when (web.evaluateNews(news, click = true)) {
                    "\"gone\"" -> return@withTimeoutOrNull true
                    "\"clicked\"" -> Unit
                    else -> return@withTimeoutOrNull false
                }
                // 官网脚本可先更新状态，再执行折叠动画。
                repeat(12) {
                    delay(250)
                    if (web.evaluateNews(news, click = false) == "\"gone\"") {
                        cookies.syncNewsCookies(before, cookies.readWebCookies(manager, pageUrl))
                        manager.flush()
                        return@withTimeoutOrNull true
                    }
                }
                false
            }
            completed == true
        } finally {
            web.stopLoading()
            web.destroy()
        }
    }

    private suspend fun WebView.evaluateNews(news: SiteNews, click: Boolean): String =
        suspendCancellableCoroutine { continuation ->
            evaluateJavascript(
                """(() => {
                    if (!document.querySelector('nav, #site-header, #main-window') ||
                        document.querySelector('#challenge-running, #challenge-form')) return 'unavailable';
                    const banner = document.querySelector('#news');
                    const dismiss = banner?.querySelector('#c-newsBlockDismiss');
                    const link = Array.from(banner?.querySelectorAll('a[href]') || []).find(a =>
                        a.textContent.trim().replace(/\s+/g, ' ') === ${JSONObject.quote(news.text)} &&
                        a.href === ${JSONObject.quote(news.url)});
                    if (!link || banner.getClientRects().length === 0 ||
                        getComputedStyle(banner).visibility === 'hidden') return 'gone';
                    if (!$click || !dismiss) return 'visible';
                    dismiss.click();
                    return 'clicked';
                })()""".trimIndent(),
            ) { if (continuation.isActive) continuation.resume(it.orEmpty()) }
        }

    private fun isSitePage(url: Uri): Boolean =
        url.scheme == "https" && url.host in setOf("www.furaffinity.net", "furaffinity.net") &&
            (url.port == -1 || url.port == 443) && url.userInfo == null
}
