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
import com.nickwoluff.fawoo.ui.screens.SiteStatusScreen
import com.nickwoluff.fawoo.ui.screens.TermsScreen
import com.nickwoluff.fawoo.data.local.CacheStorage
import com.nickwoluff.fawoo.data.network.SiteAccessIssue
import com.nickwoluff.fawoo.ui.SiteStatusViewModel
import com.nickwoluff.fawoo.data.preferences.AppPreferences
import com.nickwoluff.fawoo.ui.theme.FawTheme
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
                if (intent.getStringExtra(EXTRA_PAGE) == PAGE_SITE_STATUS) {
                    val status = viewModel<SiteStatusViewModel>()
                    val state by status.state.collectAsStateWithLifecycle()
                    val issue = SiteAccessIssue.entries.firstOrNull { it.name == intent.getStringExtra(EXTRA_STATUS_ISSUE) }
                    SiteStatusScreen(state, issue, status::refresh, ::finish)
                    return@FawTheme
                }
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
                        showWatchListAvatars = model.showWatchListAvatars.collectAsStateWithLifecycle(initialValue = false).value,
                        onShowWatchListAvatars = model::setShowWatchListAvatars,
                        onBack = ::finish,
                        onOpenTheme = { openPage(PAGE_THEME) },
                        onOpenAbout = { openPage(PAGE_ABOUT) },
                        onLanguage = model::setLanguage,
                        onNotifications = model::setNotificationsEnabled,
                        onOpenStorage = { openPage(PAGE_STORAGE) },
                        onOpenSiteStatus = { startActivity(siteStatusIntent(this)) },
                        showInboxAvatars = model.showInboxAvatars.collectAsStateWithLifecycle(initialValue = false).value,
                        onShowInboxAvatars = model::setShowInboxAvatars,
                    )
                }
            }
        }
    }

    private fun openPage(page: String) {
        startActivity(Intent(this, SettingsActivity::class.java).putExtra(EXTRA_PAGE, page))
    }

    companion object {
        fun siteStatusIntent(context: android.content.Context, issue: SiteAccessIssue? = null): Intent =
            Intent(context, SettingsActivity::class.java)
                .putExtra(EXTRA_PAGE, PAGE_SITE_STATUS)
                .putExtra(EXTRA_STATUS_ISSUE, issue?.name)

        private const val EXTRA_PAGE = "settings_page"
        private const val EXTRA_STATUS_ISSUE = "site_status_issue"
        private const val PAGE_SITE_STATUS = "site_status"
        private const val PAGE_THEME = "theme"
        private const val PAGE_ABOUT = "about"
        private const val PAGE_VERSION = "version"
        private const val PAGE_REFERENCES = "references"
        private const val PAGE_TERMS = "terms"
        private const val PAGE_STORAGE = "storage"
    }
}
