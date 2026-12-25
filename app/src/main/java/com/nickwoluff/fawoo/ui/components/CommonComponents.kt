package com.nickwoluff.fawoo.ui.components

import android.text.Html
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyGridScope
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.lazy.staggeredgrid.LazyVerticalStaggeredGrid
import androidx.compose.foundation.lazy.staggeredgrid.StaggeredGridCells
import androidx.compose.foundation.lazy.staggeredgrid.StaggeredGridItemSpan
import androidx.compose.foundation.lazy.staggeredgrid.items
import androidx.compose.foundation.lazy.staggeredgrid.rememberLazyStaggeredGridState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Collections
import androidx.compose.material.icons.filled.AccountCircle
import androidx.compose.material.icons.filled.OpenInBrowser
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.WifiOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.Dp
import coil.compose.AsyncImage
import coil.compose.SubcomposeAsyncImage
import coil.compose.SubcomposeAsyncImageContent
import com.nickwoluff.fawoo.R
import com.nickwoluff.fawoo.SettingsActivity
import com.nickwoluff.fawoo.data.model.AppError
import com.nickwoluff.fawoo.data.model.ContentRating
import com.nickwoluff.fawoo.data.model.Paged
import com.nickwoluff.fawoo.data.model.SubmissionCard
import com.nickwoluff.fawoo.data.model.WatchUser
import com.nickwoluff.fawoo.data.network.SiteAccessIssue

val LocalShowRatingBadges = compositionLocalOf { true }

internal val StaggeredFeedPadding = 8.dp

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun FilledActionIconButton(onClick: () -> Unit, content: @Composable () -> Unit) {
    FilledTonalIconButton(onClick = onClick, shapes = IconButtonDefaults.shapes(), content = content)
}

@Composable
fun AccountNames(
    username: String,
    displayName: String,
    modifier: Modifier = Modifier,
    centered: Boolean = false,
    placeholder: String = "",
    compact: Boolean = false,
    hasFaPlus: Boolean = false,
) {
    val name = displayName.trim().takeUnless { it.equals(username, ignoreCase = true) }.orEmpty()
    val handle = username.takeIf(String::isNotBlank)?.let { "@$it" }
    Column(modifier, horizontalAlignment = if (centered) Alignment.CenterHorizontally else Alignment.Start) {
        Nickname(
            text = name.ifBlank { handle ?: placeholder },
            hasFaPlus = hasFaPlus,
            style = when {
                compact -> MaterialTheme.typography.labelLarge
                centered -> MaterialTheme.typography.titleMedium
                else -> MaterialTheme.typography.titleLarge
            },
        )
        if (name.isNotBlank() && handle != null) Text(
            text = handle,
            style = if (compact) MaterialTheme.typography.labelMedium else MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = if (centered) TextAlign.Center else TextAlign.Start,
        )
    }
}

