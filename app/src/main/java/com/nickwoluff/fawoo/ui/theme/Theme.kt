package com.nickwoluff.fawoo.ui.theme

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialExpressiveTheme
import androidx.compose.material3.MotionScheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.colorResource
import androidx.core.view.WindowCompat
import com.materialkolor.dynamiccolor.DynamicColor
import com.materialkolor.dynamiccolor.MaterialDynamicColors
import com.materialkolor.hct.Hct
import com.materialkolor.scheme.SchemeExpressive
import com.materialkolor.scheme.SchemeNeutral
import com.materialkolor.scheme.SchemeTonalSpot
import com.materialkolor.scheme.SchemeVibrant
import com.nickwoluff.fawoo.data.preferences.AccentColor
import com.nickwoluff.fawoo.data.preferences.PaletteStyle
import com.nickwoluff.fawoo.data.preferences.ThemeMode
import com.nickwoluff.fawoo.data.preferences.ThemePreferences
import com.nickwoluff.fawoo.ui.components.LocalShowRatingBadges

internal val ClassicAccent = Color(0xFFFFA428)

internal fun classicColorScheme(dark: Boolean): ColorScheme {
    val base = if (dark) darkColorScheme() else lightColorScheme()
    val background = if (dark) Color(0xFF141414) else Color.White
    val foreground = if (dark) Color.White else Color.Black
    val secondaryText = if (dark) Color(0xFFDADADA) else Color(0xFF333333)
    val low = if (dark) Color.Black else Color(0xFFF6F3ED)
    val middle = if (dark) Color(0xFF1C1C1C) else Color(0xFFF0F0F0)
    val high = if (dark) Color(0xFF262626) else Color(0xFFE8E8E8)
    val highest = if (dark) Color(0xFF303030) else Color(0xFFDEDEDE)
    return base.copy(
        primary = ClassicAccent,
        onPrimary = Color.Black,
        primaryContainer = ClassicAccent,
        onPrimaryContainer = Color.Black,
        inversePrimary = ClassicAccent,
        secondary = foreground,
        onSecondary = background,
        secondaryContainer = ClassicAccent,
        onSecondaryContainer = Color.Black,
        tertiary = foreground,
        onTertiary = background,
        tertiaryContainer = high,
        onTertiaryContainer = foreground,
        background = background,
        onBackground = foreground,
        surface = background,
        onSurface = foreground,
        surfaceVariant = high,
        onSurfaceVariant = secondaryText,
        surfaceTint = Color.Transparent,
        inverseSurface = foreground,
        inverseOnSurface = background,
        outline = if (dark) Color(0xFF929292) else Color(0xFF676767),
        outlineVariant = if (dark) Color(0xFF424242) else Color(0xFFBEBEBE),
        surfaceBright = if (dark) highest else background,
        surfaceDim = if (dark) background else highest,
        surfaceContainerLowest = if (dark) Color.Black else Color(0xFFFAF7F1),
        surfaceContainerLow = low,
        surfaceContainer = middle,
        surfaceContainerHigh = high,
        surfaceContainerHighest = highest,
        primaryFixed = ClassicAccent,
        primaryFixedDim = ClassicAccent,
        onPrimaryFixed = Color.Black,
        onPrimaryFixedVariant = Color.Black,
        secondaryFixed = middle,
        secondaryFixedDim = high,
        onSecondaryFixed = foreground,
        onSecondaryFixedVariant = secondaryText,
        tertiaryFixed = middle,
        tertiaryFixedDim = high,
        onTertiaryFixed = foreground,
        onTertiaryFixedVariant = secondaryText,
    )
}

private fun accentColorScheme(accent: AccentColor, style: PaletteStyle, dark: Boolean): ColorScheme {
    val source = when (accent) {
        AccentColor.CLASSIC -> return classicColorScheme(dark)
        AccentColor.ORANGE -> Color(0xFFBA5300)
        AccentColor.TEAL -> Color(0xFF008577)
        AccentColor.BLUE -> Color(0xFF386AFA)
        AccentColor.PURPLE -> Color(0xFF7957C8)
    }
    return materialColorScheme(source, style, dark)
}

