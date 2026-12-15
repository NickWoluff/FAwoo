package com.nickwoluff.fawoo.auth

import android.annotation.SuppressLint
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.net.Uri
import android.os.Bundle
import android.webkit.CookieManager
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebResourceError
import android.webkit.WebResourceResponse
import android.webkit.WebSettings
import android.webkit.WebView
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.LinearWavyProgressIndicator
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.CenterAlignedTopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.lifecycleScope
import com.nickwoluff.fawoo.BuildConfig
import com.nickwoluff.fawoo.R
import com.nickwoluff.fawoo.ui.components.FilledActionIconButton
import com.nickwoluff.fawoo.data.network.CookieStore
import com.nickwoluff.fawoo.data.network.FaRateLimit
import com.nickwoluff.fawoo.data.network.RateLimitedFaWebClient
import com.nickwoluff.fawoo.data.network.SiteAccessIssue
import com.nickwoluff.fawoo.SettingsActivity
import com.nickwoluff.fawoo.data.preferences.AppPreferences
import com.nickwoluff.fawoo.data.preferences.ThemePreferences
import com.nickwoluff.fawoo.notifications.FawNotifications
import com.nickwoluff.fawoo.ui.theme.FawTheme
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject
import org.json.JSONObject
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

@AndroidEntryPoint
class FaWebActivity : ComponentActivity() {
    @Inject lateinit var cookieStore: CookieStore
    @Inject lateinit var preferences: AppPreferences
    @Inject lateinit var rateLimit: FaRateLimit

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        cookieStore.applyToWebView(CookieManager.getInstance())
        val requireLogin = intent.getBooleanExtra(EXTRA_REQUIRE_LOGIN, false)
        val startUrl = intent.getStringExtra(EXTRA_START_URL)
            ?: "https://www.furaffinity.net/login/"
        var theme by mutableStateOf(ThemePreferences())
        lifecycleScope.launch {
            theme = preferences.theme.first()
        }
        setContent {
            FawTheme(theme) {
                FaWebScreen(
                    allowCompletion = !intent.getBooleanExtra(EXTRA_PAGE_ONLY, false),
                    startUrl = startUrl,
                    rateLimit = rateLimit,
                    requireLogin = requireLogin,
                    onBack = {
                        setResult(RESULT_CANCELED)
                        finish()
                    },
                    onComplete = { username, avatarUrl, userAgent ->
                        cookieStore.setWebUserAgent(userAgent)
                        cookieStore.syncFromWebView(CookieManager.getInstance())
                        FawNotifications.cancelChallenge(this)
                        if (username != null) {
                            cookieStore.setCurrentUsername(username)
                            if (!avatarUrl.isNullOrBlank()) cookieStore.setCurrentAvatarUrl(avatarUrl)
                        }
                        finishWithResult(username)
                    },
                )
            }
        }
    }

    private fun finishWithResult(username: String?) {
        setResult(
            RESULT_OK,
            Intent().putExtra(EXTRA_RESULT_USERNAME, username),
        )
        finish()
    }

    companion object {
        private const val EXTRA_PAGE_ONLY = "page_only"
        const val EXTRA_START_URL = "start_url"
        const val EXTRA_REQUIRE_LOGIN = "require_login"
        const val EXTRA_RESULT_USERNAME = "username"

        fun pageIntent(context: Context, url: String): Intent =
            Intent(context, FaWebActivity::class.java)
                .putExtra(EXTRA_PAGE_ONLY, true)
                .putExtra(EXTRA_START_URL, url)

        fun loginIntent(context: Context): Intent =
            Intent(context, FaWebActivity::class.java)
                .putExtra(EXTRA_REQUIRE_LOGIN, true)
                .putExtra(EXTRA_START_URL, "https://www.furaffinity.net/login/")

        fun verifyIntent(context: Context, url: String): Intent =
            Intent(context, FaWebActivity::class.java)
                .putExtra(EXTRA_REQUIRE_LOGIN, false)
                .putExtra(EXTRA_START_URL, url.ifBlank { "https://www.furaffinity.net/" })
    }
}