@Composable
fun Nickname(
    text: String,
    hasFaPlus: Boolean,
    style: TextStyle = androidx.compose.material3.LocalTextStyle.current,
    maxLines: Int = Int.MAX_VALUE,
) {
    if (text.isBlank()) return
    Row(
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (hasFaPlus) AsyncImage(
            model = "https://d.furaffinity.net/media/static/img/icons/badges/the-golden-pawb.webp",
            contentDescription = stringResource(R.string.fa_plus_member),
            modifier = Modifier.size(16.dp),
        )
        Text(
            text, modifier = Modifier.weight(1f, fill = false), style = style,
            maxLines = maxLines, overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
fun UserAvatar(url: String, size: Dp, modifier: Modifier = Modifier) {
    val frame = modifier.size(size).clip(CircleShape)
    if (url.isBlank()) {
        Icon(Icons.Filled.AccountCircle, null, frame)
    } else {
        SubcomposeAsyncImage(
            model = url,
            imageLoader = com.nickwoluff.fawoo.FawApplication.instance.cacheStorage.avatarLoader,
            contentDescription = null,
            modifier = frame,
            contentScale = ContentScale.Crop,
            loading = { Icon(Icons.Filled.AccountCircle, null, Modifier.fillMaxSize()) },
            error = { Icon(Icons.Filled.AccountCircle, null, Modifier.fillMaxSize()) },
            success = { SubcomposeAsyncImageContent() },
        )
    }
}

@Composable
fun WatchUserAvatar(user: WatchUser, size: Dp, loadAvatar: suspend (String) -> String) {
    val avatar by produceState(user.avatarUrl, user.username, user.avatarUrl) {
        value = user.avatarUrl.ifBlank { loadAvatar(user.username) }
    }
    UserAvatar(avatar, size)
}

@Composable
fun SubmissionGrid(
    page: Paged<SubmissionCard>,
    onSubmissionClick: (SubmissionCard) -> Unit,
    modifier: Modifier = Modifier,
    onLoadMore: (() -> Unit)? = null,
    loadingMore: Boolean = false,
    pageError: AppError? = null,
    header: (LazyGridScope.() -> Unit)? = null,
    showTitles: Boolean = true,
    contentPadding: PaddingValues = PaddingValues(horizontal = 20.dp, vertical = 12.dp),
) {
    val gridState = rememberLazyGridState()
    val distinctItems = page.items.distinctBy { it.id }
    val hasMore = page.nextUrl != null && onLoadMore != null
    val loadMore = onLoadMore ?: {}
    val overscrollState = rememberLoadMoreOverscrollState()
    val overscrollConnection = rememberLoadMoreOverscrollConnection(
        state = overscrollState,
        scrollState = gridState,
        loadMoreEnabled = hasMore && !loadingMore,
        loadKey = page.nextUrl,
        onLoadMore = loadMore,
    )
    LoadMoreOverscrollEffect(overscrollState, loadingMore, pageError, page.nextUrl)
    Box(modifier.fillMaxSize()) {
        LazyVerticalGrid(
            columns = GridCells.Adaptive(minSize = 156.dp),
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer { translationY = -overscrollState.offsetPx }
                .nestedScroll(overscrollConnection),
            state = gridState,
            contentPadding = contentPadding,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            overscrollEffect = null,
        ) {
            header?.invoke(this)
            items(distinctItems, key = { it.id }) { submission ->
                SubmissionGridCard(
                    submission = submission,
                    onClick = { onSubmissionClick(submission) },
                    modifier = Modifier.animateItem(),
                    showTitles = showTitles,
                )
            }
        }
        if (hasMore) {
            LoadMoreOverscrollIndicator(overscrollState, loadingMore)
        }
    }
}

fun LazyGridScope.fullSpan(content: @Composable () -> Unit) {
    item(span = { GridItemSpan(maxLineSpan) }) { content() }
}

@Composable
fun SubmissionMasonry(
    page: Paged<SubmissionCard>,
    onSubmissionClick: (SubmissionCard) -> Unit,
    modifier: Modifier = Modifier,
    onLoadMore: (() -> Unit)? = null,
    loadingMore: Boolean = false,
    pageError: AppError? = null,
    showTitles: Boolean = false,
    header: (@Composable () -> Unit)? = null,
) {
    val gridState = rememberLazyStaggeredGridState()
    val distinctItems = page.items.distinctBy { it.id }
    val hasMore = page.nextUrl != null && onLoadMore != null
    val loadMore = onLoadMore ?: {}
    val overscrollState = rememberLoadMoreOverscrollState()
    val overscrollConnection = rememberLoadMoreOverscrollConnection(
        state = overscrollState,
        scrollState = gridState,
        loadMoreEnabled = hasMore && !loadingMore,
        loadKey = page.nextUrl,
        onLoadMore = loadMore,
    )
    LoadMoreOverscrollEffect(overscrollState, loadingMore, pageError, page.nextUrl)
    Box(modifier.fillMaxSize()) {
        LazyVerticalStaggeredGrid(
            columns = StaggeredGridCells.Fixed(2),
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer { translationY = -overscrollState.offsetPx }
                .nestedScroll(overscrollConnection),
            state = gridState,
            contentPadding = pageListPadding(StaggeredFeedPadding),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalItemSpacing = 8.dp,
            overscrollEffect = null,
        ) {
            if (header != null) item(span = StaggeredGridItemSpan.FullLine) { header() }
            items(distinctItems, key = { it.id }) { submission ->
                var aspect by remember(submission.thumbnailUrl, submission.thumbnailAspectRatio) {
                    mutableStateOf(submission.thumbnailAspectRatio ?: 1f)
                }
                Card(
                    onClick = { onSubmissionClick(submission) },
                    modifier = Modifier.animateItem(),
                    shape = MaterialTheme.shapes.medium,
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
                ) {
                    Box {
                        if (submission.thumbnailUrl.isBlank()) {
                            Box(
                                Modifier.fillMaxWidth().aspectRatio(aspect),
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(
                                    Icons.Filled.Collections,
                                    contentDescription = submission.title.takeIf { !showTitles },
                                )
                            }
                        } else AsyncImage(
                            model = submission.thumbnailUrl,
                            contentDescription = if (showTitles) submission.author.ifBlank { null }
                            else listOf(submission.title, submission.author).filter(String::isNotBlank).joinToString(", "),
                            modifier = Modifier.fillMaxWidth().aspectRatio(aspect),
                            contentScale = ContentScale.Fit,
                            onSuccess = { state ->
                                val drawable = state.result.drawable
                                if (drawable.intrinsicWidth > 0 && drawable.intrinsicHeight > 0) {
                                    aspect = (drawable.intrinsicWidth.toFloat() / drawable.intrinsicHeight)
                                        .coerceIn(0.1f, 10f)
                                }
                            },
                        )
                        if (LocalShowRatingBadges.current) {
                            RatingBadge(submission.rating, Modifier.align(Alignment.TopEnd).padding(8.dp))
                        }
                    }
                    if (showTitles && submission.title.isNotBlank()) {
                        Text(
                            submission.title,
                            Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
                            style = MaterialTheme.typography.labelSmall,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
        }
        if (hasMore) {
            LoadMoreOverscrollIndicator(overscrollState, loadingMore)
        }
    }
}

@Composable
fun SubmissionGridCard(
    submission: SubmissionCard,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    showTitles: Boolean = true,
) {
    Card(
        onClick = onClick,
        modifier = modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerLowest,
        ),
    ) {
        Box {
            if (submission.thumbnailUrl.isNotBlank()) {
                AsyncImage(
                    model = submission.thumbnailUrl,
                    contentDescription = submission.title.takeUnless { showTitles },
                    modifier = Modifier
                        .fillMaxWidth()
                        .aspectRatio(1.333f),
                    contentScale = ContentScale.Crop,
                )
            } else {
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .aspectRatio(1.333f),
                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Text(
                            text = submission.kind.name.lowercase()
                                .replaceFirstChar { it.uppercase() },
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
            if (LocalShowRatingBadges.current) {
                RatingBadge(
                    rating = submission.rating,
                    modifier = Modifier.align(Alignment.TopEnd).padding(8.dp),
                )
            }
        }
        if (showTitles || submission.author.isNotBlank()) Column(
            modifier = Modifier
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            if (showTitles) Text(
                text = submission.title,
                style = MaterialTheme.typography.titleMedium,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            if (submission.author.isNotBlank()) {
                Text(
                    text = submission.author,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@Composable
fun RatingBadge(rating: ContentRating, modifier: Modifier = Modifier) {
    val (container, content) = when (rating) {
        ContentRating.GENERAL -> MaterialTheme.colorScheme.tertiaryContainer to
            MaterialTheme.colorScheme.onTertiaryContainer
        ContentRating.MATURE -> MaterialTheme.colorScheme.secondaryContainer to
            MaterialTheme.colorScheme.onSecondaryContainer
        ContentRating.ADULT -> MaterialTheme.colorScheme.errorContainer to
            MaterialTheme.colorScheme.onErrorContainer
    }
    Surface(
        modifier = modifier,
        shape = MaterialTheme.shapes.small,
        color = container,
        contentColor = content,
    ) {
        Text(
            text = when (rating) {
                ContentRating.GENERAL -> "G"
                ContentRating.MATURE -> "M"
                ContentRating.ADULT -> "A"
            },
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
            style = MaterialTheme.typography.labelMedium,
        )
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun LoadingPane(modifier: Modifier = Modifier) {
    Box(modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        LoadingIndicator()
    }
}

@Composable
fun EmptyPane(
    message: String,
    modifier: Modifier = Modifier,
    alignment: Alignment = Alignment.Center,
) {
    Box(modifier.fillMaxSize().padding(24.dp), contentAlignment = alignment) {
        Text(
            text = message,
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun ErrorPane(
    error: AppError,
    onRetry: () -> Unit,
    onLogin: () -> Unit,
    onVerify: (String) -> Unit,
    onOpenWeb: (String) -> Unit,
    modifier: Modifier = Modifier,
    showOpenWebAction: Boolean = true,
) {
    val context = LocalContext.current
    val siteIssue = when (error) {
        AppError.Offline -> SiteAccessIssue.OFFLINE
        AppError.RateLimited -> SiteAccessIssue.RATE_LIMITED
        is AppError.Network -> SiteAccessIssue.NETWORK
        else -> null
    }
    val title = when (error) {
        AppError.Offline -> stringResource(R.string.offline_title)
        AppError.SessionExpired -> stringResource(R.string.session_expired_title)
        AppError.SubmissionMembersOnly -> stringResource(R.string.submission_members_only_title)
        AppError.RateLimited -> stringResource(R.string.rate_limited_title)
        is AppError.ChallengeRequired -> stringResource(R.string.challenge_title)
        is AppError.ParserChanged -> stringResource(R.string.parser_error_title)
        is AppError.Network -> stringResource(R.string.network_error_title)
        is AppError.Unknown -> stringResource(R.string.retry_later)
    }
    val message = when (error) {
        AppError.Offline -> stringResource(R.string.offline_message)
        AppError.SessionExpired -> stringResource(R.string.session_expired_message)
        AppError.SubmissionMembersOnly -> stringResource(R.string.submission_members_only_message)
        AppError.RateLimited -> stringResource(R.string.rate_limited_message)
        is AppError.ChallengeRequired -> stringResource(R.string.challenge_message)
        is AppError.ParserChanged -> stringResource(R.string.parser_error_message)
        is AppError.Network -> stringResource(R.string.network_error_message)
        is AppError.Unknown -> stringResource(R.string.network_error_message)
    }
    val (containerColor, contentColor) = when (error) {
        AppError.Offline -> MaterialTheme.colorScheme.errorContainer to
            MaterialTheme.colorScheme.onErrorContainer
        AppError.SessionExpired, AppError.SubmissionMembersOnly -> MaterialTheme.colorScheme.primaryContainer to
            MaterialTheme.colorScheme.onPrimaryContainer
        is AppError.ChallengeRequired -> MaterialTheme.colorScheme.primaryContainer to
            MaterialTheme.colorScheme.onPrimaryContainer
        is AppError.ParserChanged -> MaterialTheme.colorScheme.secondaryContainer to
            MaterialTheme.colorScheme.onSecondaryContainer
        is AppError.Network, AppError.RateLimited -> MaterialTheme.colorScheme.secondaryContainer to
            MaterialTheme.colorScheme.onSecondaryContainer
        is AppError.Unknown -> MaterialTheme.colorScheme.errorContainer to
            MaterialTheme.colorScheme.onErrorContainer
    }
    Card(
        modifier = modifier
            .fillMaxWidth()
            .padding(20.dp),
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerLowest,
            contentColor = MaterialTheme.colorScheme.onSurface,
        ),
    ) {
        Column(
            modifier = Modifier.padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Surface(
                shape = CircleShape,
                color = containerColor,
                contentColor = contentColor,
            ) {
                Icon(
                    imageVector = when (error) {
                        AppError.Offline -> Icons.Filled.WifiOff
                        is AppError.ChallengeRequired -> Icons.Filled.Security
                        AppError.SubmissionMembersOnly -> Icons.Filled.AccountCircle
                        else -> Icons.Filled.OpenInBrowser
                    },
                    contentDescription = null,
                    modifier = Modifier.padding(10.dp),
                )
            }
            Text(title, style = MaterialTheme.typography.titleLarge)
            Text(
                text = message,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                when (error) {
                    AppError.SessionExpired, AppError.SubmissionMembersOnly -> Button(onClick = onLogin, shapes = ButtonDefaults.shapes()) {
                        Text(stringResource(R.string.action_login))
                    }
                    is AppError.ChallengeRequired -> {
                        Button(onClick = { onVerify(error.url) }, shapes = ButtonDefaults.shapes()) {
                            Text(stringResource(R.string.action_verify))
                        }
                        if (showOpenWebAction) OutlinedButton(onClick = { onOpenWeb(error.url) }, shapes = ButtonDefaults.shapes()) {
                            Text(stringResource(R.string.action_open_web))
                        }
                    }
                    else -> if (error is AppError.ParserChanged && showOpenWebAction) {
                        OutlinedButton(onClick = { onOpenWeb(error.url) }, shapes = ButtonDefaults.shapes()) {
                            Text(stringResource(R.string.action_open_web))
                        }
                    } else {
                        Button(onClick = onRetry, shapes = ButtonDefaults.shapes()) {
                            Icon(Icons.Filled.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text(stringResource(R.string.action_retry))
                        }
                    }
                }
                if (siteIssue != null) {
                    OutlinedButton(
                        onClick = { context.startActivity(SettingsActivity.siteStatusIntent(context, siteIssue)) },
                        shapes = ButtonDefaults.shapes(),
                    ) {
                        Text(stringResource(R.string.action_check_site_status))
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun LoginPrompt(
    onLogin: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Card(
        modifier = modifier
            .fillMaxWidth()
            .padding(20.dp),
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerLowest,
            contentColor = MaterialTheme.colorScheme.onSurface,
        ),
    ) {
        Column(
            modifier = Modifier.padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Surface(
                shape = CircleShape,
                color = MaterialTheme.colorScheme.secondaryContainer,
                contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
            ) {
                Icon(
                    Icons.Filled.Security,
                    contentDescription = null,
                    modifier = Modifier.padding(10.dp),
                )
            }
            Text(stringResource(R.string.login_required_title), style = MaterialTheme.typography.titleLarge)
            Text(
                stringResource(R.string.login_required_message),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Button(onClick = onLogin, shapes = ButtonDefaults.shapes()) {
                Text(stringResource(R.string.action_login))
            }
        }
    }
}

@Composable
fun RichHtmlText(html: String, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    var text by remember(html) { mutableStateOf("") }
    LaunchedEffect(html) {
        text = Html.fromHtml(html, Html.FROM_HTML_MODE_COMPACT).toString().trim()
    }
    if (text.isNotBlank()) {
        Text(
            text = text,
            modifier = modifier,
            style = MaterialTheme.typography.bodyLarge,
        )
    }
}
