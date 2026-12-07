package com.nickwoluff.fawoo.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.material3.SearchBar
import androidx.compose.material3.SearchBarDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.CenterAlignedTopAppBar
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.material3.rememberSearchBarState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.nickwoluff.fawoo.R
import com.nickwoluff.fawoo.ui.components.FilledActionIconButton
import com.nickwoluff.fawoo.data.model.FeedUiState
import com.nickwoluff.fawoo.data.model.LoadState
import com.nickwoluff.fawoo.data.model.SearchQuery
import com.nickwoluff.fawoo.data.model.SessionState
import com.nickwoluff.fawoo.data.model.SubmissionCard
import com.nickwoluff.fawoo.ui.components.EmptyPane
import com.nickwoluff.fawoo.ui.components.ErrorPane
import com.nickwoluff.fawoo.ui.components.LoadingPane
import com.nickwoluff.fawoo.ui.components.LoginPrompt
import com.nickwoluff.fawoo.ui.components.OptionsAction
import com.nickwoluff.fawoo.ui.components.SubmissionGrid
import com.nickwoluff.fawoo.ui.components.SubmissionMasonry

@OptIn(ExperimentalMaterial3Api::class)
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
) {
    LaunchedEffect(Unit) { onLoad(false) }
    Scaffold(
        topBar = {
            CenterAlignedTopAppBar(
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
            ) {
                val images = load.value.items.filter { it.thumbnailUrl.isNotBlank() }
                if (images.isEmpty() && load.value.nextUrl == null) {
                    EmptyPane(stringResource(R.string.empty_feed))
                } else {
                    SubmissionMasonry(
                        page = load.value.copy(items = images),
                        onSubmissionClick = onSubmission,
                        onLoadMore = onLoadMore,
                        loadingMore = state.loadingMore,
                        showTitles = showTitles,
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
) {
    LaunchedEffect(session) { onLoad(false) }
    Scaffold(
        topBar = {
            CenterAlignedTopAppBar(
                title = { Text(stringResource(R.string.watch_title)) },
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
    val searchBarState = rememberSearchBarState()
    val submit = { onSearch(SearchQuery(textFieldState.text.toString())) }

    Scaffold(
        topBar = {
            CenterAlignedTopAppBar(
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
                .padding(padding),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            SearchBar(
                state = searchBarState,
                inputField = {
                    SearchBarDefaults.InputField(
                        textFieldState = textFieldState,
                        searchBarState = searchBarState,
                        onSearch = { text ->
                            onSearch(SearchQuery(text))
                        },
                        placeholder = { Text(stringResource(R.string.search_hint)) },
                        leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                        trailingIcon = {
                            FilledActionIconButton(onClick = { submit() }) {
                                Icon(Icons.Filled.Search, contentDescription = stringResource(R.string.nav_browse))
                            }
                        },
                    )
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp),
            )

            when (val load = state.loadState) {
                LoadState.Idle -> EmptyPane(stringResource(R.string.search_empty))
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
                    SubmissionGrid(
                        page = load.value,
                        onSubmissionClick = onSubmission,
                        onLoadMore = onLoadMore,
                        loadingMore = state.loadingMore,
                        showTitles = showTitles,
                        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 12.dp),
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
    Scaffold(topBar = {
        CenterAlignedTopAppBar(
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

@OptIn(ExperimentalMaterial3Api::class)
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
            ) {
                SubmissionGrid(
                    page = load.value,
                    onSubmissionClick = onSubmission,
                    onLoadMore = onLoadMore,
                    loadingMore = state.loadingMore,
                    showTitles = showTitles,
                )
            }
        }
    }
}
