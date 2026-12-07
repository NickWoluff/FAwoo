package com.nickwoluff.fawoo

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.nickwoluff.fawoo.ui.FawViewModel
import com.nickwoluff.fawoo.ui.UpdateViewModel
import com.nickwoluff.fawoo.ui.screens.AboutScreen
import com.nickwoluff.fawoo.ui.screens.SettingsScreen
import com.nickwoluff.fawoo.ui.screens.ThemeSettingsScreen
import com.nickwoluff.fawoo.ui.screens.VersionScreen
import com.nickwoluff.fawoo.ui.theme.FawTheme
import dagger.hilt.android.AndroidEntryPoint

@AndroidEntryPoint
class SettingsActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            val model = viewModel<FawViewModel>()
            val theme by model.theme.collectAsStateWithLifecycle()
            val notifications by model.notificationsEnabled.collectAsStateWithLifecycle()

            FawTheme(theme) {
                when (intent.getStringExtra(EXTRA_PAGE)) {
                    PAGE_THEME -> ThemeSettingsScreen(
                        theme = theme,
                        onBack = ::finish,
                        onThemeMode = model::setThemeMode,
                        onDynamicColor = model::setDynamicColor,
                        onAccent = model::setAccent,
                        onPaletteStyle = model::setPaletteStyle,
                        onShowRatingBadges = model::setShowRatingBadges,
                        onPredictiveBack = model::setPredictiveBackEnabled,
                    )
                    PAGE_ABOUT -> AboutScreen(onBack = ::finish, onOpenVersion = { openPage(PAGE_VERSION) })
                    PAGE_VERSION -> {
                        val updates = viewModel<UpdateViewModel>()
                        val state by updates.state.collectAsStateWithLifecycle()
                        val autoCheck by updates.autoCheck.collectAsStateWithLifecycle()
                        VersionScreen(state, autoCheck, ::finish, { updates.check() }, updates::setAutoCheck, updates::dismiss)
                    }
                    else -> SettingsScreen(
                        theme = theme,
                        notificationsEnabled = notifications,
                        onBack = ::finish,
                        onOpenTheme = { openPage(PAGE_THEME) },
                        onOpenAbout = { openPage(PAGE_ABOUT) },
                        onLanguage = model::setLanguage,
                        onNotifications = model::setNotificationsEnabled,
                        onClearCache = model::clearCache,
                        readCacheSize = model::cacheSizeBytes,
                    )
                }
            }
        }
    }

    private fun openPage(page: String) {
        startActivity(Intent(this, SettingsActivity::class.java).putExtra(EXTRA_PAGE, page))
    }

    private companion object {
        const val EXTRA_PAGE = "settings_page"
        const val PAGE_THEME = "theme"
        const val PAGE_ABOUT = "about"
        const val PAGE_VERSION = "version"
    }
}
