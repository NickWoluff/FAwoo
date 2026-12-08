package com.nickwoluff.fawoo.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.MutableTransitionState
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding

import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CenterAlignedTopAppBar
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import com.nickwoluff.fawoo.R
import com.nickwoluff.fawoo.data.model.SiteNews

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FawTopAppBar(
    title: @Composable () -> Unit,
    navigationIcon: @Composable () -> Unit = {},
    actions: @Composable RowScope.() -> Unit = {},
) {
    CenterAlignedTopAppBar(title = title, navigationIcon = navigationIcon, actions = actions)
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun SiteNewsCard(
    news: SiteNews?,
    onOpen: (SiteNews) -> Unit,
    onDismiss: (SiteNews) -> Unit,
    visibility: MutableTransitionState<Boolean> = remember { MutableTransitionState(news != null) },
) {
    val motion = MaterialTheme.motionScheme
    var outgoing by remember { mutableStateOf(news) }
    SideEffect { if (news != null) outgoing = news }
    AnimatedVisibility(
        visibleState = visibility.apply { targetState = news != null },
        enter = expandVertically(motion.defaultSpatialSpec<IntSize>(), expandFrom = Alignment.Top) +
            fadeIn(motion.fastEffectsSpec()),
        exit = shrinkVertically(motion.defaultSpatialSpec<IntSize>(), shrinkTowards = Alignment.Top) +
            fadeOut(motion.fastEffectsSpec()),
    ) {
        val item = (news ?: outgoing) ?: return@AnimatedVisibility
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = MaterialTheme.shapes.large,
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerHigh),
        ) {
            Box(
                modifier = Modifier.fillMaxWidth().combinedClickable(
                    enabled = news != null,
                    role = Role.Button,
                    onLongClickLabel = stringResource(R.string.site_news_dismiss),
                    onLongClick = { onDismiss(item) },
                    onClick = { onOpen(item) },
                ).heightIn(min = 48.dp).padding(horizontal = 16.dp, vertical = 12.dp),
                contentAlignment = Alignment.CenterStart,
            ) {
                Text(
                    text = item.text,
                    style = MaterialTheme.typography.titleSmall,
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun SiteNewsHintDialog(onConfirm: () -> Unit, onDoNotShowAgain: () -> Unit) {
    SplitActionDialog(
        onDismissRequest = onConfirm,
        title = { Text(stringResource(R.string.site_news_hint_title)) },
        text = { Text(stringResource(R.string.site_news_hint_message)) },
        confirmButton = {
            TextButton(onClick = onConfirm, shapes = ButtonDefaults.shapes()) { Text(stringResource(R.string.site_news_hint_confirm)) }
        },
        dismissButton = {
            TextButton(onClick = onDoNotShowAgain, shapes = ButtonDefaults.shapes()) { Text(stringResource(R.string.site_news_hint_dont_show)) }
        },
    )
}
