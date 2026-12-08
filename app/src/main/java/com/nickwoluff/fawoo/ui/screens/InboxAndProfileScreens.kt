package com.nickwoluff.fawoo.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.updateTransition
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.OpenInBrowser
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.PrimaryScrollableTabRow
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import com.nickwoluff.fawoo.ui.components.FawTopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.nickwoluff.fawoo.R
import com.nickwoluff.fawoo.ui.components.FilledActionIconButton
import com.nickwoluff.fawoo.data.model.FeedUiState
import com.nickwoluff.fawoo.data.model.InboxUiState
import com.nickwoluff.fawoo.data.model.LoadState
import com.nickwoluff.fawoo.data.model.NoteItem
import com.nickwoluff.fawoo.data.model.NotificationItem
import com.nickwoluff.fawoo.data.model.ProfileTab
import com.nickwoluff.fawoo.data.model.ProfileUiState
import com.nickwoluff.fawoo.data.model.SessionState
import com.nickwoluff.fawoo.data.model.SubmissionCard
import com.nickwoluff.fawoo.data.model.UserProfile
import com.nickwoluff.fawoo.data.model.WatchUser
import com.nickwoluff.fawoo.ui.components.EmptyPane
import com.nickwoluff.fawoo.ui.components.ErrorPane
import com.nickwoluff.fawoo.ui.components.LoadingPane
import com.nickwoluff.fawoo.ui.components.LoginPrompt
import com.nickwoluff.fawoo.ui.components.OptionsAction
import com.nickwoluff.fawoo.ui.components.OptionsDrawer
import com.nickwoluff.fawoo.ui.components.RichHtmlText
import com.nickwoluff.fawoo.ui.components.SubmissionMasonry
import com.nickwoluff.fawoo.ui.components.AccountNames
import com.nickwoluff.fawoo.ui.components.Nickname
import com.nickwoluff.fawoo.ui.components.UserAvatar
import com.nickwoluff.fawoo.ui.components.WatchUserAvatar
import com.nickwoluff.fawoo.ui.components.ShowTitlesOption

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun InboxScreen(
    state: InboxUiState,
    session: SessionState,
    onLoad: (Boolean) -> Unit,
    onOpenMenu: () -> Unit,
    onOptions: () -> Unit,
    onLogin: () -> Unit,
    onVerify: (String) -> Unit,
    onOpenWeb: (String) -> Unit,
) {
    var selectedTab by rememberSaveable { mutableIntStateOf(0) }
    LaunchedEffect(session) { onLoad(false) }
    Scaffold(
        topBar = {
        FawTopAppBar(
                title = { Text(stringResource(R.string.inbox_title)) },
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
            LoginPrompt(onLogin, Modifier.padding(padding))
            return@Scaffold
        }
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
        ) {
            PrimaryTabRow(selectedTabIndex = selectedTab) {
                Tab(
                    selected = selectedTab == 0,
                    onClick = { selectedTab = 0 },
                    text = { Text(stringResource(R.string.notifications_tab)) },
                )
                Tab(
                    selected = selectedTab == 1,
                    onClick = { selectedTab = 1 },
                    text = { Text(stringResource(R.string.notes_tab)) },
                )
            }
            if (selectedTab == 0) {
                when (val load = state.notifications) {
                    LoadState.Idle, LoadState.Loading -> LoadingPane()
                    is LoadState.Failed -> ErrorPane(
                        error = load.error,
                        onRetry = { onLoad(true) },
                        onLogin = onLogin,
                        onVerify = onVerify,
                        onOpenWeb = onOpenWeb,
                    )
                    is LoadState.Ready -> if (load.value.isEmpty()) {
                        EmptyPane(stringResource(R.string.empty_feed))
                    } else {
                        NotificationList(load.value) { item ->
                            onOpenWeb(item.url)
                        }
                    }
                }
            } else {
                when (val load = state.notes) {
                    LoadState.Idle, LoadState.Loading -> LoadingPane()
                    is LoadState.Failed -> ErrorPane(
                        error = load.error,
                        onRetry = { onLoad(true) },
                        onLogin = onLogin,
                        onVerify = onVerify,
                        onOpenWeb = onOpenWeb,
                    )
                    is LoadState.Ready -> if (load.value.isEmpty()) {
                        EmptyPane(stringResource(R.string.empty_feed))
                    } else {
                        NoteList(load.value) { item ->
                            onOpenWeb(item.url)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun NotificationList(
    items: List<NotificationItem>,
    onClick: (NotificationItem) -> Unit,
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = androidx.compose.foundation.layout.PaddingValues(12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        items(items, key = { it.id }) { item ->
            Card(
                onClick = { onClick(item) },
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
            ) {
                ListItem(
                    colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                    supportingContent = {
                        if (item.summary.isNotBlank()) {
                            Text(item.summary, maxLines = 2, overflow = TextOverflow.Ellipsis)
                        }
                    },
                    trailingContent = {
                        Icon(Icons.Filled.OpenInBrowser, contentDescription = stringResource(R.string.action_open_web))
                    },
                ) {
                    Nickname(item.title, item.titleHasFaPlus, maxLines = 2)
                }
            }
        }
    }
}

@Composable
private fun NoteList(
    items: List<NoteItem>,
    onClick: (NoteItem) -> Unit,
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = androidx.compose.foundation.layout.PaddingValues(12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        items(items, key = { it.id }) { item ->
            Card(
                onClick = { onClick(item) },
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
            ) {
                ListItem(
                    colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                    supportingContent = {
                        Column {
                            if (item.subject.isNotBlank()) Nickname(item.sender, item.senderHasFaPlus)
                            Text(item.preview, maxLines = 2, overflow = TextOverflow.Ellipsis)
                        }
                    },
                    trailingContent = {
                        Icon(Icons.Filled.OpenInBrowser, contentDescription = stringResource(R.string.action_open_web))
                    },
                ) {
                    if (item.subject.isBlank()) Nickname(item.sender, item.senderHasFaPlus) else Text(item.subject)
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ProfileScreen(
    state: ProfileUiState,
    feed: FeedUiState,
    session: SessionState,
    username: String? = null,
    ownProfile: Boolean,
    onBack: (() -> Unit)? = null,
    selectedTab: ProfileTab,
    onLoad: (Boolean) -> Unit,
    onTabSelected: (ProfileTab) -> Unit,
    onLoadMore: () -> Unit,
    onOpenMenu: (() -> Unit)? = null,
    onLogin: () -> Unit,
    onLogout: () -> Unit,
    onVerify: (String) -> Unit,
    onOpenWeb: (String) -> Unit,
    onSubmission: (SubmissionCard) -> Unit,
    onJournal: (String) -> Unit,
    onToggleWatch: () -> Unit,
    showTitles: Boolean,
    onShowTitles: (Boolean) -> Unit,
    onMessage: (String) -> Unit,
    onProfile: (String) -> Unit = {},
    loadAvatar: suspend (String) -> String = { "" },
) {
    var optionsOpen by rememberSaveable { mutableStateOf(false) }
    val signedIn = session is SessionState.LoggedIn
    LaunchedEffect(username, ownProfile, session) {
        if (signedIn || !ownProfile) onLoad(false)
    }
    Scaffold(topBar = {
        FawTopAppBar(
            title = {
                Text(
                    if (ownProfile) stringResource(R.string.profile_title)
                    else stringResource(R.string.profile_overview),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            },
            navigationIcon = {
                if (onBack != null) {
                    FilledActionIconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, stringResource(R.string.back))
                    }
                } else if (onOpenMenu != null) {
                    FilledActionIconButton(onClick = onOpenMenu) {
                        Icon(Icons.Filled.Menu, stringResource(R.string.action_open_menu))
                    }
                }
            },
            actions = {
                OptionsAction { optionsOpen = true }
                if (ownProfile && signedIn) {
                    FilledActionIconButton(onClick = onLogout) {
                        Icon(Icons.AutoMirrored.Filled.Logout, stringResource(R.string.action_logout))
                    }
                }
            },
        )
    }) { padding ->
        val modifier = Modifier.padding(padding).consumeWindowInsets(padding)
        if (ownProfile && !signedIn) {
            LoginPrompt(onLogin, modifier)
            return@Scaffold
        }
        when (val load = state.loadState) {
            LoadState.Idle, LoadState.Loading -> LoadingPane(modifier)
            is LoadState.Failed -> ErrorPane(
                load.error, onRetry = { onLoad(true) }, onLogin = onLogin,
                onVerify = onVerify, onOpenWeb = onOpenWeb, modifier = modifier,
            )
            is LoadState.Ready -> Column(modifier.fillMaxSize()) {
                ProfileHeader(
                    load.value.profile.let { profile ->
                        val account = session as? SessionState.LoggedIn
                        if (account != null && profile.username.equals(account.username, ignoreCase = true)) {
                            profile.copy(
                                avatarUrl = profile.avatarUrl.ifBlank { account.avatarUrl },
                                displayName = profile.displayName.takeUnless { it.equals(profile.username, true) }
                                    .orEmpty().ifBlank { account.displayName },
                                hasFaPlus = profile.hasFaPlus || account.hasFaPlus,
                            )
                        } else profile
                    },
                    ownProfile,
                    signedIn,
                    onToggleWatch,
                    onLogin,
                    onMessage,
                )
                PrimaryScrollableTabRow(selectedTabIndex = selectedTab.ordinal, edgePadding = 8.dp) {
                    ProfileTab.entries.forEach { tab ->
                        Tab(
                            selected = selectedTab == tab,
                            onClick = { if (tab != selectedTab) onTabSelected(tab) },
                            text = { Text(stringResource(tab.labelResource()), maxLines = 1) },
                        )
                    }
                }
                androidx.compose.runtime.key(selectedTab) {
                    if (selectedTab == ProfileTab.ABOUT) {
                        SubmissionMasonry(
                            page = load.value.submissions.copy(items = load.value.submissions.items.filter {
                                it.thumbnailUrl.isNotBlank()
                            }),
                            onSubmissionClick = onSubmission,
                            showTitles = showTitles,
                            header = {
                                Column {
                                ProfileOverview(
                                    load.value, onProfile, onOpenWeb, loadAvatar,
                                )
                                    if (load.value.submissions.items.any { it.thumbnailUrl.isNotBlank() }) {
                                        Text(stringResource(R.string.recent_submissions), Modifier.padding(8.dp),
                                            style = MaterialTheme.typography.titleMedium)
                                    }
                                }
                            },
                        )
                    } else when (val tabLoad = feed.loadState) {
                        LoadState.Idle, LoadState.Loading -> LoadingPane()
                        is LoadState.Failed -> ErrorPane(
                            tabLoad.error, onRetry = { onTabSelected(selectedTab) }, onLogin = onLogin,
                            onVerify = onVerify, onOpenWeb = onOpenWeb,
                        )
                        is LoadState.Ready -> if (tabLoad.value.items.isEmpty() && tabLoad.value.nextUrl == null) {
                            EmptyPane(stringResource(R.string.empty_feed))
                        } else if (selectedTab == ProfileTab.JOURNALS) {
                            LazyColumn(contentPadding = PaddingValues(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                items(tabLoad.value.items.distinctBy { it.id }, key = { it.id }) { journal ->
                                    Card(
                                        onClick = { onJournal(journal.id) },
                                        modifier = Modifier.fillMaxWidth(),
                                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
                                    ) {
                                        Text(journal.title, Modifier.padding(16.dp))
                                    }
                                }
                            }
                        } else {
                            SubmissionMasonry(
                                page = tabLoad.value,
                                onSubmissionClick = onSubmission,
                                onLoadMore = onLoadMore,
                                loadingMore = feed.loadingMore,
                                showTitles = showTitles,
                            )
                        }
                    }
                }
            }
        }
    }
    OptionsDrawer(optionsOpen, onDismiss = { optionsOpen = false }) {
        ShowTitlesOption(showTitles, onShowTitles)
    }
}

private fun ProfileTab.labelResource(): Int = when (this) {
    ProfileTab.ABOUT -> R.string.profile_home
    ProfileTab.GALLERY -> R.string.gallery_tab
    ProfileTab.SCRAPS -> R.string.scraps_tab
    ProfileTab.FAVORITES -> R.string.favorites_tab
    ProfileTab.JOURNALS -> R.string.journals_tab
}

@Composable
private fun ProfileOverview(
    page: com.nickwoluff.fawoo.data.model.DirectoryPage,
    onProfile: (String) -> Unit,
    onOpenWeb: (String) -> Unit,
    loadAvatar: suspend (String) -> String,
) {
    val profile = page.profile
    Column(Modifier.padding(horizontal = 12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        ProfileCard(stringResource(R.string.profile_overview)) {
            if (profile.profileHtml.isNotBlank()) RichHtmlText(profile.profileHtml)
            if (profile.commissionStatus.isNotBlank()) {
                Text(stringResource(R.string.commission_status), style = MaterialTheme.typography.labelLarge)
                Text(profile.commissionStatus)
            }
            if (profile.profileHtml.isBlank() && profile.commissionStatus.isBlank()) {
                Text(
                    stringResource(R.string.empty_feed),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    style = MaterialTheme.typography.bodyMedium,
                )
            }
        }
        ProfileCard(stringResource(R.string.profile_stats)) {
            FlowRow(horizontalArrangement = Arrangement.spacedBy(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                ProfileStat(profile.views, R.string.stat_views)
                ProfileStat(profile.submissions, R.string.stat_submissions)
                ProfileStat(profile.favorites, R.string.stat_favorites)
                ProfileStat(profile.commentsReceived, R.string.stat_comments_received)
                ProfileStat(profile.commentsPosted, R.string.stat_comments_posted)
                ProfileStat(profile.journals, R.string.stat_journals)
            }
        }
        ProfileCard(stringResource(R.string.profile_personal_details)) {
            if (profile.personalDetails.isEmpty() && profile.contacts.isEmpty()) {
                Text(stringResource(R.string.empty_feed), color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            profile.personalDetails.forEach { detail ->
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text(detail.label, Modifier.weight(1f), color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(detail.value, Modifier.weight(1f))
                }
            }
            if (profile.contacts.isNotEmpty()) {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    profile.contacts.forEach { link ->
                        FilledTonalButton(
                            onClick = { onOpenWeb(link.url) },
                            colors = ButtonDefaults.filledTonalButtonColors(
                                containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                                contentColor = MaterialTheme.colorScheme.onSurface,
                            ),
                        ) {
                            Text(link.label)
                            Spacer(Modifier.width(8.dp))
                            Icon(Icons.Filled.OpenInBrowser, contentDescription = null, Modifier.size(18.dp))
                        }
                    }
                }
            }
        }
        ExpandableUserCard(
            stringResource(R.string.profile_recent_followers), page.recentFollowers, onProfile, loadAvatar,
        )
        ExpandableUserCard(
            stringResource(R.string.profile_recently_viewed), page.recentlyWatched, onProfile, loadAvatar,
        )
    }
}

@Composable
private fun ProfileCard(title: String, content: @Composable ColumnScope.() -> Unit) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(title, style = MaterialTheme.typography.titleMedium)
            content(this)
        }
    }
}

@Composable
private fun ExpandableUserCard(
    title: String,
    users: List<WatchUser>,
    onProfile: (String) -> Unit,
    loadAvatar: suspend (String) -> String,
) {
    var expanded by rememberSaveable { mutableStateOf(false) }
    val transition = updateTransition(expanded, label = "用户列表展开")
    val arrowRotation by transition.animateFloat(label = "箭头旋转") { isExpanded ->
        if (isExpanded) 180f else 0f
    }
    val actionLabel = stringResource(if (expanded) R.string.profile_show_less else R.string.profile_show_more)
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
    ) {
        ListItem(
            trailingContent = {
                Icon(Icons.Filled.KeyboardArrowDown, contentDescription = null, Modifier.rotate(arrowRotation))
            },
            colors = ListItemDefaults.colors(containerColor = Color.Transparent),
            modifier = Modifier.clickable(role = Role.Button, onClickLabel = actionLabel) { expanded = !expanded },
        ) { Text(title) }
        transition.AnimatedVisibility(
            visible = { it },
            enter = expandVertically(expandFrom = Alignment.Top) + fadeIn(),
            exit = shrinkVertically(shrinkTowards = Alignment.Top) + fadeOut(),
        ) {
            Column {
                if (users.isEmpty()) {
                    Text(
                        stringResource(R.string.empty_feed),
                        Modifier.padding(16.dp),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                users.forEach { user ->
                    ListItem(
                        leadingContent = { WatchUserAvatar(user, 40.dp, loadAvatar) },
                        supportingContent = { Text("@${user.username}") },
                        colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                        modifier = Modifier.clickable { onProfile(user.username) },
                    ) { Nickname(user.displayName, user.hasFaPlus) }
                }
            }
        }
    }
}

@Composable
private fun ProfileHeader(
    profile: UserProfile,
    ownProfile: Boolean,
    signedIn: Boolean,
    onToggleWatch: () -> Unit,
    onLogin: () -> Unit,
    onMessage: (String) -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        UserAvatar(profile.avatarUrl, size = 48.dp)
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            AccountNames(profile.username, profile.displayName, hasFaPlus = profile.hasFaPlus)
            val locale = LocalConfiguration.current.locales[0]
            val registered = profile.joinedAtEpochSeconds?.let {
                java.text.DateFormat.getDateInstance(java.text.DateFormat.MEDIUM, locale)
                    .format(java.util.Date(it * 1000))
            } ?: profile.joinDate
            if (registered.isNotBlank()) Text(
                text = stringResource(R.string.profile_joined, registered),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        if (!ownProfile) {
            Column(
                modifier = Modifier.widthIn(max = 144.dp),
                horizontalAlignment = Alignment.End,
            ) {
                FilledTonalButton(
                    onClick = if (signedIn) onToggleWatch else onLogin,
                    enabled = !signedIn || profile.watchUrl.isNotBlank(),
                    contentPadding = ButtonDefaults.ButtonWithIconContentPadding,
                ) {
                    Icon(
                        if (profile.isWatched) Icons.Filled.Favorite else Icons.Filled.FavoriteBorder,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(stringResource(if (profile.isWatched) R.string.action_unwatch else R.string.action_watch))
                }
                OutlinedButton(
                    onClick = { if (signedIn) onMessage(profile.messageUrl) else onLogin() },
                    enabled = !signedIn || profile.messageUrl.isNotBlank(),
                    contentPadding = ButtonDefaults.ButtonWithIconContentPadding,
                ) {
                    Icon(Icons.AutoMirrored.Filled.Send, null, Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(stringResource(R.string.action_message))
                }
            }
        }
    }
}

@Composable
private fun ProfileStat(value: String, label: Int) {
    if (value.isBlank()) return
    Column {
        Text(value, style = MaterialTheme.typography.titleMedium)
        Text(
            stringResource(label),
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}
