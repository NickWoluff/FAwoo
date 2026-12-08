package com.nickwoluff.fawoo

import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.click
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.assertWidthIsAtLeast
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.nickwoluff.fawoo.data.preferences.AccentColor
import com.nickwoluff.fawoo.data.preferences.AppLanguage
import com.nickwoluff.fawoo.data.preferences.PaletteStyle
import com.nickwoluff.fawoo.data.preferences.ThemeMode
import com.nickwoluff.fawoo.data.preferences.ThemePreferences
import com.nickwoluff.fawoo.ui.screens.AboutScreen
import com.nickwoluff.fawoo.ui.screens.SettingsScreen
import com.nickwoluff.fawoo.ui.screens.NoteScreen
import com.nickwoluff.fawoo.ui.screens.SiteStatusScreen
import com.nickwoluff.fawoo.data.network.SiteAccessIssue
import com.nickwoluff.fawoo.data.network.SiteMonitor
import com.nickwoluff.fawoo.data.network.SiteStatus
import com.nickwoluff.fawoo.ui.SiteStatusState
import com.nickwoluff.fawoo.ui.DownloadStatus
import com.nickwoluff.fawoo.ui.components.DownloadProgressCard
import com.nickwoluff.fawoo.data.model.SiteNews
import com.nickwoluff.fawoo.data.model.AppError
import com.nickwoluff.fawoo.data.model.LoadState
import com.nickwoluff.fawoo.data.model.NoteDetail
import com.nickwoluff.fawoo.ui.components.ErrorPane
import com.nickwoluff.fawoo.ui.components.SiteNewsCard
import com.nickwoluff.fawoo.ui.screens.TermsDialog
import com.nickwoluff.fawoo.ui.screens.ThemeSettingsScreen
import com.nickwoluff.fawoo.ui.theme.FawTheme
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class SettingsScreenTest {
    @get:Rule
    val compose = createComposeRule()

    @Test
    fun noteAuthorReservesAMinimumTouchTarget() {
        var openedAuthor: String? = null
        compose.setContent {
            FawTheme {
                NoteScreen(
                    state = LoadState.Ready(NoteDetail("Sample note", "artist", "", "artist", "")),
                    onBack = {}, onRetry = {}, onLogin = {}, onVerify = {}, onOpenNote = {},
                    onAuthor = { openedAuthor = it },
                )
            }
        }
        compose.onNode(hasText("@artist") and hasClickAction())
            .assertHeightIsAtLeast(48.dp)
            .assertWidthIsAtLeast(48.dp)
            .performClick()
        compose.runOnIdle { assertTrue(openedAuthor == "artist") }
    }

    @Test
    fun moreSectionContainsTheAboutEntry() {
        val resources = InstrumentationRegistry.getInstrumentation().targetContext.resources
        var openedAbout = false
        compose.setContent {
            FawTheme {
                SettingsScreen(
                    theme = ThemePreferences(),
                    notificationsEnabled = false,
                    showWatchListAvatars = false,
                    onShowWatchListAvatars = {},
                    onBack = {}, onOpenTheme = {}, onOpenAbout = { openedAbout = true }, onLanguage = {},
                    onNotifications = {}, onOpenStorage = {},
                )
            }
        }
        val more = compose.onNodeWithText(resources.getString(R.string.settings_section_more))
        val about = compose.onNodeWithText(resources.getString(R.string.about_title))
        about.performScrollTo().assertIsDisplayed()
        more.assertIsDisplayed()
        assertTrue(more.fetchSemanticsNode().boundsInRoot.bottom <= about.fetchSemanticsNode().boundsInRoot.top)
        about.performClick()
        compose.runOnIdle { assertTrue(openedAbout) }
    }

    @Test
    fun showsStatusReportAfterAnAccessFailureAndCanRefresh() {
        val resources = InstrumentationRegistry.getInstrumentation().targetContext.resources
        var refreshes = 0
        compose.setContent {
            FawTheme {
                SiteStatusScreen(
                    state = SiteStatusState(status = SiteStatus(
                        "up", "2026-12-08T07:11:18Z", listOf(SiteMonitor("Main Site", "up", uptimeDay = 99.5)),
                        emptyList(), emptyList(), emptyList(),
                    )),
                    cause = SiteAccessIssue.RATE_LIMITED,
                    onRefresh = { refreshes++ },
                    onBack = {},
                )
            }
        }
        compose.onNodeWithText(resources.getString(R.string.rate_limited_message)).assertIsDisplayed()
        compose.onNodeWithText("Main Site").assertIsDisplayed()
        compose.onNodeWithContentDescription(resources.getString(R.string.site_status_24h))
            .assert(SemanticsMatcher.expectValue(SemanticsProperties.ProgressBarRangeInfo, ProgressBarRangeInfo(0.995f, 0f..1f)))
        compose.onNodeWithContentDescription(resources.getString(R.string.site_status_72h)).assertDoesNotExist()
        compose.onNodeWithContentDescription(resources.getString(R.string.action_refresh)).performClick()
        compose.runOnIdle { assertTrue(refreshes == 1) }
    }

    @Test
    fun rateLimitedErrorOffersSiteStatusWithoutLaunchingItAutomatically() {
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        val resources = instrumentation.targetContext.resources
        val monitor = instrumentation.addMonitor(
            SettingsActivity::class.java.name, android.app.Instrumentation.ActivityResult(0, null), true,
        )
        var retries = 0
        try {
            compose.setContent {
                FawTheme {
                    ErrorPane(AppError.RateLimited, { retries++ }, onLogin = {}, onVerify = {}, onOpenWeb = {})
                }
            }
            compose.onNodeWithText(resources.getString(R.string.action_retry)).performClick()
            compose.runOnIdle {
                assertTrue(retries == 1)
                assertTrue(monitor.hits == 0)
            }
            compose.onNodeWithText(resources.getString(R.string.action_check_site_status)).performClick()
            compose.runOnIdle { assertTrue(monitor.hits == 1) }
        } finally {
            instrumentation.removeMonitor(monitor)
        }
    }

    @Test
    fun downloadCardMovesFromProgressToSaved() {
        val resources = InstrumentationRegistry.getInstrumentation().targetContext.resources
        val status = mutableStateOf<DownloadStatus?>(DownloadStatus.InProgress(512, 1024))
        compose.setContent { FawTheme { DownloadProgressCard(status.value) } }
        compose.onNodeWithText(resources.getString(R.string.download_in_progress)).assertIsDisplayed()
        compose.runOnIdle { status.value = DownloadStatus.Finished(saved = true) }
        compose.onNodeWithText(resources.getString(R.string.download_complete)).assertIsDisplayed()
        compose.runOnIdle { status.value = null }
        compose.onNodeWithText(resources.getString(R.string.download_complete)).assertDoesNotExist()
    }

    @Test
    fun avatarSettingsRequireConfirmationAndPlaceCancelOnTheRight() {
        val resources = InstrumentationRegistry.getInstrumentation().targetContext.resources
        val watchAvatars = mutableStateOf(false)
        val inboxAvatars = mutableStateOf(false)
        compose.setContent {
            FawTheme {
                SettingsScreen(
                    theme = ThemePreferences(),
                    notificationsEnabled = false,
                    showWatchListAvatars = watchAvatars.value,
                    onShowWatchListAvatars = { watchAvatars.value = it },
                    showInboxAvatars = inboxAvatars.value,
                    onShowInboxAvatars = { inboxAvatars.value = it },
                    onBack = {}, onOpenTheme = {}, onOpenAbout = {}, onLanguage = {},
                    onNotifications = {}, onOpenStorage = {},
                )
            }
        }
        listOf(
            R.string.watch_list_avatars to R.string.watch_list_avatars_confirmation,
            R.string.show_inbox_avatars to R.string.show_inbox_avatars_confirmation,
        ).forEach { (label, message) ->
            val setting = compose.onNodeWithText(resources.getString(label))
            setting.assertIsOff().performClick()
            compose.onNodeWithText(resources.getString(message)).assertIsDisplayed()
            val cancel = compose.onNodeWithText(resources.getString(R.string.action_cancel))
            val enable = compose.onNodeWithText(resources.getString(R.string.avatar_enable_anyway))
            assertTrue(enable.fetchSemanticsNode().boundsInRoot.right <= cancel.fetchSemanticsNode().boundsInRoot.left)
            cancel.performClick()
            setting.assertIsOff().performClick()
            enable.performClick()
            setting.assertIsOn().performClick().assertIsOff()
        }
    }

    @Test
    fun siteNewsCanBeDismissedAndReplacedByNewAnnouncement() {
        val first = SiteNews("First announcement", "https://www.furaffinity.net/journal/1/", "https://www.furaffinity.net/")
        val second = first.copy(text = "New announcement", url = "https://www.furaffinity.net/journal/2/")
        val news = mutableStateOf<SiteNews?>(first)
        var opened: SiteNews? = null
        compose.setContent {
            FawTheme(ThemePreferences()) {
                SiteNewsCard(news.value, onOpen = { opened = it }, onDismiss = { if (it == first) news.value = null })
            }
        }
        compose.onNodeWithText(first.text).assertIsDisplayed()
        compose.onNodeWithText(first.text).performTouchInput { click() }
        compose.runOnIdle { assertTrue(opened == first); opened = null }
        compose.onNodeWithText(first.text).performTouchInput { longClick() }
        compose.onNodeWithText(first.text).assertDoesNotExist()
        compose.runOnIdle { assertTrue(opened == null) }
        compose.runOnIdle { news.value = second }
        compose.onNodeWithText(second.text).assertIsDisplayed()
    }

    @Test
    fun dynamicColorDefaultsOffAndCanBeEnabled() {
        var requested: Boolean? = null
        compose.setContent {
            FawTheme(ThemePreferences(themeMode = ThemeMode.LIGHT)) {
                ThemeSettingsScreen(
                    theme = ThemePreferences(
                        themeMode = ThemeMode.SYSTEM,
                        dynamicColor = false,
                        language = AppLanguage.SYSTEM,
                        accent = AccentColor.ORANGE,
                    ),
                    onBack = {},
                    onThemeMode = {},
                    onDynamicColor = { requested = it },
                    onAccent = {},
                    onPaletteStyle = {},
                )
            }
        }

        compose.onNodeWithTag("dynamic_color_switch")
            .assertIsOff()
            .performClick()
        compose.runOnIdle { assertTrue(requested == true) }
    }

    @Test
    fun themeDropdownOffersSystemLightAndDark() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        var requested: ThemeMode? = null
        compose.setContent {
            FawTheme(ThemePreferences(themeMode = ThemeMode.LIGHT)) {
                ThemeSettingsScreen(
                    theme = ThemePreferences(themeMode = ThemeMode.SYSTEM, accent = AccentColor.ORANGE),
                    onBack = {},
                    onThemeMode = { requested = it },
                    onDynamicColor = {},
                    onAccent = {},
                    onPaletteStyle = {},
                )
            }
        }

        compose.onNodeWithText(context.getString(R.string.theme_mode)).performClick()
        compose.onNodeWithText(context.getString(R.string.theme_dark))
            .assertIsDisplayed()
            .performClick()
        compose.runOnIdle { assertTrue(requested == ThemeMode.DARK) }
    }

    @Test
    fun dynamicColorHasOneClickableRowAtDoubleFontScale() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        compose.setContent {
            CompositionLocalProvider(LocalDensity provides Density(LocalDensity.current.density, 2f)) {
                FawTheme(ThemePreferences(themeMode = ThemeMode.LIGHT)) {
                    ThemeSettingsScreen(
                        theme = ThemePreferences(themeMode = ThemeMode.SYSTEM, accent = AccentColor.ORANGE),
                        onBack = {},
                        onThemeMode = {},
                        onDynamicColor = {},
                        onAccent = {},
                        onPaletteStyle = {},
                    )
                }
            }
        }

        compose.onAllNodes(hasText(context.getString(R.string.dynamic_color)) and hasClickAction())
            .assertCountEquals(1)
        compose.onNodeWithTag("dynamic_color_switch").assertIsOff().assertIsDisplayed()
    }

    @Test
    fun classicLocksPaletteOnlyWhileDynamicColorIsOff() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val theme = mutableStateOf(ThemePreferences())
        lateinit var colors: ColorScheme
        compose.setContent {
            FawTheme(theme.value) {
                val scheme = MaterialTheme.colorScheme
                SideEffect { colors = scheme }
                ThemeSettingsScreen(
                    theme = theme.value,
                    onBack = {},
                    onThemeMode = {},
                    onDynamicColor = { theme.value = theme.value.copy(dynamicColor = it) },
                    onAccent = {},
                    onPaletteStyle = { theme.value = theme.value.copy(paletteStyle = it) },
                )
            }
        }

        val paletteRow = compose.onNodeWithText(context.getString(R.string.palette_style))
        val dynamicRow = compose.onNodeWithText(context.getString(R.string.dynamic_color))
        val accentRow = compose.onNodeWithText(context.getString(R.string.accent_color))
        val dynamicSwitch = compose.onNodeWithTag("dynamic_color_switch")
        paletteRow.assertIsNotEnabled()
        assertTrue(dynamicRow.fetchSemanticsNode().boundsInRoot.center.y < accentRow.fetchSemanticsNode().boundsInRoot.center.y)
        dynamicSwitch.assertIsOff().performClick()
        accentRow.assertDoesNotExist()
        val originalColors = compose.runOnIdle { colors }
        paletteRow.assertIsEnabled().performClick()
        compose.onNodeWithText(context.getString(R.string.palette_expressive)).performClick()
        compose.runOnIdle {
            assertTrue(theme.value.paletteStyle == PaletteStyle.EXPRESSIVE)
            assertTrue(
                colors.primary != originalColors.primary ||
                    colors.secondary != originalColors.secondary ||
                    colors.tertiary != originalColors.tertiary,
            )
        }
        dynamicSwitch.performClick()
        accentRow.assertIsDisplayed()
        paletteRow.assertIsNotEnabled()
    }

    @Test
    fun touchingDifferentPositionsMovesDropdownAnchor() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val theme = ThemePreferences(themeMode = ThemeMode.SYSTEM)
        compose.setContent {
            FawTheme(theme) {
                ThemeSettingsScreen(theme, {}, {}, {}, {}, {})
            }
        }

        val row = compose.onNodeWithText(context.getString(R.string.theme_mode))
        val bounds = row.fetchSemanticsNode().boundsInRoot
        val option = compose.onNodeWithText(context.getString(R.string.theme_light))
        compose.onRoot().performTouchInput {
            click(Offset(bounds.left + bounds.width * 0.12f, bounds.center.y))
        }
        val left = option.fetchSemanticsNode().positionOnScreen.x
        option.performClick()
        compose.onRoot().performTouchInput {
            click(Offset(bounds.left + bounds.width * 0.60f, bounds.center.y))
        }
        val right = option.fetchSemanticsNode().positionOnScreen.x
        assertTrue(right - left > 40f)
    }

    @Test
    fun aboutShowsDeveloperAndExpandsNoticeOnDemand() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        compose.setContent { FawTheme { AboutScreen(onBack = {}, onOpenVersion = {}, onOpenReferences = {}, onOpenTerms = {}) } }

        val notices = compose.onNodeWithText(context.getString(R.string.about_disclaimer))
        compose.onNodeWithText("@NickWoluff").performScrollTo().assertIsDisplayed()
        notices.assertDoesNotExist()
        val noticeRow = compose.onNodeWithText(context.getString(R.string.about_notices))
        noticeRow.performScrollTo().performClick()
        notices.performScrollTo().assertIsDisplayed()
        noticeRow.performScrollTo().performClick()
        notices.assertDoesNotExist()
    }

    @Test
    fun termsRequireAnExplicitCheckboxBeforeContinuing() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        var accepted = false
        compose.setContent {
            FawTheme {
                TermsDialog(saving = false, failed = false, onExit = {}) { accepted = true }
            }
        }
        val continueButton = compose.onNodeWithText(context.getString(R.string.action_continue))
        continueButton.assertIsNotEnabled()
        val exitButton = compose.onNodeWithText(context.getString(R.string.terms_exit))
        assertTrue(exitButton.fetchSemanticsNode().boundsInRoot.right < continueButton.fetchSemanticsNode().boundsInRoot.left)
        compose.onNodeWithText(context.getString(R.string.terms_agree)).assertIsNotSelected().performClick().assertIsSelected()
        continueButton.assertIsEnabled().performClick()
        compose.runOnIdle { assertTrue(accepted) }
    }

}
