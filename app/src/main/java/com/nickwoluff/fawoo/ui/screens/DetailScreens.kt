package com.nickwoluff.fawoo.ui.screens

import android.content.Intent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Comment
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Collections
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material3.AssistChip
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.ui.draw.clip
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.StarBorder
import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.height
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material.icons.filled.OpenInBrowser
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.SheetValue
import androidx.compose.material3.rememberBottomSheetState
import androidx.compose.material3.OutlinedButton
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import com.nickwoluff.fawoo.ui.components.FawTopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.hideFromAccessibility
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch
import coil.compose.AsyncImage
import coil.compose.SubcomposeAsyncImage
import coil.compose.SubcomposeAsyncImageContent
import com.nickwoluff.fawoo.R
import com.nickwoluff.fawoo.ui.components.FilledActionIconButton
import com.nickwoluff.fawoo.ui.components.SplitDialogActions
import com.nickwoluff.fawoo.data.model.CommentItem
import com.nickwoluff.fawoo.data.model.DetailUiState
import com.nickwoluff.fawoo.data.model.JournalUiState
import com.nickwoluff.fawoo.data.model.LoadState
import com.nickwoluff.fawoo.data.model.SubmissionDetail
import com.nickwoluff.fawoo.data.model.SubmissionCard
import com.nickwoluff.fawoo.data.model.SubmissionKind
import com.nickwoluff.fawoo.ui.components.SubmissionGridCard
import com.nickwoluff.fawoo.ui.components.SubmissionImageViewer
import com.nickwoluff.fawoo.ui.components.SubmissionPreviewImage
import com.nickwoluff.fawoo.ui.components.previewSourceBounds
import com.nickwoluff.fawoo.ui.components.AccountNames
import com.nickwoluff.fawoo.ui.components.Nickname
import com.nickwoluff.fawoo.ui.components.UserAvatar
import com.nickwoluff.fawoo.ui.components.ErrorPane
import com.nickwoluff.fawoo.ui.components.LoadingPane
import com.nickwoluff.fawoo.ui.components.RatingBadge
import com.nickwoluff.fawoo.ui.components.RichHtmlText
import com.nickwoluff.fawoo.ui.components.pageListPadding
import com.nickwoluff.fawoo.ui.components.pageWindowInsets

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun SubmissionImage(
    url: String,
    title: String,
    hidden: Boolean,
    onPreview: (SubmissionPreviewImage) -> Unit,
) {
    var attempt by remember(url) { mutableIntStateOf(0) }
    val motion = MaterialTheme.motionScheme.defaultSpatialSpec<androidx.compose.ui.unit.IntSize>()
    Box(Modifier.fillMaxWidth().animateContentSize(motion)) {
        key(attempt) {
            SubcomposeAsyncImage(
                model = url,
                contentDescription = null,
                modifier = Modifier.fillMaxWidth().heightIn(max = 720.dp),
                contentScale = ContentScale.Fit,
                loading = {
                    Box(Modifier.fillMaxWidth().height(72.dp), contentAlignment = Alignment.Center) {
                        LoadingIndicator()
                    }
                },
                success = {
                    var coordinates by remember { mutableStateOf<LayoutCoordinates?>(null) }
                    val loadedPainter = painter
                    val currentSource = {
                        coordinates?.takeIf { it.isAttached }?.let { layout ->
                            previewSourceBounds(
                                loadedPainter.intrinsicSize,
                                Size(layout.size.width.toFloat(), layout.size.height.toFloat()),
                                layout.localToRoot(Offset.Zero),
                                layout.boundsInRoot(),
                            )
                        }
                    }
                    SubcomposeAsyncImageContent(
                        modifier = Modifier.onGloballyPositioned { coordinates = it }
                            .alpha(if (hidden) 0f else 1f)
                            .clickable(
                                enabled = !hidden,
                                role = Role.Button,
                                onClickLabel = stringResource(R.string.action_view_full_image),
                            ) {
                                val initialSource = currentSource() ?: return@clickable
                                onPreview(SubmissionPreviewImage(url, title, loadedPainter, initialSource, currentSource))
                            },
                        contentDescription = if (hidden) null else title,
                    )
                },
                error = {
                    Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                        TextButton(onClick = { attempt++ }, shapes = ButtonDefaults.shapes()) {
                            Text(stringResource(R.string.retry_image))
                        }
                    }
                },
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun SubmissionScreen(
    id: String,
    state: DetailUiState,
    onLoad: (String, Boolean) -> Unit,
    onBack: () -> Unit,
    onFavorite: () -> Unit,
    onFavoriteWeb: (String) -> Unit,
    onDownload: (String, String) -> Unit,
    onPostComment: (String) -> Unit,
    onAuthor: (String) -> Unit,
    onAuthorGallery: (String) -> Unit,
    onFaLink: (String) -> Unit,
    onRelatedSubmission: (SubmissionCard) -> Unit,
    showTitles: Boolean,
    signedIn: Boolean,
    onLogin: () -> Unit,
    onVerify: (String) -> Unit,
    onOpenWeb: (String) -> Unit,
) {
    LaunchedEffect(id) { onLoad(id, false) }
    val context = LocalContext.current
    val pageUrl = "https://www.furaffinity.net/view/$id/"
    var showComments by rememberSaveable { mutableStateOf(false) }
    var preview by remember(id) { mutableStateOf<SubmissionPreviewImage?>(null) }
    var pageCoordinates by remember { mutableStateOf<LayoutCoordinates?>(null) }
    Box(Modifier.fillMaxSize().onGloballyPositioned { pageCoordinates = it }) {
        Scaffold(
            modifier = if (preview != null) Modifier.semantics { hideFromAccessibility() } else Modifier,
            contentWindowInsets = pageWindowInsets(),
            topBar = {
                FawTopAppBar(
                    title = { Text(stringResource(R.string.submission_title)) },
                    actions = {
                        FilledActionIconButton(onClick = { onOpenWeb(pageUrl) }) {
                            Icon(Icons.Filled.OpenInBrowser, contentDescription = stringResource(R.string.action_open_web))
                        }
                    },
                    navigationIcon = {
                        FilledActionIconButton(onClick = onBack) {
                            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.back))
                        }
                    },
                )
            },
        ) { padding ->
            when (val load = state.loadState) {
                LoadState.Idle, LoadState.Loading -> LoadingPane(Modifier.padding(padding))
                is LoadState.Failed -> ErrorPane(
                    error = load.error,
                    onRetry = { onLoad(id, true) },
                    onLogin = onLogin,
                    onVerify = onVerify,
                    onOpenWeb = onOpenWeb,
                    modifier = Modifier.padding(padding),
                    showOpenWebAction = false,
                )
                is LoadState.Ready -> {
                    val detail = load.value
                    val author = android.net.Uri.parse(detail.authorUrl).pathSegments
                        .takeIf { it.firstOrNull() == "user" }?.getOrNull(1)
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(padding)
                            .consumeWindowInsets(padding),
                        contentPadding = pageListPadding(bottom = 32.dp),
                        userScrollEnabled = preview == null,
                    ) {
                        item {
                            when {
                                detail.kind == SubmissionKind.IMAGE && detail.mediaUrl.isNotBlank() -> {
                                    SubmissionImage(detail.mediaUrl, detail.title, hidden = preview != null) { preview = it }
                                }
                                detail.kind == SubmissionKind.TEXT && detail.mediaHtml.isNotBlank() -> {
                                    RichHtmlText(detail.mediaHtml, Modifier.padding(16.dp))
                                }
                                else -> {
                                    Text(
                                        text = stringResource(R.string.content_not_supported),
                                        modifier = Modifier.padding(16.dp),
                                        style = MaterialTheme.typography.bodyMedium,
                                    )
                                }
                            }
                        }
                        item {
                            Column(
                                modifier = Modifier.padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                Text(detail.title, style = MaterialTheme.typography.headlineSmall)
                                if (detail.author.isNotBlank() || detail.authorUsername.isNotBlank()) {
                                    val attribution: @Composable () -> Unit = {
                                        Row(
                                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                        ) {
                                            UserAvatar(detail.avatarUrl, size = 36.dp)
                                            AccountNames(
                                                detail.authorUsername, detail.author, compact = true,
                                                hasFaPlus = detail.authorHasFaPlus,
                                            )
                                        }
                                    }
                                    if (author != null) {
                                        OutlinedButton(onClick = { onAuthor(author) }, shapes = ButtonDefaults.shapes()) { attribution() }
                                    } else {
                                        attribution()
                                    }
                                }
                                if (detail.postedAt.isNotBlank()) {
                                    Text(
                                        text = detail.postedAt,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                                FlowRow(
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    RatingBadge(detail.rating, Modifier.align(Alignment.CenterVertically))
                                    val hasFavoriteAction = detail.favoriteUrl.isNotBlank() || detail.favoriteForm != null
                                    val favoriteClick = when {
                                        !signedIn -> onLogin
                                        hasFavoriteAction -> onFavorite
                                        else -> ({ onFavoriteWeb(pageUrl) })
                                    }
                                    FilledTonalButton(
                                        onClick = favoriteClick,
                                        shapes = ButtonDefaults.shapes(),
                                        enabled = !state.actionInProgress,
                                        colors = ButtonDefaults.filledTonalButtonColors(
                                            containerColor = if (detail.isFavorite) MaterialTheme.colorScheme.primary
                                                else MaterialTheme.colorScheme.surfaceContainerHighest,
                                            contentColor = if (detail.isFavorite) MaterialTheme.colorScheme.onPrimary
                                                else MaterialTheme.colorScheme.onSurface,
                                        ),
                                    ) {
                                        Icon(
                                            imageVector = if (detail.isFavorite) {
                                                Icons.Filled.Star
                                            } else {
                                                Icons.Filled.StarBorder
                                            },
                                            contentDescription = null,
                                            modifier = Modifier.size(18.dp),
                                        )
                                        Spacer(Modifier.width(8.dp))
                                        Text(
                                            stringResource(
                                                when {
                                                    detail.isFavorite -> R.string.action_unfavorite
                                                    signedIn && !hasFavoriteAction -> R.string.action_favorite_web
                                                    else -> R.string.action_favorite
                                                },
                                            ),
                                        )
                                    }
                                    if (detail.downloadUrl.isNotBlank()) OutlinedButton(
                                        onClick = { onDownload(detail.downloadUrl, detail.title) },
                                        shapes = ButtonDefaults.shapes(),
                                    ) {
                                        Icon(Icons.Filled.Download, contentDescription = null, modifier = Modifier.size(18.dp))
                                        Spacer(Modifier.width(8.dp))
                                        Text(stringResource(R.string.action_download))
                                    }
                                    OutlinedButton(
                                        shapes = ButtonDefaults.shapes(),
                                        onClick = {
                                            val share = Intent(Intent.ACTION_SEND).apply {
                                                type = "text/plain"
                                                putExtra(Intent.EXTRA_SUBJECT, detail.title)
                                                putExtra(
                                                    Intent.EXTRA_TEXT,
                                                    "https://www.furaffinity.net/view/${detail.id}/",
                                                )
                                            }
                                            context.startActivity(Intent.createChooser(share, null))
                                        },
                                    ) {
                                        Icon(Icons.Filled.Share, contentDescription = null, modifier = Modifier.size(18.dp))
                                        Spacer(Modifier.width(8.dp))
                                        Text(stringResource(R.string.action_share))
                                    }
                                }
                            }
                        }
                        if (detail.descriptionHtml.isNotBlank()) item {
                            Column(Modifier.padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                HorizontalDivider()
                                Text(stringResource(R.string.submission_description), style = MaterialTheme.typography.titleMedium)
                                RichHtmlText(detail.descriptionHtml)
                            }
                        }
                        item {
                            SubmissionInfo(detail)
                        }
                        if (detail.keywords.isNotEmpty()) item {
                            Column(Modifier.padding(horizontal = 16.dp)) {
                                Text(stringResource(R.string.submission_keywords), style = MaterialTheme.typography.titleMedium)
                                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    detail.keywords.forEach { keyword ->
                                        AssistChip(
                                            onClick = {
                                                val term = android.net.Uri.encode(keyword)
                                                onOpenWeb("https://www.furaffinity.net/search/?q=$term")
                                            },
                                            label = { Text(keyword) },
                                        )
                                    }
                                }
                            }
                        }
                        if (detail.folders.isNotEmpty() || author != null) item {
                            Column(Modifier.padding(16.dp)) {
                                Text(stringResource(R.string.submission_folders), style = MaterialTheme.typography.titleMedium)
                                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    if (author != null) {
                                        AssistChip(
                                            onClick = { onAuthorGallery(author) },
                                            label = { Text(stringResource(R.string.gallery_author)) },
                                            leadingIcon = { Icon(Icons.Filled.Collections, contentDescription = null) },
                                        )
                                    }
                                    detail.folders.forEach { folder ->
                                        AssistChip(
                                            onClick = { onFaLink(folder.url) },
                                            label = { Text(folder.name) },
                                            leadingIcon = { Icon(Icons.Filled.Folder, contentDescription = null) },
                                        )
                                    }
                                }
                            }
                        }
                        if (detail.related.isNotEmpty()) item {
                            Text(
                                stringResource(R.string.submission_related),
                                modifier = Modifier.padding(horizontal = 16.dp),
                                style = MaterialTheme.typography.titleMedium,
                            )
                            LazyRow(
                                contentPadding = PaddingValues(16.dp),
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                items(detail.related, key = { it.id }) { card ->
                                    SubmissionGridCard(
                                        submission = card,
                                        onClick = { onRelatedSubmission(card) },
                                        modifier = Modifier.width(160.dp),
                                        showTitles = showTitles,
                                    )
                                }
                            }
                        }
                        item {
                            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                HorizontalDivider()
                                Text(
                                    listOf(stringResource(R.string.comments), detail.commentCount)
                                        .filter(String::isNotBlank).joinToString(" "),
                                    style = MaterialTheme.typography.titleMedium,
                                )
                                if (detail.comments.isEmpty()) Text(stringResource(R.string.no_comments))
                            }
                        }
                        items(detail.comments, key = { it.id }) { comment ->
                            CommentCard(comment)
                        }
                        if (!signedIn || detail.commentAction.isNotBlank()) item {
                            OutlinedButton(
                                onClick = { if (signedIn) showComments = true else onLogin() },
                                shapes = ButtonDefaults.shapes(),
                                enabled = !state.actionInProgress,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(16.dp),
                            ) {
                                Icon(Icons.AutoMirrored.Filled.Comment, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(8.dp))
                                Text(stringResource(R.string.action_comment))
                            }
                        }
                    }
                    if (showComments && signedIn && detail.commentAction.isNotBlank()) {
                        CommentSheet(
                            onDismiss = { showComments = false },
                            onSubmit = {
                                onPostComment(it)
                                showComments = false
                            },
                        )
                    }
                }
            }
        }
        preview?.let { image ->
            val origin = pageCoordinates?.takeIf { it.isAttached }?.localToRoot(Offset.Zero) ?: Offset.Zero
            SubmissionImageViewer(image, origin, onClosed = { preview = null })
        }
    }
}

