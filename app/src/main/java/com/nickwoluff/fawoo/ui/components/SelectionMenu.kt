package com.nickwoluff.fawoo.ui.components

import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.absoluteOffset
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.DropdownMenuGroup
import androidx.compose.material3.DropdownMenuPopup
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuDefaults
import androidx.compose.material3.SelectableDropdownMenuItem
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.AbsoluteAlignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import kotlin.math.roundToInt

internal data class MenuOption(val label: String, val group: String = "")

@Composable
internal fun SelectionMenu(
    options: List<MenuOption>,
    selectedIndex: Int,
    onSelected: (Int) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    anchor: @Composable (Modifier, () -> Unit) -> Unit,
) {
    var expanded by remember(enabled) { mutableStateOf(false) }
    var anchorPosition by remember { mutableStateOf(IntOffset.Zero) }
    val pendingPress = remember { mutableStateOf<Offset?>(null) }
    val groupedOptions = remember(options) { options.withIndex().groupBy { it.value.group } }
    val scrollState = rememberScrollState()
    val haptics = LocalHapticFeedback.current
    Box(modifier) {
        anchor(
            Modifier.pointerInput(enabled) {
                if (!enabled) return@pointerInput
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                    pendingPress.value = down.position
                    try {
                        do {
                            val event = awaitPointerEvent(PointerEventPass.Final)
                        } while (event.changes.any { it.pressed })
                    } finally {
                        pendingPress.value = null
                    }
                }
            },
        ) {
            if (enabled) {
                anchorPosition = pendingPress.value?.let { IntOffset(it.x.roundToInt(), it.y.roundToInt()) }
                    ?: IntOffset.Zero
                haptics.performHapticFeedback(HapticFeedbackType.ContextClick)
                expanded = true
            }
        }
        Box(
            Modifier.align(AbsoluteAlignment.TopLeft).absoluteOffset { anchorPosition }.size(1.dp),
        ) {
            DropdownMenuPopup(
                expanded = expanded,
                onDismissRequest = { expanded = false },
                // 阴影和滚动内容共用同一个弹窗，但阴影绘制在滚动裁剪区域之外。
                modifier = Modifier.padding(MenuDefaults.ShadowElevation * 6),
            ) {
                Surface(
                    modifier = Modifier.widthIn(max = 320.dp).heightIn(max = 320.dp),
                    shape = MenuDefaults.standaloneGroupShape,
                    color = MenuDefaults.groupStandardContainerColor,
                    shadowElevation = MenuDefaults.ShadowElevation,
                ) {
                    Column(
                        modifier = Modifier.verticalScroll(scrollState),
                        verticalArrangement = Arrangement.spacedBy(MenuDefaults.GroupSpacing),
                    ) {
                        groupedOptions.forEach { (group, items) ->
                            DropdownMenuGroup(
                                shapes = MenuDefaults.groupShapes(),
                                containerColor = Color.Transparent,
                                shadowElevation = 0.dp,
                            ) {
                                if (group.isNotBlank()) Text(
                                    text = group,
                                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                                items.forEachIndexed { indexInGroup, (index, option) ->
                                    SelectableDropdownMenuItem(
                                        selected = index == selectedIndex,
                                        text = { Text(option.label) },
                                        shapes = MenuDefaults.itemShape(indexInGroup, items.size),
                                        colors = MenuDefaults.selectableItemColors(
                                            selectedContainerColor = MaterialTheme.colorScheme.primary,
                                            selectedTextColor = MaterialTheme.colorScheme.onPrimary,
                                            selectedLeadingIconColor = MaterialTheme.colorScheme.onPrimary,
                                        ),
                                        onClick = {
                                            if (expanded) {
                                                expanded = false
                                                haptics.performHapticFeedback(HapticFeedbackType.Confirm)
                                                onSelected(index)
                                            }
                                        },
                                        leadingIcon = { Spacer(Modifier.size(MenuDefaults.LeadingIconSize)) },
                                        selectedLeadingIcon = {
                                            Icon(Icons.Filled.Check, null, Modifier.size(MenuDefaults.LeadingIconSize))
                                        },
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
