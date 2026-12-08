package com.nickwoluff.fawoo.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CenterAlignedTopAppBar
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.compositionLocalOf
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
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.nickwoluff.fawoo.R
import com.nickwoluff.fawoo.data.model.SiteNews
import com.nickwoluff.fawoo.ui.FawViewModel

private val LocalSiteNews = compositionLocalOf<@Composable () -> Unit> { {} }

@Composable
fun ProvideSiteNews(model: FawViewModel, onOpen: (SiteNews) -> Unit, content: @Composable () -> Unit) {
    val news by model.siteNews.collectAsStateWithLifecycle()
    val dismissing by model.dismissingNews.collectAsStateWithLifecycle()
    CompositionLocalProvider(LocalSiteNews provides {
        SiteNewsCard(
            news = news?.takeUnless { it.url == dismissing?.url && it.text == dismissing?.text },
            onOpen = onOpen,
            onDismiss = model::dismissNews,
        )
    }, content = content)
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FawTopAppBar(
    title: @Composable () -> Unit,
    navigationIcon: @Composable () -> Unit = {},
    actions: @Composable RowScope.() -> Unit = {},
) {
    Column {
        CenterAlignedTopAppBar(title = title, navigationIcon = navigationIcon, actions = actions)
        LocalSiteNews.current()
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun SiteNewsCard(news: SiteNews?, onOpen: (SiteNews) -> Unit, onDismiss: (SiteNews) -> Unit) {
    val motion = MaterialTheme.motionScheme
    var outgoing by remember { mutableStateOf(news) }
    SideEffect { if (news != null) outgoing = news }
    AnimatedVisibility(
        visible = news != null,
        enter = expandVertically(motion.defaultSpatialSpec<IntSize>(), expandFrom = Alignment.Top) +
            fadeIn(motion.fastEffectsSpec()),
        exit = shrinkVertically(motion.defaultSpatialSpec<IntSize>(), shrinkTowards = Alignment.Top) +
            fadeOut(motion.fastEffectsSpec()),
    ) {
        val item = (news ?: outgoing) ?: return@AnimatedVisibility
        Card(
            modifier = Modifier.fillMaxWidth().padding(horizontal = StaggeredFeedPadding, vertical = 4.dp),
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

@Composable
internal fun SiteNewsHintDialog(onConfirm: () -> Unit, onDoNotShowAgain: () -> Unit) {
    AlertDialog(
        onDismissRequest = onConfirm,
        title = { Text(stringResource(R.string.site_news_hint_title)) },
        text = { Text(stringResource(R.string.site_news_hint_message)) },
        confirmButton = {
            TextButton(onClick = onConfirm) { Text(stringResource(R.string.site_news_hint_confirm)) }
        },
        dismissButton = {
            TextButton(onClick = onDoNotShowAgain) { Text(stringResource(R.string.site_news_hint_dont_show)) }
        },
    )
}