private fun materialColorScheme(sourceColor: Color, style: PaletteStyle, dark: Boolean): ColorScheme {
    val source = Hct.fromInt(sourceColor.toArgb())
    val scheme = when (style) {
        PaletteStyle.TONAL_SPOT -> SchemeTonalSpot(source, dark, 0.0)
        PaletteStyle.VIBRANT -> SchemeVibrant(source, dark, 0.0)
        PaletteStyle.EXPRESSIVE -> SchemeExpressive(source, dark, 0.0)
        PaletteStyle.NEUTRAL -> SchemeNeutral(source, dark, 0.0)
    }
    val roles = MaterialDynamicColors()
    fun color(role: DynamicColor) = Color(role.getArgb(scheme))
    return (if (dark) darkColorScheme() else lightColorScheme()).copy(
        primary = color(roles.primary()),
        onPrimary = color(roles.onPrimary()),
        primaryContainer = color(roles.primaryContainer()),
        onPrimaryContainer = color(roles.onPrimaryContainer()),
        inversePrimary = color(roles.inversePrimary()),
        secondary = color(roles.secondary()),
        onSecondary = color(roles.onSecondary()),
        secondaryContainer = color(roles.secondaryContainer()),
        onSecondaryContainer = color(roles.onSecondaryContainer()),
        tertiary = color(roles.tertiary()),
        onTertiary = color(roles.onTertiary()),
        tertiaryContainer = color(roles.tertiaryContainer()),
        onTertiaryContainer = color(roles.onTertiaryContainer()),
        background = color(roles.background()),
        onBackground = color(roles.onBackground()),
        surface = color(roles.surface()),
        onSurface = color(roles.onSurface()),
        surfaceVariant = color(roles.surfaceVariant()),
        onSurfaceVariant = color(roles.onSurfaceVariant()),
        surfaceTint = color(roles.surfaceTint()),
        inverseSurface = color(roles.inverseSurface()),
        inverseOnSurface = color(roles.inverseOnSurface()),
        error = color(roles.error()),
        onError = color(roles.onError()),
        errorContainer = color(roles.errorContainer()),
        onErrorContainer = color(roles.onErrorContainer()),
        outline = color(roles.outline()),
        outlineVariant = color(roles.outlineVariant()),
        scrim = color(roles.scrim()),
        surfaceBright = color(roles.surfaceBright()),
        surfaceDim = color(roles.surfaceDim()),
        surfaceContainerLowest = color(roles.surfaceContainerLowest()),
        surfaceContainerLow = color(roles.surfaceContainerLow()),
        surfaceContainer = color(roles.surfaceContainer()),
        surfaceContainerHigh = color(roles.surfaceContainerHigh()),
        surfaceContainerHighest = color(roles.surfaceContainerHighest()),
        primaryFixed = color(roles.primaryFixed()),
        primaryFixedDim = color(roles.primaryFixedDim()),
        onPrimaryFixed = color(roles.onPrimaryFixed()),
        onPrimaryFixedVariant = color(roles.onPrimaryFixedVariant()),
        secondaryFixed = color(roles.secondaryFixed()),
        secondaryFixedDim = color(roles.secondaryFixedDim()),
        onSecondaryFixed = color(roles.onSecondaryFixed()),
        onSecondaryFixedVariant = color(roles.onSecondaryFixedVariant()),
        tertiaryFixed = color(roles.tertiaryFixed()),
        tertiaryFixedDim = color(roles.tertiaryFixedDim()),
        onTertiaryFixed = color(roles.onTertiaryFixed()),
        onTertiaryFixedVariant = color(roles.onTertiaryFixedVariant()),
    )
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun FawTheme(
    preferences: ThemePreferences = ThemePreferences(),
    content: @Composable () -> Unit,
) {
    val dark = when (preferences.themeMode) {
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
    }
    val view = LocalView.current
    val wallpaperAccent = if (preferences.dynamicColor) colorResource(android.R.color.system_accent1_500) else null
    val colorScheme = remember(dark, wallpaperAccent, preferences.accent, preferences.paletteStyle) {
        if (wallpaperAccent != null) materialColorScheme(wallpaperAccent, preferences.paletteStyle, dark)
        else accentColorScheme(preferences.accent, preferences.paletteStyle, dark)
    }
    if (!view.isInEditMode) {
        SideEffect {
            view.context.findActivity()?.window?.let { window ->
                WindowCompat.getInsetsController(window, view).apply {
                    isAppearanceLightStatusBars = !dark
                    isAppearanceLightNavigationBars = !dark
                }
                window.isNavigationBarContrastEnforced = false
            }
        }
    }
    MaterialExpressiveTheme(
        colorScheme = colorScheme,
        motionScheme = MotionScheme.expressive(),
        content = { CompositionLocalProvider(LocalShowRatingBadges provides preferences.showRatingBadges, content = content) },
    )
}

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}