@SuppressLint("SetJavaScriptEnabled")
@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun FaWebScreen(
    allowCompletion: Boolean,
    startUrl: String,
    rateLimit: FaRateLimit,
    requireLogin: Boolean,
    onBack: () -> Unit,
    onComplete: (String?, String?, String) -> Unit,
) {
    val context = LocalContext.current
    val cookieManager = remember { CookieManager.getInstance() }
    var webView by remember { mutableStateOf<WebView?>(null) }
    var progress by remember { mutableIntStateOf(0) }
    var pageFailed by remember { mutableStateOf(false) }
    var pageRateLimited by remember { mutableStateOf(false) }
    var canGoBack by remember { mutableStateOf(false) }
    val complete by rememberUpdatedState(onComplete)
    val reload = {
        webView?.let { view ->
            val url = view.url ?: startUrl
            if (rateLimit.remainingMillis(Uri.parse(url).host) > 0) {
                pageRateLimited = true
                pageFailed = true
            } else if (pageRateLimited || view.url == null) {
                view.loadUrl(url.takeIf { isFaWebUrl(Uri.parse(it)) } ?: startUrl)
            } else {
                view.reload()
            }
        }
        Unit
    }
    val back = {
        val view = webView
        if (view?.canGoBack() == true) view.goBack() else onBack()
    }

    androidx.activity.compose.BackHandler(enabled = canGoBack, onBack = back)

    Scaffold(
        topBar = {
            CenterAlignedTopAppBar(
                title = { Text(stringResource(R.string.web_browser_title)) },
                navigationIcon = {
                    FilledActionIconButton(onClick = back) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.back))
                    }
                },
                actions = {
                    FilledActionIconButton(onClick = reload) {
                        Icon(Icons.Filled.Refresh, contentDescription = stringResource(R.string.action_refresh))
                    }
                },
            )
        },
    ) { padding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .consumeWindowInsets(padding),
        ) {
            AndroidView(
                modifier = Modifier.fillMaxSize(),
                factory = { viewContext ->
                    WebView(viewContext).apply {
                        webView = this
                        WebView.setWebContentsDebuggingEnabled(BuildConfig.DEBUG)
                        settings.javaScriptEnabled = true
                        settings.domStorageEnabled = true
                        settings.cacheMode = WebSettings.LOAD_DEFAULT
                        settings.mixedContentMode = WebSettings.MIXED_CONTENT_NEVER_ALLOW
                        settings.loadsImagesAutomatically = true
                        cookieManager.setAcceptCookie(true)
                        webChromeClient = object : WebChromeClient() {
                            override fun onProgressChanged(view: WebView, newProgress: Int) {
                                progress = newProgress
                            }
                        }
                        webViewClient = object : RateLimitedFaWebClient(rateLimit, onBlocked = {
                            pageRateLimited = true
                            pageFailed = true
                        }) {
                            private var navigation = 0
                            private var completed = false

                            override fun shouldOverrideUrlLoading(
                                view: WebView,
                                request: WebResourceRequest,
                            ): Boolean = request.isForMainFrame && !isFaWebUrl(request.url)

                            override fun onPageStarted(view: WebView, url: String, favicon: Bitmap?) {
                                navigation++
                                progress = 0
                                pageFailed = false
                                pageRateLimited = false
                                canGoBack = view.canGoBack()
                            }

                            override fun doUpdateVisitedHistory(view: WebView, url: String?, isReload: Boolean) {
                                canGoBack = view.canGoBack()
                            }

                            override fun onReceivedError(
                                view: WebView,
                                request: WebResourceRequest,
                                error: WebResourceError,
                            ) {
                                if (request.isForMainFrame) pageFailed = true
                            }

                            override fun onReceivedHttpError(
                                view: WebView,
                                request: WebResourceRequest,
                                errorResponse: WebResourceResponse,
                            ) {
                                super.onReceivedHttpError(view, request, errorResponse)
                                // 站点可能以 403 返回可交互验证页，保留网页以便用户完成验证。
                                if (!request.isForMainFrame) return
                                val isChallenge = errorResponse.responseHeaders.orEmpty().any { (key, value) ->
                                    key.equals("cf-mitigated", ignoreCase = true) &&
                                        value.equals("challenge", ignoreCase = true)
                                }
                                if (!isChallenge) pageFailed = true
                            }

                            override fun onPageFinished(view: WebView, url: String) {
                                if (!allowCompletion || pageFailed || completed || view.url != url || !isFaWebUrl(Uri.parse(url))) return
                                val cookies = cookieManager.getCookie(url).orEmpty().split(';')
                                    .associate { it.trim().substringBefore('=') to it.trim().substringAfter('=', "") }
                                val generation = navigation
                                if (requireLogin) {
                                    if (cookies["a"].isNullOrBlank() || cookies["b"].isNullOrBlank()) return
                                    view.evaluateJavascript(
                                        """(function(){
                                            const avatar = document.querySelector(
                                                'img.loggedin_user_avatar, .loggedin_user_avatar img, #my-username img'
                                            );
                                            const link = avatar?.closest('a[href*="/user/"]')
                                                || document.querySelector('#my-username a[href*="/user/"], a#my-username[href*="/user/"]');
                                            const name = link?.pathname.split('/').filter(Boolean)[1];
                                            return {username: name ? decodeURIComponent(name) : '',
                                                avatar: avatar?.currentSrc || avatar?.src || ''};
                                        })()""",
                                    ) { raw ->
                                        if (generation != navigation || view !== webView || pageFailed || completed) {
                                            return@evaluateJavascript
                                        }
                                        val account = runCatching { JSONObject(raw.orEmpty()) }.getOrNull()
                                        val username = account?.optString("username")?.takeIf { it.isNotBlank() }
                                        val avatar = account?.optString("avatar")?.takeIf {
                                            val uri = Uri.parse(it)
                                            uri.scheme == "https" && uri.host?.endsWith(".furaffinity.net") == true
                                        }
                                        completed = true
                                        complete(username, avatar, view.settings.userAgentString)
                                    }
                                } else if (!cookies["cf_clearance"].isNullOrBlank()) {
                                    view.evaluateJavascript(
                                        """Boolean(document.querySelector('nav, #site-header, #main-window')
                                            && !document.querySelector('#challenge-running, #challenge-form'))""",
                                    ) { ready ->
                                        if (ready == "true" && generation == navigation &&
                                            view === webView && !pageFailed && !completed
                                        ) {
                                            completed = true
                                            complete(null, null, view.settings.userAgentString)
                                        }
                                    }
                                }
                            }
                        }
                        loadUrl(startUrl.takeIf { isFaWebUrl(Uri.parse(it)) } ?: "https://www.furaffinity.net/")
                    }
                },
                onRelease = { view ->
                    webView = null
                    view.stopLoading()
                    view.destroy()
                },
            )
            if (pageFailed) {
                androidx.compose.material3.Surface(modifier = Modifier.fillMaxSize()) {
                    Column(
                        modifier = Modifier.padding(24.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterVertically),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Text(stringResource(if (pageRateLimited) R.string.rate_limited_title else R.string.network_error_title))
                        Text(stringResource(if (pageRateLimited) R.string.rate_limited_message else R.string.network_error_message))
                        Button(onClick = reload, shapes = ButtonDefaults.shapes()) {
                            Text(stringResource(R.string.action_retry))
                        }
                        OutlinedButton(shapes = ButtonDefaults.shapes(), onClick = {
                            val issue = if (pageRateLimited) SiteAccessIssue.RATE_LIMITED else SiteAccessIssue.NETWORK
                            context.startActivity(SettingsActivity.siteStatusIntent(context, issue))
                        }) {
                            Text(stringResource(R.string.action_check_site_status))
                        }
                    }
                }
            } else if (progress in 1..99) {
                LinearWavyProgressIndicator(
                    progress = { progress / 100f },
                    modifier = Modifier.fillMaxWidth().align(Alignment.TopCenter),
                )
            }
        }
    }
}

private fun isFaWebUrl(uri: Uri): Boolean =
    uri.scheme == "https" &&
        (uri.host == "www.furaffinity.net" || uri.host == "furaffinity.net") &&
        (uri.port == -1 || uri.port == 443) &&
        uri.userInfo == null
