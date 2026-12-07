package com.nickwoluff.fawoo.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import android.text.format.Formatter
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Transition
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.updateTransition
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.OpenInBrowser
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Storage
import androidx.compose.material.icons.filled.Style
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.SystemUpdate
import androidx.compose.material.icons.filled.Autorenew
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.SwipeLeft
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.TextButton
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.SheetValue
import androidx.compose.material3.rememberBottomSheetState
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.CenterAlignedTopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import android.widget.Toast
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import coil.compose.AsyncImage
import com.nickwoluff.fawoo.BuildConfig
import com.nickwoluff.fawoo.R
import com.nickwoluff.fawoo.data.network.UpdateResult
import com.nickwoluff.fawoo.ui.UpdateState
import com.nickwoluff.fawoo.ui.components.FilledActionIconButton
import com.nickwoluff.fawoo.data.preferences.AccentColor
import com.nickwoluff.fawoo.data.preferences.AppLanguage
import com.nickwoluff.fawoo.data.preferences.PaletteStyle
import com.nickwoluff.fawoo.data.preferences.ThemeMode
import com.nickwoluff.fawoo.data.preferences.ThemePreferences
import com.nickwoluff.fawoo.ui.components.MenuOption
import com.nickwoluff.fawoo.ui.components.SelectionMenu
import com.nickwoluff.fawoo.ui.navigation.openInBrowser
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun SettingsScreen(
    theme: ThemePreferences,
    notificationsEnabled: Boolean,
    onBack: () -> Unit,
    onOpenTheme: () -> Unit,
    onOpenAbout: () -> Unit,
    onLanguage: (AppLanguage) -> Unit,
    onNotifications: (Boolean) -> Unit,
    onClearCache: suspend () -> Unit,
    readCacheSize: suspend () -> Long = { 0L },
) {
    val context = LocalContext.current
    val snackbar = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val cacheClearedText = stringResource(R.string.cache_cleared)
    val cacheFailedText = stringResource(R.string.retry_later)
    var clearingCache by remember { mutableStateOf(false) }
    var confirmClearCache by rememberSaveable { mutableStateOf(false) }
    var cacheSize by remember { mutableStateOf<Long?>(null) }
    LaunchedEffect(clearingCache) {
        if (!clearingCache) {
            cacheSize = try {
                readCacheSize()
            } catch (cancelled: kotlinx.coroutines.CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                null
            }
        }
    }
    val notificationPermission = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { granted ->
        if (granted) onNotifications(true)
    }
    SettingsPage(R.string.settings_title, onBack, snackbar) {
        SettingsSection(stringResource(R.string.theme_title)) {
            SettingsActionRow(
                leadingIcon = Icons.Filled.Palette,
                title = stringResource(R.string.theme_settings),
                subtitle = themeModeLabel(theme.themeMode),
                showChevron = true,
                onClick = onOpenTheme,
            )
        }

        SettingsSection(stringResource(R.string.settings_section_language)) {
            SettingsDropdownRow(
                leadingIcon = Icons.Filled.Language,
                title = stringResource(R.string.language),
                summary = languageLabel(theme.language),
                items = AppLanguage.entries.map { languageLabel(it) },
                selectedIndex = theme.language.ordinal,
                onSelected = { onLanguage(AppLanguage.entries[it]) },
            )
        }

        SettingsSection(stringResource(R.string.settings_section_notifications)) {
            SettingsSwitchRow(
                leadingIcon = Icons.Filled.Notifications,
                title = stringResource(R.string.notifications),
                subtitle = stringResource(R.string.notifications_summary),
                checked = notificationsEnabled,
                onCheckedChange = { enabled ->
                    if (
                        enabled &&
                        Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                        ContextCompat.checkSelfPermission(
                            context,
                            Manifest.permission.POST_NOTIFICATIONS,
                        ) != PackageManager.PERMISSION_GRANTED
                    ) {
                        notificationPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
                    } else {
                        onNotifications(enabled)
                    }
                },
            )
        }

        SettingsSection(stringResource(R.string.cache_title)) {
            SettingsActionRow(
                leadingIcon = Icons.Filled.Storage,
                title = stringResource(R.string.cache_clear),
                enabled = !clearingCache,
                trailing = { Text(cacheSize?.let { Formatter.formatShortFileSize(context, it) } ?: "—") },
                onClick = { confirmClearCache = true },
            )
        }
        Box(Modifier.fillMaxWidth().clip(MaterialTheme.shapes.large)) {
            SettingsActionRow(
                leadingIcon = Icons.Filled.Info,
                title = stringResource(R.string.about_title),
                showChevron = true,
                onClick = onOpenAbout,
            )
        }
    }
    if (confirmClearCache) {
            AlertDialog(
                onDismissRequest = { confirmClearCache = false },
                title = { Text(stringResource(R.string.cache_clear)) },
                text = { Text(stringResource(R.string.cache_clear_confirm)) },
                dismissButton = {
                    TextButton(onClick = { confirmClearCache = false }) { Text(stringResource(R.string.action_cancel)) }
                },
                confirmButton = {
                    TextButton(onClick = {
                        confirmClearCache = false
                        clearingCache = true
                        scope.launch {
                            val message = try {
                                onClearCache()
                                cacheClearedText
                            } catch (error: kotlinx.coroutines.CancellationException) {
                                throw error
                            } catch (_: Exception) {
                                cacheFailedText
                            } finally {
                                clearingCache = false
                            }
                            snackbar.showSnackbar(message)
                        }
                    }) { Text(stringResource(R.string.action_clear)) }
                },
            )
    }
}