@Composable
private fun SubmissionInfo(detail: SubmissionDetail) {
    val stats = listOf(
        R.string.stat_views to detail.views,
        R.string.comments to detail.commentCount,
        R.string.favorites_tab to detail.favoriteCount,
    ).filter { it.second.isNotBlank() }
    if (stats.isEmpty() && detail.metadata.isEmpty()) return
    Column(
        modifier = Modifier.padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text(stringResource(R.string.submission_metadata), style = MaterialTheme.typography.titleMedium)
        if (stats.isNotEmpty()) {
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                stats.forEach { (label, value) ->
                    Column {
                        Text(value, style = MaterialTheme.typography.titleMedium)
                        Text(stringResource(label), style = MaterialTheme.typography.labelMedium)
                    }
                }
            }
        }
        if (detail.metadata.isNotEmpty()) {
            Card(
                shape = MaterialTheme.shapes.large,
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
            ) {
                detail.metadata.forEach { field ->
                    val label = when (field.label.lowercase()) {
                        "category" -> R.string.submission_category
                        "theme" -> R.string.submission_theme
                        "species" -> R.string.submission_species
                        "gender" -> R.string.submission_gender
                        "resolution" -> R.string.submission_resolution
                        "file size", "filesize" -> R.string.submission_size
                        else -> null
                    }
                    ListItem(
                        overlineContent = { Text(label?.let { stringResource(it) } ?: field.label) },
                        colors = ListItemDefaults.colors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
                    ) { Text(field.value) }
                }
            }
        }
    }
}

