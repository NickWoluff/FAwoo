package com.nickwoluff.fawoo.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.Scaffold
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import com.nickwoluff.fawoo.ui.components.FawTopAppBar
import com.nickwoluff.fawoo.ui.components.SiteNewsCard
import com.nickwoluff.fawoo.data.model.SiteNews
import androidx.compose.animation.core.MutableTransitionState
import androidx.compose.runtime.remember
import com.nickwoluff.fawoo.ui.components.Nickname
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.Tab
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.material3.pulltorefresh.PullToRefreshDefaults
import androidx.compose.material3.pulltorefresh.rememberPullToRefreshState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Modifier
import androidx.compose.ui.Alignment
import androidx.compose.ui.BiasAlignment
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.nickwoluff.fawoo.R
import com.nickwoluff.fawoo.ui.components.FilledActionIconButton
import com.nickwoluff.fawoo.ui.components.LoadMoreOverscrollEffect
import com.nickwoluff.fawoo.ui.components.LoadMoreOverscrollIndicator
import com.nickwoluff.fawoo.data.model.FeedUiState
import com.nickwoluff.fawoo.data.model.LoadState
import com.nickwoluff.fawoo.data.model.SearchQuery
import com.nickwoluff.fawoo.data.model.SessionState
import com.nickwoluff.fawoo.data.model.SubmissionCard
import com.nickwoluff.fawoo.data.model.WatchListUiState
import com.nickwoluff.fawoo.data.model.WatchTab
import com.nickwoluff.fawoo.ui.components.EmptyPane
import com.nickwoluff.fawoo.ui.components.ErrorPane
import com.nickwoluff.fawoo.ui.components.LoadingPane
import com.nickwoluff.fawoo.ui.components.LoginPrompt
import com.nickwoluff.fawoo.ui.components.OptionsAction
import com.nickwoluff.fawoo.ui.components.rememberLoadMoreOverscrollConnection
import com.nickwoluff.fawoo.ui.components.rememberLoadMoreOverscrollState
import com.nickwoluff.fawoo.ui.components.SubmissionMasonry
import com.nickwoluff.fawoo.ui.components.UserAvatar
import com.nickwoluff.fawoo.ui.components.pageListPadding
import com.nickwoluff.fawoo.ui.components.pageWindowInsets
import com.nickwoluff.fawoo.data.model.WatchUser
import androidx.compose.runtime.produceState