@Composable
fun ThemeSettingsScreen(
    theme: ThemePreferences,
    onBack: () -> Unit,
    onThemeMode: (ThemeMode) -> Unit,
    onDynamicColor: (Boolean) -> Unit,
    onAccent: (AccentColor) -> Unit,
    onPaletteStyle: (PaletteStyle) -> Unit,
    onShowRatingBadges: (Boolean) -> Unit = {},
    onPredictiveBack: (Boolean) -> Unit = {},
) {
    val classic = theme.accent == AccentColor.CLASSIC
    val paletteEnabled = theme.dynamicColor || !classic
    val accentVisibility = updateTransition(!theme.dynamicColor, label = "强调色")
    SettingsPage(R.string.theme_settings, onBack) {
        SettingsSection(stringResource(R.string.theme_title)) {
            SettingsDropdownRow(
                leadingIcon = Icons.Filled.DarkMode,
                title = stringResource(R.string.theme_mode),
                summary = themeModeLabel(theme.themeMode),
                items = ThemeMode.entries.map { themeModeLabel(it) },
                selectedIndex = theme.themeMode.ordinal,
                onSelected = { onThemeMode(ThemeMode.entries[it]) },
            )
        }
        SettingsSection(stringResource(R.string.appearance_section)) {
            SettingsSwitchRow(
                leadingIcon = Icons.Filled.Visibility,
                title = stringResource(R.string.rating_badges),
                subtitle = stringResource(R.string.rating_badges_summary),
                checked = theme.showRatingBadges,
                onCheckedChange = onShowRatingBadges,
            )
        }

        SettingsSection(stringResource(R.string.theme_colors_section)) {
            SettingsSwitchRow(
                leadingIcon = Icons.Filled.Style,
                title = stringResource(R.string.dynamic_color),
                subtitle = stringResource(R.string.dynamic_color_summary),
                checked = theme.dynamicColor,
                onCheckedChange = onDynamicColor,
                testTag = "dynamic_color_switch",
            )
            accentVisibility.SettingsExpansion {
                SettingsDropdownRow(
                    leadingIcon = Icons.Filled.Palette,
                    title = stringResource(R.string.accent_color),
                    summary = accentLabel(theme.accent),
                    items = AccentColor.entries.map { accentLabel(it) },
                    selectedIndex = theme.accent.ordinal,
                    enabled = !theme.dynamicColor,
                    onSelected = { onAccent(AccentColor.entries[it]) },
                )
            }
            SettingsDropdownRow(
                leadingIcon = Icons.Filled.Tune,
                title = stringResource(R.string.palette_style),
                summary = paletteLabel(theme.paletteStyle),
                subtitle = if (paletteEnabled) null else stringResource(R.string.palette_disabled_classic),
                enabled = paletteEnabled,
                items = PaletteStyle.entries.map { paletteLabel(it) },
                selectedIndex = theme.paletteStyle.ordinal,
                onSelected = { onPaletteStyle(PaletteStyle.entries[it]) },
            )
        }
        SettingsSection(stringResource(R.string.navigation_section)) {
            SettingsSwitchRow(
                leadingIcon = Icons.Filled.SwipeLeft,
                title = stringResource(R.string.predictive_back),
                subtitle = stringResource(R.string.predictive_back_summary),
                checked = theme.predictiveBackEnabled,
                onCheckedChange = onPredictiveBack,
            )
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun AboutScreen(onBack: () -> Unit, onOpenVersion: () -> Unit) {
    val context = LocalContext.current
    var noticesExpanded by rememberSaveable { mutableStateOf(false) }
    val noticeVisibility = updateTransition(noticesExpanded, label = "关于页声明")
    val arrowMotion = MaterialTheme.motionScheme.fastSpatialSpec<Float>()
    val rotation by noticeVisibility.animateFloat(
        transitionSpec = { arrowMotion },
        label = "声明箭头",
    ) { expanded -> if (expanded) 180f else 0f }
    SettingsPage(R.string.about_title, onBack) {
        SettingsSection(stringResource(R.string.about_section_version)) {
            SettingsActionRow(
                leadingIcon = Icons.Filled.SystemUpdate,
                title = stringResource(R.string.version_updates),
                trailing = { Text(BuildConfig.VERSION_NAME, style = MaterialTheme.typography.bodyMedium) },
                onClick = onOpenVersion,
            )
        }
        SettingsSection(stringResource(R.string.about_developers)) {
            SettingsActionRow(
                leadingIcon = Icons.Filled.Person,
                title = stringResource(R.string.developer_nick_woluff),
                subtitle = "@NickWoluff",
                showChevron = true,
                leadingContent = {
                    AsyncImage(
                        model = "https://github.com/NickWoluff.png?size=192",
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.size(48.dp).clip(CircleShape),
                    )
                },
                onClick = { context.openInBrowser("https://github.com/NickWoluff") },
            )
        }
        SettingsSection(stringResource(R.string.about_project_support)) {
            SettingsActionRow(
                leadingIcon = Icons.Filled.OpenInBrowser,
                title = stringResource(R.string.about_fa_website),
                subtitle = "furaffinity.net",
                showChevron = true,
                onClick = { context.openInBrowser("https://www.furaffinity.net/") },
            )
            SettingsActionRow(
                leadingIcon = Icons.Filled.Security,
                title = stringResource(R.string.about_notices),
                trailing = {
                    Icon(Icons.Filled.KeyboardArrowDown, contentDescription = null, Modifier.rotate(rotation))
                },
                onClick = { noticesExpanded = !noticesExpanded },
            )
            noticeVisibility.SettingsExpansion {
                SettingsTextBlock {
                    Text(stringResource(R.string.about_disclaimer))
                    Spacer(Modifier.height(8.dp))
                    Text(stringResource(R.string.about_login_note))
                    Spacer(Modifier.height(8.dp))
                    Text(stringResource(R.string.about_terms_note))
                }
            }
        }
    }
}

@Composable
fun VersionScreen(
    state: UpdateState,
    autoCheck: Boolean,
    onBack: () -> Unit,
    onCheck: () -> Unit,
    onAutoCheck: (Boolean) -> Unit,
    onDismissUpdate: () -> Unit,
) {
    val context = LocalContext.current
    androidx.compose.runtime.LaunchedEffect(state.result, state.failed, state.manual) {
        if (!state.manual) return@LaunchedEffect
        when {
            state.result == UpdateResult.UpToDate -> {
                Toast.makeText(context, R.string.version_up_to_date, Toast.LENGTH_SHORT).show()
                onDismissUpdate()
            }
            state.failed -> {
                Toast.makeText(context, R.string.version_check_failed, Toast.LENGTH_SHORT).show()
                onDismissUpdate()
            }
            state.result == UpdateResult.Unavailable -> {
                Toast.makeText(context, R.string.version_unavailable, Toast.LENGTH_SHORT).show()
                onDismissUpdate()
            }
        }
    }
    SettingsPage(R.string.version_updates, onBack) {
        SettingsSection(stringResource(R.string.version_current)) {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = MaterialTheme.shapes.extraSmall,
                color = MaterialTheme.colorScheme.surfaceContainerLowest,
            ) {
                SettingsRowContent(
                    title = stringResource(R.string.version_app),
                    trailing = { Text(BuildConfig.VERSION_NAME, style = MaterialTheme.typography.bodyMedium) },
                )
            }
        }
        SettingsSection(stringResource(R.string.version_update_section)) {
            SettingsActionRow(
                leadingIcon = Icons.Filled.SystemUpdate,
                title = stringResource(if (state.checking) R.string.version_checking else R.string.version_check),
                subtitle = stringResource(R.string.version_check_source),
                enabled = !state.checking,
                onClick = onCheck,
            )
            SettingsSwitchRow(
                leadingIcon = Icons.Filled.Autorenew,
                title = stringResource(R.string.version_auto_check),
                subtitle = stringResource(if (autoCheck) R.string.version_auto_enabled else R.string.version_auto_disabled),
                checked = autoCheck,
                onCheckedChange = onAutoCheck,
            )
        }
    }
    (state.result as? UpdateResult.Available)?.let { UpdateDialog(it, onDismissUpdate) }
}

@Composable
@OptIn(ExperimentalMaterial3Api::class)
fun UpdateDialog(update: UpdateResult.Available, onDismiss: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val sheetState = rememberBottomSheetState(
        initialValue = SheetValue.Hidden,
        enabledValues = setOf(SheetValue.Hidden, SheetValue.Expanded),
    )
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
        tonalElevation = 0.dp,
    ) {
        BoxWithConstraints(Modifier.fillMaxWidth()) {
            val notesHeight = (maxHeight * 0.38f).coerceIn(96.dp, 320.dp)
            Column(
                Modifier.fillMaxWidth().padding(horizontal = 24.dp).padding(bottom = 12.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                Icon(Icons.Filled.SystemUpdate, null, Modifier.size(40.dp), tint = MaterialTheme.colorScheme.primary)
                Column(Modifier.weight(1f)) {
                    Text(
                        stringResource(R.string.version_available, update.version),
                        style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                    )
                    Text(
                        stringResource(R.string.version_current_label, BuildConfig.VERSION_NAME),
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Surface(
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.primaryContainer,
                    contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                ) {
                    Text(
                        stringResource(R.string.version_stable),
                        Modifier.padding(horizontal = 14.dp, vertical = 9.dp),
                        style = MaterialTheme.typography.labelLarge,
                    )
                }
            }
            Surface(
                Modifier.fillMaxWidth().heightIn(min = 96.dp, max = notesHeight),
                shape = MaterialTheme.shapes.large,
                color = MaterialTheme.colorScheme.surfaceContainerHighest,
            ) {
                Column(Modifier.verticalScroll(rememberScrollState()).padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(stringResource(R.string.version_notes), style = MaterialTheme.typography.titleMedium)
                    Text(update.releaseNotes.ifBlank { stringResource(R.string.version_no_notes) }, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                FilledTonalButton(
                    onClick = { scope.launch { sheetState.hide(); onDismiss() } },
                    modifier = Modifier.widthIn(min = 88.dp),
                ) {
                    Text(stringResource(R.string.version_ignore))
                }
                androidx.compose.material3.Button(
                    onClick = {
                        scope.launch {
                            sheetState.hide()
                            onDismiss()
                            context.openInBrowser(update.releaseUrl)
                        }
                    },
                    modifier = Modifier.weight(1f),
                ) { Text(stringResource(R.string.version_open_release)) }
            }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun Transition<Boolean>.SettingsExpansion(content: @Composable () -> Unit) {
    val sizeMotion = MaterialTheme.motionScheme.defaultSpatialSpec<IntSize>()
    val alphaMotion = MaterialTheme.motionScheme.fastEffectsSpec<Float>()
    AnimatedVisibility(
        visible = { it },
        enter = expandVertically(animationSpec = sizeMotion, expandFrom = Alignment.Top) + fadeIn(alphaMotion),
        exit = shrinkVertically(animationSpec = sizeMotion, shrinkTowards = Alignment.Top) + fadeOut(alphaMotion),
    ) {
        content()
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SettingsPage(
    title: Int,
    onBack: () -> Unit,
    snackbar: SnackbarHostState? = null,
    content: @Composable () -> Unit,
) {
    Scaffold(
        topBar = {
            CenterAlignedTopAppBar(
                title = { Text(stringResource(title)) },
                navigationIcon = {
                    FilledActionIconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.back))
                    }
                },
            )
        },
        snackbarHost = { if (snackbar != null) SnackbarHost(snackbar) },
    ) { padding ->
        Box(
            modifier = Modifier.fillMaxSize().padding(padding).consumeWindowInsets(padding),
            contentAlignment = Alignment.TopCenter,
        ) {
            Column(
                modifier = Modifier
                    .widthIn(max = 720.dp)
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp, vertical = 14.dp),
                verticalArrangement = Arrangement.spacedBy(18.dp),
            ) {
                content()
            }
        }
    }
}

@Composable
private fun SettingsSection(
    title: String,
    content: @Composable () -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            text = title,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(start = 4.dp).semantics { heading() },
        )
        Column(
            modifier = Modifier.fillMaxWidth().clip(MaterialTheme.shapes.large),
            verticalArrangement = Arrangement.spacedBy(2.dp),
            content = { content() },
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun SettingsDropdownRow(
    leadingIcon: ImageVector? = null,
    title: String,
    summary: String?,
    items: List<String>,
    selectedIndex: Int,
    onSelected: (Int) -> Unit,
    subtitle: String? = null,
    enabled: Boolean = true,
) {
    SelectionMenu(
        options = items.map { MenuOption(it) },
        selectedIndex = selectedIndex,
        onSelected = onSelected,
        modifier = Modifier.fillMaxWidth(),
        enabled = enabled,
    ) { modifier, onOpen ->
        ListItem(
            onClick = onOpen,
            modifier = modifier.fillMaxWidth(),
            enabled = enabled,
            leadingContent = leadingIcon?.let { icon -> { Icon(icon, contentDescription = null) } },
            supportingContent = subtitle?.let { text -> { Text(text) } },
            trailingContent = summary?.let { value ->
                {
                    Text(
                        value,
                        style = MaterialTheme.typography.bodyMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            },
            shapes = ListItemDefaults.shapes(shape = MaterialTheme.shapes.extraSmall),
            colors = ListItemDefaults.colors(
                containerColor = MaterialTheme.colorScheme.surfaceContainerLowest,
                disabledContainerColor = MaterialTheme.colorScheme.surfaceContainerLowest,
            ),
        ) { Text(title) }
    }
}

@Composable
private fun SettingsSwitchRow(
    leadingIcon: ImageVector? = null,
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    testTag: String? = null,
    enabled: Boolean = true,
) {
    val haptics = LocalHapticFeedback.current
    val toggle = { value: Boolean ->
        haptics.performHapticFeedback(
            if (value) HapticFeedbackType.ToggleOn else HapticFeedbackType.ToggleOff,
        )
        onCheckedChange(value)
    }
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.extraSmall,
        color = MaterialTheme.colorScheme.surfaceContainerLowest,
    ) {
        val tagModifier = testTag?.let { Modifier.testTag(it) } ?: Modifier
        SettingsRowContent(
            modifier = tagModifier.toggleable(
                value = checked,
                role = Role.Switch,
                enabled = enabled,
                onValueChange = toggle,
            ),
            leadingIcon = leadingIcon,
            title = title,
            subtitle = subtitle,
            enabled = enabled,
            trailing = { Switch(checked = checked, enabled = enabled, onCheckedChange = null) },
        )
    }
}

@Composable
private fun SettingsActionRow(
    leadingIcon: ImageVector? = null,
    title: String,
    subtitle: String? = null,
    enabled: Boolean = true,
    showChevron: Boolean = false,
    leadingContent: (@Composable () -> Unit)? = null,
    trailing: (@Composable () -> Unit)? = null,
    onClick: () -> Unit,
) {
    Surface(
        onClick = onClick,
        enabled = enabled,
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.extraSmall,
        color = MaterialTheme.colorScheme.surfaceContainerLowest,
    ) {
        SettingsRowContent(
            leadingIcon = leadingIcon,
            leading = leadingContent,
            title = title,
            subtitle = subtitle,
            enabled = enabled,
            trailing = trailing ?: if (showChevron) {
                { Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null) }
            } else null,
        )
    }
}

@Composable
private fun SettingsTextBlock(content: @Composable () -> Unit) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.extraSmall,
        color = MaterialTheme.colorScheme.surfaceContainerLowest,
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
            content = { content() },
        )
    }
}

@Composable
private fun SettingsRowContent(
    title: String,
    modifier: Modifier = Modifier,
    leadingIcon: ImageVector? = null,
    leading: (@Composable () -> Unit)? = null,
    enabled: Boolean = true,
    subtitle: String? = null,
    trailing: (@Composable () -> Unit)? = null,
) {
    val color = MaterialTheme.colorScheme.onSurface
    val secondary = MaterialTheme.colorScheme.onSurfaceVariant
    ListItem(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically,
        colors = ListItemDefaults.colors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerLowest,
            headlineColor = if (enabled) color else color.copy(alpha = 0.5f),
            supportingColor = secondary,
            leadingIconColor = if (enabled) secondary else secondary.copy(alpha = 0.5f),
            trailingIconColor = if (enabled) secondary else secondary.copy(alpha = 0.5f),
        ),
        supportingContent = subtitle?.let { text -> { Text(text) } },
        leadingContent = leading ?: leadingIcon?.let { icon -> { Icon(icon, contentDescription = null) } },
        trailingContent = trailing,
    ) { Text(title) }
}

@Composable
private fun themeModeLabel(mode: ThemeMode): String = when (mode) {
    ThemeMode.SYSTEM -> stringResource(R.string.theme_system)
    ThemeMode.LIGHT -> stringResource(R.string.theme_light)
    ThemeMode.DARK -> stringResource(R.string.theme_dark)
}

@Composable
private fun languageLabel(language: AppLanguage): String = when (language) {
    AppLanguage.SYSTEM -> stringResource(R.string.language_system)
    AppLanguage.CHINESE -> stringResource(R.string.language_zh)
    AppLanguage.ENGLISH -> stringResource(R.string.language_en)
}

@Composable
private fun accentLabel(color: AccentColor): String = stringResource(
    when (color) {
        AccentColor.CLASSIC -> R.string.accent_classic
        AccentColor.ORANGE -> R.string.accent_orange
        AccentColor.TEAL -> R.string.accent_teal
        AccentColor.BLUE -> R.string.accent_blue
        AccentColor.PURPLE -> R.string.accent_purple
    },
)

@Composable
private fun paletteLabel(style: PaletteStyle): String = stringResource(
    when (style) {
        PaletteStyle.TONAL_SPOT -> R.string.palette_tonal_spot
        PaletteStyle.VIBRANT -> R.string.palette_vibrant
        PaletteStyle.EXPRESSIVE -> R.string.palette_expressive
        PaletteStyle.NEUTRAL -> R.string.palette_neutral
    },
)
