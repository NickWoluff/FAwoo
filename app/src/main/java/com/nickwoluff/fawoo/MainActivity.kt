package com.nickwoluff.fawoo

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.getValue
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.nickwoluff.fawoo.ui.FawApp
import com.nickwoluff.fawoo.ui.FawViewModel
import com.nickwoluff.fawoo.ui.UpdateViewModel
import dagger.hilt.android.AndroidEntryPoint

@AndroidEntryPoint
class MainActivity : ComponentActivity() {
    private var pendingInbox by mutableStateOf(false)
    private var pendingUri by mutableStateOf<Uri?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        pendingInbox = intent.getBooleanExtra(EXTRA_OPEN_INBOX, false)
        pendingUri = intent.data
        setContent {
            val viewModel = viewModel<FawViewModel>()
            val updates = viewModel<UpdateViewModel>()
            val updateState by updates.state.collectAsStateWithLifecycle()
            LaunchedEffect(updates) { updates.checkOnStartup() }
            FawApp(
                viewModel = viewModel,
                initialUri = pendingUri,
                openInbox = pendingInbox,
                onInboxRequestConsumed = { pendingInbox = false },
                onUriRequestConsumed = { pendingUri = null },
                updateState = updateState,
                onDismissUpdate = updates::dismiss,
            )
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        pendingInbox = intent.getBooleanExtra(EXTRA_OPEN_INBOX, false)
        pendingUri = intent.data
    }

    companion object {
        const val EXTRA_OPEN_INBOX = "open_inbox"
    }
}
