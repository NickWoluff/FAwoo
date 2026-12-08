package com.nickwoluff.fawoo.ui.components

import android.view.WindowInsetsController
import android.view.WindowManager
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.MutableTransitionState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.rememberTransition
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.clickable
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.clearText
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.InputChipDefaults
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.SegmentedListItem
import androidx.compose.material3.InputChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.DialogWindowProvider
import com.nickwoluff.fawoo.R
import com.nickwoluff.fawoo.data.model.AppError
import com.nickwoluff.fawoo.data.model.ContentRating
import com.nickwoluff.fawoo.data.model.FilterChoice
import com.nickwoluff.fawoo.data.model.FilterField
import com.nickwoluff.fawoo.data.model.FilterMenu
import com.nickwoluff.fawoo.data.preferences.FeedOptions

@Composable
fun OptionsAction(onClick: () -> Unit) {
    FilledActionIconButton(onClick = onClick) {
        Icon(Icons.Filled.Tune, contentDescription = stringResource(R.string.feed_options))
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun OptionsDrawer(visible: Boolean, onDismiss: () -> Unit, content: @Composable () -> Unit) {
    val hostView = LocalView.current
    val visibility = remember { MutableTransitionState(false) }
    visibility.targetState = visible
    val transition = rememberTransition(visibility, label = "配置抽屉")
    val spatial = MaterialTheme.motionScheme.defaultSpatialSpec<IntSize>()
    val effects = MaterialTheme.motionScheme.fastEffectsSpec<Float>()
    val scrimAlpha by transition.animateFloat(transitionSpec = { effects }, label = "配置遮罩") {
        if (it) 0.32f else 0f
    }
    if (visible || visibility.currentState || !visibility.isIdle) {
        Dialog(
            onDismissRequest = onDismiss,
            properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false),
        ) {
            val view = LocalView.current
            val window = (view.parent as? DialogWindowProvider)?.window
            val openBarAppearance = remember(window) { window?.insetsController?.systemBarsAppearance }
            SideEffect {
                window?.let {
                    val exitFlags = WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE or
                        WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE
                    val barMask = WindowInsetsController.APPEARANCE_LIGHT_STATUS_BARS or
                        WindowInsetsController.APPEARANCE_LIGHT_NAVIGATION_BARS
                    window.clearFlags(WindowManager.LayoutParams.FLAG_DIM_BEHIND)
                    if (visible) {
                        openBarAppearance?.let { window.insetsController?.setSystemBarsAppearance(it, barMask) }
                        window.clearFlags(exitFlags)
                    } else {
                        // 窗口仍在绘制收起动画时，立刻恢复下层的系统栏样式和输入。
                        hostView.windowInsetsController?.systemBarsAppearance?.let { appearance ->
                            window.insetsController?.setSystemBarsAppearance(appearance, barMask)
                        }
                        window.addFlags(exitFlags)
                    }
                }
            }
            val scrimColor = MaterialTheme.colorScheme.scrim
            BoxWithConstraints(Modifier.fillMaxSize()) {
                Box(Modifier.fillMaxSize().graphicsLayer { alpha = scrimAlpha }.background(scrimColor).clickable(
                    interactionSource = null,
                    indication = null,
                    enabled = visible,
                    onClickLabel = stringResource(R.string.close),
                    onClick = onDismiss,
                ))
                transition.AnimatedVisibility(
                    visible = { it },
                    modifier = Modifier.align(Alignment.TopCenter)
                        .windowInsetsPadding(WindowInsets.safeDrawing)
                        .padding(horizontal = 8.dp),
                    enter = expandVertically(animationSpec = spatial, expandFrom = Alignment.Top) + fadeIn(effects),
                    exit = shrinkVertically(animationSpec = spatial, shrinkTowards = Alignment.Top) + fadeOut(effects),
                ) {
                    Surface(
                        modifier = Modifier.widthIn(max = 560.dp).fillMaxWidth().heightIn(max = maxHeight * 0.86f),
                        color = MaterialTheme.colorScheme.surfaceContainerHigh,
                        shape = MaterialTheme.shapes.large,
                    ) {
                        Column(
                            Modifier.verticalScroll(rememberScrollState()).padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    stringResource(R.string.feed_options),
                                    Modifier.weight(1f),
                                    style = MaterialTheme.typography.titleLarge,
                                )
                                FilledActionIconButton(onClick = onDismiss) {
                                    Icon(Icons.Filled.Close, stringResource(R.string.close))
                                }
                            }
                            content()
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun FeedOptionsContent(
    value: FeedOptions,
    onChange: (FeedOptions) -> Unit,
    showTitles: Boolean,
    onShowTitles: (Boolean) -> Unit,
    catalog: Map<FilterField, FilterMenu>,
    catalogError: AppError? = null,
    onRetryCatalog: () -> Unit = {},
    onVerifyCatalog: (String) -> Unit = {},
) {
    val keyword = rememberTextFieldState()
    val addKeyword = {
        val tag = keyword.text.toString().trim().lowercase()
        if (tag.isNotEmpty()) {
            onChange(value.copy(blockedTags = value.blockedTags + tag))
            keyword.clearText()
        }
    }
    RatingFilterRow(value.ratings) { onChange(value.copy(ratings = it)) }
    val typeOptions = catalog[FilterField.TYPE]?.choices ?: listOf(
        FilterChoice("art", stringResource(R.string.type_art)),
        FilterChoice("story", stringResource(R.string.type_story)),
        FilterChoice("music", stringResource(R.string.type_music)),
        FilterChoice("video", stringResource(R.string.type_video)),
    )
    Column(verticalArrangement = Arrangement.spacedBy(ListItemDefaults.SegmentedGap)) {
        DropdownFilter(
            label = stringResource(R.string.filter_type),
            selected = value.type,
            options = typeOptions,
            index = 0,
            count = 4,
            useOptionValue = catalog[FilterField.TYPE] == null,
        ) { onChange(value.copy(type = it)) }
        DropdownFilter(
            label = stringResource(R.string.submission_category),
            selected = value.category,
            options = catalog[FilterField.CATEGORY]?.choices ?: CATEGORY_OPTIONS,
            index = 1,
            count = 4,
        ) { onChange(value.copy(category = it)) }
        DropdownFilter(
            label = stringResource(R.string.submission_species),
            selected = value.species,
            options = catalog[FilterField.SPECIES]?.choices ?: SPECIES_OPTIONS,
            index = 2,
            count = 4,
        ) { onChange(value.copy(species = it)) }
        DropdownFilter(
            label = stringResource(R.string.submission_gender),
            selected = value.gender,
            options = catalog[FilterField.GENDER]?.choices ?: GENDER_OPTIONS,
            index = 3,
            count = 4,
        ) { onChange(value.copy(gender = it)) }
    }
    when (catalogError) {
        is AppError.ChallengeRequired -> {
            Text(stringResource(R.string.filter_catalog_verification), style = MaterialTheme.typography.bodySmall)
            TextButton(onClick = { onVerifyCatalog(catalogError.url) }, shapes = ButtonDefaults.shapes()) {
                Text(stringResource(R.string.filter_catalog_verify))
            }
        }
        null -> Unit
        else -> {
            Text(stringResource(R.string.filter_catalog_unavailable), style = MaterialTheme.typography.bodySmall)
            TextButton(onClick = onRetryCatalog, shapes = ButtonDefaults.shapes()) { Text(stringResource(R.string.filter_catalog_retry)) }
        }
    }
    Column(verticalArrangement = Arrangement.spacedBy(ListItemDefaults.SegmentedGap)) {
        ShowTitlesOption(showTitles, onShowTitles, index = 0, count = 2)
        OptionsSwitchRow(
            label = stringResource(R.string.hide_untagged),
            checked = value.hideUntagged,
            onCheckedChange = { onChange(value.copy(hideUntagged = it)) },
            index = 1,
            count = 2,
        )
    }
    HorizontalDivider()
    Text(stringResource(R.string.blocked_tags), style = MaterialTheme.typography.titleMedium)
    Text(stringResource(R.string.blocked_tags_help), style = MaterialTheme.typography.bodySmall)
    TextField(
        state = keyword,
        label = { Text(stringResource(R.string.blocked_tag_hint)) },
        lineLimits = TextFieldLineLimits.SingleLine,
        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
        onKeyboardAction = { performDefaultAction ->
            addKeyword()
            performDefaultAction()
        },
        shape = TextFieldDefaults.roundedShape,
        colors = TextFieldDefaults.tonalColors(),
        trailingIcon = {
            FilledTonalIconButton(
                onClick = addKeyword,
                modifier = Modifier.padding(end = 4.dp),
                enabled = keyword.text.isNotBlank(),
                shapes = IconButtonDefaults.shapes(),
            ) {
                Icon(Icons.Filled.Add, contentDescription = stringResource(R.string.action_add))
            }
        },
        modifier = Modifier.fillMaxWidth(),
    )
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        value.blockedTags.sorted().forEach { tag ->
            InputChip(
                selected = false,
                shapes = InputChipDefaults.shapes(),
                onClick = { onChange(value.copy(blockedTags = value.blockedTags - tag)) },
                label = { Text(tag) },
                trailingIcon = { Icon(Icons.Filled.Close, stringResource(R.string.action_remove_tag, tag)) },
            )
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun RatingFilterRow(selectedRatings: Set<ContentRating>, onChange: (Set<ContentRating>) -> Unit) {
    SegmentedListItem(
        modifier = Modifier.fillMaxWidth(),
        shapes = ListItemDefaults.segmentedShapes(index = 0, count = 1),
    ) {
        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(stringResource(R.string.filter_rating))
            FlowRow(
                modifier = Modifier.weight(1f),
                horizontalArrangement = Arrangement.spacedBy(4.dp, Alignment.End),
            ) {
                ContentRating.entries.forEach { rating ->
                    val selected = rating in selectedRatings
                    val label = when (rating) {
                        ContentRating.GENERAL -> R.string.rating_general
                        ContentRating.MATURE -> R.string.rating_mature
                        ContentRating.ADULT -> R.string.rating_adult
                    }
                    AccentFilterChip(
                        selected = selected,
                        onClick = {
                            onChange(if (selected) selectedRatings - rating else selectedRatings + rating)
                        },
                        label = { Text(stringResource(label)) },
                        contentPadding = PaddingValues(horizontal = 6.dp),
                    )
                }
            }
        }
    }
}

@Composable
fun ShowTitlesOption(
    showTitles: Boolean,
    onShowTitles: (Boolean) -> Unit,
    index: Int = 0,
    count: Int = 1,
) {
    OptionsSwitchRow(stringResource(R.string.profile_show_titles), showTitles, onShowTitles, index, count)
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun OptionsSwitchRow(
    label: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    index: Int,
    count: Int,
) {
    val haptics = LocalHapticFeedback.current
    SegmentedListItem(
        modifier = Modifier.fillMaxWidth().toggleable(checked, role = Role.Switch) { value ->
            haptics.performHapticFeedback(if (value) HapticFeedbackType.ToggleOn else HapticFeedbackType.ToggleOff)
            onCheckedChange(value)
        },
        shapes = ListItemDefaults.segmentedShapes(index, count),
        trailingContent = { Switch(checked = checked, onCheckedChange = null) },
    ) { Text(label) }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun DropdownFilter(
    label: String,
    selected: String,
    options: List<FilterChoice>,
    index: Int,
    count: Int,
    useOptionValue: Boolean = false,
    onSelect: (String) -> Unit,
) {
    val any = stringResource(R.string.filter_any)
    val choices = listOf(FilterChoice("", any)) + options
    val selectedIndex = choices.indexOfFirst {
        it.value.equals(selected, true) || it.label.equals(selected, true)
    }
    SelectionMenu(
        options = choices.map { MenuOption(it.label, it.group) },
        selectedIndex = selectedIndex,
        onSelected = { selectedOption ->
            val choice = choices[selectedOption]
            onSelect(if (selectedOption == 0 || useOptionValue) choice.value else choice.label)
        },
        modifier = Modifier.fillMaxWidth(),
    ) { modifier, onOpen ->
        SegmentedListItem(
            onClick = onOpen,
            modifier = modifier.fillMaxWidth().semantics { role = Role.Button },
            shapes = ListItemDefaults.segmentedShapes(index, count),
            trailingContent = {
                Text(
                    text = choices.getOrNull(selectedIndex)?.label ?: selected,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            },
        ) { Text(label) }
    }
}

private val CATEGORY_OPTIONS = listOf(
    "Artwork (Digital)", "Artwork (Traditional)", "Cel Shading", "Crafting", "Designs",
    "Flash", "Fursuiting", "Music", "Photography", "Poetry", "Prose", "Sculpting", "Other",
).map { FilterChoice(it, it) }

private val SPECIES_OPTIONS = listOf(
    "Canine (Other)", "Coyote", "Dog", "Fox", "Jackal", "Wolf",
    "Feline (Other)", "Cheetah", "Cougar", "Housecat", "Leopard", "Lion", "Lynx", "Tiger",
    "Avian (Other)", "Crow", "Eagle", "Hawk", "Owl", "Parrot",
    "Equine (Other)", "Horse", "Zebra", "Deer", "Cow", "Goat", "Sheep",
    "Bear", "Bat", "Ferret", "Otter", "Raccoon", "Rabbit", "Mouse", "Rat", "Squirrel",
    "Reptile (Other)", "Alligator", "Lizard", "Snake", "Turtle", "Dragon",
    "Frog", "Shark", "Dolphin", "Orca", "Fish", "Insect", "Human", "Other",
).map { FilterChoice(it, it) }

private val GENDER_OPTIONS = listOf(
    "Male", "Female", "Herm", "Intersex", "Non-binary", "Multiple", "Other",
).map { FilterChoice(it, it) }
