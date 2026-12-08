package com.nickwoluff.fawoo.data.network

import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebView
import android.webkit.WebViewClient
import java.io.ByteArrayInputStream

internal open class RateLimitedFaWebClient(
    private val rateLimit: FaRateLimit,
    private val onBlocked: () -> Unit,
) : WebViewClient() {
    override fun shouldInterceptRequest(view: WebView, request: WebResourceRequest): WebResourceResponse? {
        if (rateLimit.remainingMillis(request.url.host) == 0L) return null
        if (request.isForMainFrame) view.post { onBlocked() }
        return WebResourceResponse(
            "text/plain", "UTF-8", 429, "Too Many Requests",
            mapOf(LOCAL_BLOCK to "1"), ByteArrayInputStream(byteArrayOf()),
        )
    }

    override fun onReceivedHttpError(view: WebView, request: WebResourceRequest, errorResponse: WebResourceResponse) {
        if (errorResponse.statusCode != 429) return
        val headers = errorResponse.responseHeaders.orEmpty()
        if (headers.keys.none { it.equals(LOCAL_BLOCK, ignoreCase = true) }) {
            val retryAfter = headers.entries.firstOrNull { it.key.equals("Retry-After", ignoreCase = true) }?.value
            rateLimit.recordTooManyRequests(request.url.host, retryAfter)
        }
        if (rateLimit.remainingMillis(request.url.host) > 0 && request.isForMainFrame) onBlocked()
    }

    private companion object {
        const val LOCAL_BLOCK = "X-FAwoo-Local-Cooldown"
    }
}