@Composable
private fun CommentCard(comment: CommentItem) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 6.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (comment.avatarUrl.isNotBlank()) {
                    AsyncImage(
                        model = comment.avatarUrl,
                        imageLoader = com.nickwoluff.fawoo.FawApplication.instance.cacheStorage.avatarLoader,
                        contentDescription = null,
                        modifier = Modifier.size(36.dp),
                        contentScale = ContentScale.Crop,
                    )
                    Spacer(Modifier.width(10.dp))
                }
                Column {
                    Nickname(comment.author, comment.authorHasFaPlus, MaterialTheme.typography.titleSmall)
                    if (comment.postedAt.isNotBlank()) {
                        Text(
                            comment.postedAt,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
            RichHtmlText(comment.bodyHtml)
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun CommentSheet(
    onDismiss: () -> Unit,
    onSubmit: (String) -> Unit,
) {
    val text = rememberTextFieldState()
    var closing by remember { mutableStateOf(false) }
    val sheetState = rememberBottomSheetState(
        initialValue = SheetValue.Hidden,
        enabledValues = setOf(SheetValue.Hidden, SheetValue.Expanded),
    )
    val scope = rememberCoroutineScope()
    fun close(afterHidden: () -> Unit) {
        if (closing) return
        closing = true
        scope.launch {
            try {
                sheetState.hide()
                if (!sheetState.isVisible) afterHidden()
            } finally {
                closing = false
            }
        }
    }
    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheetState) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(stringResource(R.string.action_comment), style = MaterialTheme.typography.titleLarge)
            TextField(
                state = text,
                modifier = Modifier.fillMaxWidth(),
                enabled = !closing,
                lineLimits = TextFieldLineLimits.MultiLine(minHeightInLines = 4, maxHeightInLines = 8),
                placeholder = { Text(stringResource(R.string.comment_hint)) },
                shape = TextFieldDefaults.roundedShape,
                colors = TextFieldDefaults.tonalColors(),
            )
            SplitDialogActions(
                start = {
                    TextButton(onClick = { close(onDismiss) }, enabled = !closing, shapes = ButtonDefaults.shapes()) {
                        Text(stringResource(R.string.action_cancel))
                    }
                },
                end = {
                    Button(
                        shapes = ButtonDefaults.shapes(),
                        onClick = {
                            val comment = text.text.toString()
                            close { onSubmit(comment) }
                        },
                        enabled = !closing && text.text.isNotBlank(),
                    ) {
                        Text(stringResource(R.string.action_comment))
                    }
                },
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun JournalScreen(
    id: String,
    state: JournalUiState,
    onLoad: (String, Boolean) -> Unit,
    onBack: () -> Unit,
    onLogin: () -> Unit,
    onVerify: (String) -> Unit,
    onOpenWeb: (String) -> Unit,
) {
    LaunchedEffect(id) { onLoad(id, false) }
    Scaffold(
        contentWindowInsets = pageWindowInsets(),
        topBar = {
            FawTopAppBar(
                title = { Text(stringResource(R.string.journals_tab)) },
                navigationIcon = {
                    FilledActionIconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.back))
                    }
                },
            )
        },
    ) { padding ->
        when (val load = state.loadState) {
            LoadState.Idle, LoadState.Loading -> LoadingPane(Modifier.padding(padding))
            is LoadState.Failed -> ErrorPane(
                error = load.error,
                onRetry = { onLoad(id, true) },
                onLogin = onLogin,
                onVerify = onVerify,
                onOpenWeb = onOpenWeb,
                modifier = Modifier.padding(padding),
            )
            is LoadState.Ready -> LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding),
                contentPadding = pageListPadding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                item {
                    Text(load.value.title, style = MaterialTheme.typography.headlineSmall)
                    Nickname(load.value.author, load.value.authorHasFaPlus, MaterialTheme.typography.bodySmall)
                    if (load.value.postedAt.isNotBlank()) Text(
                        load.value.postedAt, style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                item { RichHtmlText(load.value.bodyHtml) }
                items(load.value.comments, key = { it.id }) { CommentCard(it) }
            }
        }
    }
}
