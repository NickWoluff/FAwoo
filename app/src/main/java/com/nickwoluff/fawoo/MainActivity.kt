package com.nickwoluff.fawoo

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.Modifier
import androidx.compose.runtime.getValue
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.remember
import androidx.compose.material3.Surface
import com.nickwoluff.fawoo.data.preferences.AppPreferences
import com.nickwoluff.fawoo.data.preferences.ThemePreferences
import com.nickwoluff.fawoo.ui.components.LoadingPane
import com.nickwoluff.fawoo.ui.screens.TermsDialog
import com.nickwoluff.fawoo.ui.theme.FawTheme
import java.io.IOException
import javax.inject.Inject
import kotlinx.coroutines.launch
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.nickwoluff.fawoo.ui.FawApp
import com.nickwoluff.fawoo.ui.components.ProvideSiteNews
import com.nickwoluff.fawoo.ui.FawViewModel
import com.nickwoluff.fawoo.ui.UpdateViewModel
import dagger.hilt.android.AndroidEntryPoint

@AndroidEntryPoint
class MainActivity : ComponentActivity() {
    @Inject lateinit var preferences: AppPreferences
    private var pendingInbox by mutableStateOf(false)
    private var pendingUri by mutableStateOf<Uri?>(null)
    private var pendingNewsUrl by mutableStateOf<String?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        pendingInbox = intent.getBooleanExtra(EXTRA_OPEN_INBOX, false)
        pendingUri = intent.data
        pendingNewsUrl = intent.getStringExtra(EXTRA_OPEN_NEWS)
        intent.removeExtra(EXTRA_OPEN_NEWS)
        setContent {
            val accepted by preferences.termsAccepted.collectAsStateWithLifecycle(initialValue = null)
            if (accepted != true) {
                val theme by preferences.theme.collectAsStateWithLifecycle(initialValue = ThemePreferences())
                val scope = rememberCoroutineScope()
                var saving by remember { mutableStateOf(false) }
                var failed by remember { mutableStateOf(false) }
                FawTheme(theme) {
                    Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
                        if (accepted == null) LoadingPane()
                    }
                    if (accepted == false) {
                        TermsDialog(saving, failed, onExit = ::finish) {
                            saving = true
                            failed = false
                            scope.launch {
                                try {
                                    preferences.acceptTerms()
                                } catch (_: IOException) {
                                    failed = true
                                } finally {
                                    saving = false
                                }
                            }
                        }
                    }
                }
                return@setContent
            }
            val viewModel = viewModel<FawViewModel>()
            val updates = viewModel<UpdateViewModel>()
            val updateState by updates.state.collectAsStateWithLifecycle()
            LaunchedEffect(updates) { updates.checkOnStartup() }
            ProvideSiteNews(viewModel, onOpen = { pendingNewsUrl = it.url }) {
                FawApp(
                    viewModel = viewModel,
                    initialUri = pendingUri,
                    siteNewsUrl = pendingNewsUrl,
                    openInbox = pendingInbox,
                    onInboxRequestConsumed = { pendingInbox = false },
                    onUriRequestConsumed = { pendingUri = null },
                    onNewsRequestConsumed = { pendingNewsUrl = null },
                    updateState = updateState,
                    onDismissUpdate = updates::dismiss,
                )
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        pendingInbox = intent.getBooleanExtra(EXTRA_OPEN_INBOX, false)
        pendingUri = intent.data
        pendingNewsUrl = intent.getStringExtra(EXTRA_OPEN_NEWS)
        intent.removeExtra(EXTRA_OPEN_NEWS)
    }

    companion object {
        const val EXTRA_OPEN_INBOX = "open_inbox"
        internal const val EXTRA_OPEN_NEWS = "open_news"
    }
}