@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun HomeScreen(
    state: FeedUiState,
    onLoad: (Boolean) -> Unit,
    onLoadMore: () -> Unit,
    onOpenMenu: () -> Unit,
    onOptions: () -> Unit = {},
    onLogin: () -> Unit,
    onVerify: (String) -> Unit,
    onOpenWeb: (String) -> Unit,
    onSubmission: (SubmissionCard) -> Unit,
    showTitles: Boolean = false,
    news: SiteNews? = null,
    onOpenNews: (SiteNews) -> Unit = {},
    onDismissNews: (SiteNews) -> Unit = {},
) {
    LaunchedEffect(Unit) { onLoad(false) }
    val refreshState = rememberPullToRefreshState()
    val newsVisibility = remember { MutableTransitionState(news != null) }
    val showNewsHeader = news != null || newsVisibility.currentState
    Scaffold(
        contentWindowInsets = pageWindowInsets(),
        topBar = {
            FawTopAppBar(
                title = { Text(stringResource(R.string.nav_home)) },
                actions = { OptionsAction(onOptions) },
                navigationIcon = {
                    FilledActionIconButton(onClick = onOpenMenu) {
                        Icon(Icons.Filled.Menu, contentDescription = stringResource(R.string.action_open_menu))
                    }
                },
            )
        },
    ) { padding ->
        val modifier = Modifier.padding(padding)
        when (val load = state.loadState) {
            LoadState.Idle, LoadState.Loading -> LoadingPane(modifier)
            is LoadState.Failed -> ErrorPane(
                error = load.error,
                onRetry = { onLoad(true) },
                onLogin = onLogin,
                onVerify = onVerify,
                onOpenWeb = onOpenWeb,
                modifier = modifier,
            )
            is LoadState.Ready -> PullToRefreshBox(
                isRefreshing = state.refreshing,
                onRefresh = { onLoad(true) },
                modifier = modifier.fillMaxSize(),
                state = refreshState,
                indicator = {
                    PullToRefreshDefaults.LoadingIndicator(
                        state = refreshState,
                        isRefreshing = state.refreshing,
                        modifier = Modifier.align(Alignment.TopCenter),
                    )
                },
            ) {
                val images = load.value.items.filter { it.thumbnailUrl.isNotBlank() }
                val empty = images.isEmpty() && load.value.nextUrl == null
                if (empty && !showNewsHeader) {
                    EmptyPane(stringResource(R.string.empty_feed))
                } else {
                    SubmissionMasonry(
                        page = load.value.copy(items = images),
                        onSubmissionClick = onSubmission,
                        onLoadMore = onLoadMore,
                        loadingMore = state.loadingMore,
                        pageError = state.pageError,
                        showTitles = showTitles,
                        header = if (showNewsHeader) {
                            {
                                SiteNewsCard(news, onOpenNews, onDismissNews, newsVisibility)
                                if (empty) EmptyPane(stringResource(R.string.empty_feed))
                            }
                        } else null,
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun WatchScreen(
    state: FeedUiState,
    session: SessionState,
    onLoad: (Boolean) -> Unit,
    onLoadMore: () -> Unit,
    onOpenMenu: () -> Unit,
    onOptions: () -> Unit = {},
    onLogin: () -> Unit,
    onVerify: (String) -> Unit,
    onOpenWeb: (String) -> Unit,
    onSubmission: (SubmissionCard) -> Unit,
    showTitles: Boolean = true,
    selectedTab: WatchTab = WatchTab.ACTIVITY,
    onSelectTab: (WatchTab) -> Unit = {},
    watchList: WatchListUiState = WatchListUiState(),
    onLoadWatchList: (Boolean) -> Unit = {},
    onLoadMoreWatchList: () -> Unit = {},
    onProfile: (String) -> Unit = {},
    loadAvatar: (suspend (WatchUser) -> String)? = null,
) {
    LaunchedEffect(session, selectedTab) {
        if (selectedTab == WatchTab.ACTIVITY) onLoad(false) else onLoadWatchList(false)
    }
    Scaffold(
        contentWindowInsets = pageWindowInsets(),
        topBar = {
        FawTopAppBar(
                title = { Text(stringResource(R.string.nav_watch)) },
                actions = { OptionsAction(onOptions) },
                navigationIcon = {
                    FilledActionIconButton(onClick = onOpenMenu) {
                        Icon(Icons.Filled.Menu, contentDescription = stringResource(R.string.action_open_menu))
                    }
                },
            )
        },
    ) { padding ->
        if (session is SessionState.LoggedOut) {
            LoginPrompt(onLogin = onLogin, modifier = Modifier.padding(padding))
        } else {
            Column(Modifier.padding(padding)) {
                PrimaryTabRow(selectedTabIndex = selectedTab.ordinal) {
                    WatchTab.entries.forEach { tab ->
                        Tab(
                            selected = selectedTab == tab,
                            onClick = { onSelectTab(tab) },
                            text = {
                                Text(stringResource(if (tab == WatchTab.ACTIVITY) R.string.watch_activity else R.string.watch_list))
                            },
                        )
                    }
                }
                if (selectedTab == WatchTab.ACTIVITY) {
                    FeedBody(
                        state = state,
                        modifier = Modifier.weight(1f),
                        onRetry = { onLoad(true) },
                        onLogin = onLogin,
                        onVerify = onVerify,
                        onOpenWeb = onOpenWeb,
                        onSubmission = onSubmission,
                        onLoadMore = onLoadMore,
                        showTitles = showTitles,
                    )
                } else {
                    WatchListBody(
                        watchList, onLoadWatchList, onLoadMoreWatchList, onProfile,
                        onLogin, onVerify, onOpenWeb,
                        loadAvatar,
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun WatchListBody(
    state: WatchListUiState,
    onRetry: (Boolean) -> Unit,
    onLoadMore: () -> Unit,
    onProfile: (String) -> Unit,
    onLogin: () -> Unit,
    onVerify: (String) -> Unit,
    onOpenWeb: (String) -> Unit,
    loadAvatar: (suspend (WatchUser) -> String)?,
) {
    when (val load = state.loadState) {
        LoadState.Idle, LoadState.Loading -> LoadingPane(Modifier.fillMaxSize())
        is LoadState.Failed -> ErrorPane(
            load.error, { onRetry(true) }, onLogin, onVerify, onOpenWeb, Modifier.fillMaxSize(),
        )
        is LoadState.Ready -> if (load.value.items.isEmpty()) {
            EmptyPane(stringResource(R.string.empty_feed), Modifier.fillMaxSize())
        } else {
            val listState = rememberLazyListState()
            val hasMore = load.value.nextUrl != null
            val overscrollState = rememberLoadMoreOverscrollState()
            val overscrollConnection = rememberLoadMoreOverscrollConnection(
                state = overscrollState,
                scrollState = listState,
                loadMoreEnabled = hasMore && !state.loadingMore,
                loadKey = load.value.nextUrl,
                onLoadMore = onLoadMore,
            )
            LoadMoreOverscrollEffect(
                state = overscrollState,
                loadingMore = state.loadingMore,
                pageError = state.pageError,
                loadKey = load.value.nextUrl,
            )
            Box(Modifier.fillMaxSize()) {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxSize()
                        .graphicsLayer { translationY = -overscrollState.offsetPx }
                        .nestedScroll(overscrollConnection),
                    state = listState,
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    contentPadding = pageListPadding(12.dp),
                    overscrollEffect = null,
                ) {
                    items(load.value.items, key = { it.username }) { user ->
                        Card(
                            modifier = Modifier.fillMaxWidth(),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
                            onClick = { onProfile(user.username) },
                        ) {
                            ListItem(
                                leadingContent = if (loadAvatar != null) {
                                    {
                                        val avatar = produceState("", user) { value = loadAvatar(user) }
                                        UserAvatar(avatar.value, 44.dp)
                                    }
                                } else null,
                                supportingContent = { Text("@${user.username}") },
                                colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                            ) { Nickname(user.displayName, user.hasFaPlus) }
                        }
                    }
                }
                if (hasMore) {
                    LoadMoreOverscrollIndicator(overscrollState, state.loadingMore)
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BrowseScreen(
    state: FeedUiState,
    onSearch: (SearchQuery) -> Unit,
    onLoadMore: () -> Unit,
    onOpenMenu: () -> Unit,
    onOptions: () -> Unit = {},
    onLogin: () -> Unit,
    onVerify: (String) -> Unit,
    onOpenWeb: (String) -> Unit,
    onSubmission: (SubmissionCard) -> Unit,
    showTitles: Boolean = true,
) {
    val textFieldState = rememberTextFieldState()
    val keyboard = LocalSoftwareKeyboardController.current
    val focusManager = LocalFocusManager.current
    val submit = {
        onSearch(SearchQuery(textFieldState.text.toString().trim()))
        keyboard?.hide()
        focusManager.clearFocus()
    }

    Scaffold(
        contentWindowInsets = pageWindowInsets(),
        topBar = {
        FawTopAppBar(
                title = { Text(stringResource(R.string.nav_browse)) },
                actions = { OptionsAction(onOptions) },
                navigationIcon = {
                    FilledActionIconButton(onClick = onOpenMenu) {
                        Icon(Icons.Filled.Menu, contentDescription = stringResource(R.string.action_open_menu))
                    }
                },
            )
        },
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .consumeWindowInsets(padding)
                .imePadding(),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            TextField(
                state = textFieldState,
                lineLimits = TextFieldLineLimits.SingleLine,
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                onKeyboardAction = { submit() },
                placeholder = { Text(stringResource(R.string.search_hint)) },
                leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                trailingIcon = {
                    Box(Modifier.padding(end = 4.dp)) {
                        FilledActionIconButton(onClick = submit) {
                            Icon(Icons.Filled.Search, contentDescription = stringResource(R.string.nav_browse))
                        }
                    }
                },
                shape = MaterialTheme.shapes.extraLarge,
                colors = TextFieldDefaults.colors(
                    focusedIndicatorColor = Color.Transparent,
                    unfocusedIndicatorColor = Color.Transparent,
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp),
            )

            when (val load = state.loadState) {
                LoadState.Idle -> EmptyPane(
                    stringResource(R.string.search_empty),
                    alignment = BiasAlignment(horizontalBias = 0f, verticalBias = -0.2f),
                )
                LoadState.Loading -> LoadingPane()
                is LoadState.Failed -> ErrorPane(
                    error = load.error,
                    onRetry = submit,
                    onLogin = onLogin,
                    onVerify = onVerify,
                    onOpenWeb = onOpenWeb,
                )
                is LoadState.Ready -> if (load.value.items.isEmpty() && load.value.nextUrl == null) {
                    EmptyPane(stringResource(R.string.empty_results))
                } else {
                    SubmissionMasonry(
                        page = load.value,
                        onSubmissionClick = onSubmission,
                        onLoadMore = onLoadMore,
                        loadingMore = state.loadingMore,
                        pageError = state.pageError,
                        showTitles = showTitles,
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FavoritesScreen(
    state: FeedUiState,
    session: SessionState,
    onLoad: (Boolean) -> Unit,
    onLoadMore: () -> Unit,
    onOpenMenu: () -> Unit,
    onOptions: () -> Unit,
    onLogin: () -> Unit,
    onVerify: (String) -> Unit,
    onOpenWeb: (String) -> Unit,
    onSubmission: (SubmissionCard) -> Unit,
    showTitles: Boolean = true,
) {
    LaunchedEffect(session) { if (session is SessionState.LoggedIn) onLoad(false) }
    Scaffold(contentWindowInsets = pageWindowInsets(), topBar = {
        FawTopAppBar(
            title = { Text(stringResource(R.string.favorites_tab)) },
            actions = { OptionsAction(onOptions) },
            navigationIcon = {
                FilledActionIconButton(onClick = onOpenMenu) {
                    Icon(Icons.Filled.Menu, contentDescription = stringResource(R.string.action_open_menu))
                }
            },
        )
    }) { padding ->
        if (session is SessionState.LoggedOut) {
            LoginPrompt(onLogin, Modifier.padding(padding))
        } else {
            FeedBody(
                state = state,
                modifier = Modifier.padding(padding),
                onRetry = { onLoad(true) },
                onLogin = onLogin,
                onVerify = onVerify,
                onOpenWeb = onOpenWeb,
                onSubmission = onSubmission,
                onLoadMore = onLoadMore,
                showTitles = showTitles,
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun FeedBody(
    state: FeedUiState,
    modifier: Modifier = Modifier,
    onRetry: () -> Unit,
    onLogin: () -> Unit,
    onVerify: (String) -> Unit,
    onOpenWeb: (String) -> Unit,
    onSubmission: (SubmissionCard) -> Unit,
    showTitles: Boolean,
    onLoadMore: () -> Unit,
) {
    val refreshState = rememberPullToRefreshState()
    when (val load = state.loadState) {
        LoadState.Idle, LoadState.Loading -> LoadingPane(modifier)
        is LoadState.Failed -> ErrorPane(
            error = load.error,
            onRetry = onRetry,
            onLogin = onLogin,
            onVerify = onVerify,
            onOpenWeb = onOpenWeb,
            modifier = modifier,
        )
        is LoadState.Ready -> if (load.value.items.isEmpty() && load.value.nextUrl == null) {
            EmptyPane(
                message = stringResource(R.string.empty_feed),
                modifier = modifier,
            )
        } else {
            PullToRefreshBox(
                isRefreshing = state.refreshing,
                onRefresh = onRetry,
                modifier = modifier.fillMaxSize(),
                state = refreshState,
                indicator = {
                    PullToRefreshDefaults.LoadingIndicator(
                        state = refreshState,
                        isRefreshing = state.refreshing,
                        modifier = Modifier.align(Alignment.TopCenter),
                    )
                },
            ) {
            SubmissionMasonry(
                    page = load.value,
                    onSubmissionClick = onSubmission,
                    onLoadMore = onLoadMore,
                    loadingMore = state.loadingMore,
                    pageError = state.pageError,
                    showTitles = showTitles,
                )
            }
        }
    }
}
