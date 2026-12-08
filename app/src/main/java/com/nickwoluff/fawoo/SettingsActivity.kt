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
import com.nickwoluff.fawoo.ui.screens.ReferencesScreen
import com.nickwoluff.fawoo.ui.screens.StorageScreen
import com.nickwoluff.fawoo.ui.screens.TermsScreen
import com.nickwoluff.fawoo.data.local.CacheStorage
import com.nickwoluff.fawoo.data.preferences.AppPreferences
import com.nickwoluff.fawoo.ui.theme.FawTheme
import com.nickwoluff.fawoo.ui.components.ProvideSiteNews
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject

@AndroidEntryPoint
class SettingsActivity : ComponentActivity() {
    @Inject lateinit var cacheStorage: CacheStorage
    @Inject lateinit var preferences: AppPreferences

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            val model = viewModel<FawViewModel>()
            val theme by model.theme.collectAsStateWithLifecycle()
            val notifications by model.notificationsEnabled.collectAsStateWithLifecycle()

            FawTheme(theme) {
                ProvideSiteNews(model, onOpen = { news ->
                    startActivity(Intent(this, MainActivity::class.java)
                        .addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP)
                        .putExtra(MainActivity.EXTRA_OPEN_NEWS, news.url))
                }) {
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
                    PAGE_ABOUT -> AboutScreen(
                        onBack = ::finish,
                        onOpenVersion = { openPage(PAGE_VERSION) },
                        onOpenReferences = { openPage(PAGE_REFERENCES) },
                        onOpenTerms = { openPage(PAGE_TERMS) },
                    )
                    PAGE_REFERENCES -> ReferencesScreen(onBack = ::finish)
                    PAGE_TERMS -> TermsScreen(onBack = ::finish)
                    PAGE_STORAGE -> {
                        val policies by preferences.cachePolicies.collectAsStateWithLifecycle(initialValue = emptyMap())
                        StorageScreen(cacheStorage, preferences, policies, onBack = ::finish)
                    }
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
                        onOpenStorage = { openPage(PAGE_STORAGE) },
                    )
                }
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
        const val PAGE_REFERENCES = "references"
        const val PAGE_TERMS = "terms"
        const val PAGE_STORAGE = "storage"
    }
}
