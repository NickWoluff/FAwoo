package com.nickwoluff.fawoo

import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.click
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.onNodeWithText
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
import com.nickwoluff.fawoo.data.model.SiteNews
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
        compose.onNodeWithText(context.getString(R.string.terms_agree)).performClick()
        continueButton.assertIsEnabled().performClick()
        compose.runOnIdle { assertTrue(accepted) }
    }

}
