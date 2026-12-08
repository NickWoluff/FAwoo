package com.nickwoluff.fawoo.ui

import android.app.Activity
import android.content.Intent
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.BackHandler
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.Transition
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.updateTransition
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.clickable
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Pets
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.ManageAccounts
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Star
import com.nickwoluff.fawoo.ui.components.SplitActionDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.DrawerDefaults
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalDrawerSheet
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.NavigationDrawerItem
import androidx.compose.material3.NavigationDrawerItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Scrim
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberDrawerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavBackStackEntry
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navOptions
import androidx.navigation.toRoute
import androidx.navigationevent.NavigationEventTransitionState
import androidx.navigationevent.compose.LocalNavigationEventDispatcherOwner
import com.nickwoluff.fawoo.R
import com.nickwoluff.fawoo.data.network.UpdateResult
import com.nickwoluff.fawoo.ui.screens.UpdateDialog
import com.nickwoluff.fawoo.SettingsActivity
import com.nickwoluff.fawoo.auth.FaWebActivity
import com.nickwoluff.fawoo.data.model.LoadState
import com.nickwoluff.fawoo.data.model.InboxTab
import com.nickwoluff.fawoo.data.model.ProfileTab
import com.nickwoluff.fawoo.data.model.ProfileUiState
import com.nickwoluff.fawoo.data.model.SessionState
import com.nickwoluff.fawoo.data.model.WatchTab
import com.nickwoluff.fawoo.ui.components.AccountNames
import com.nickwoluff.fawoo.ui.components.DownloadProgressCard
import com.nickwoluff.fawoo.ui.components.SiteNewsHintDialog
import com.nickwoluff.fawoo.ui.components.FeedOptionsContent
import com.nickwoluff.fawoo.ui.components.OptionsDrawer
import com.nickwoluff.fawoo.ui.components.UserAvatar
import com.nickwoluff.fawoo.ui.navigation.Route
import com.nickwoluff.fawoo.ui.navigation.openInBrowser
import com.nickwoluff.fawoo.ui.navigation.rootBackFeedback
import com.nickwoluff.fawoo.ui.screens.AccountManagementScreen
import com.nickwoluff.fawoo.ui.screens.BrowseScreen
import com.nickwoluff.fawoo.ui.screens.FavoritesScreen
import com.nickwoluff.fawoo.ui.screens.HomeScreen
import com.nickwoluff.fawoo.ui.screens.InboxScreen
import com.nickwoluff.fawoo.ui.screens.NoteScreen
import com.nickwoluff.fawoo.ui.screens.InboxAvatar
import com.nickwoluff.fawoo.ui.screens.JournalScreen
import com.nickwoluff.fawoo.ui.screens.ProfileScreen
import com.nickwoluff.fawoo.ui.screens.SubmissionScreen
import com.nickwoluff.fawoo.ui.screens.WatchScreen
import com.nickwoluff.fawoo.ui.theme.FawTheme
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private data class TopDestination(
    val route: Route,
    val label: Int,
    val icon: androidx.compose.ui.graphics.vector.ImageVector,
)

private val topDestinations = listOf(
    TopDestination(Route.Home, R.string.nav_home, Icons.Filled.Home),
    TopDestination(Route.Browse, R.string.nav_browse, Icons.Filled.Search),
    TopDestination(Route.Watch, R.string.nav_watch, Icons.Filled.Favorite),
    TopDestination(Route.Inbox, R.string.nav_inbox, Icons.Filled.Email),
    TopDestination(Route.Favorites, R.string.favorites_tab, Icons.Filled.Star),
    TopDestination(Route.Manage, R.string.account_manage, Icons.Filled.ManageAccounts),
)

private val PredictivePageEasing = CubicBezierEasing(0.4f, 0f, 0.8f, 0.65f)

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun FawApp(
    viewModel: FawViewModel,
    initialUri: Uri?,
    openInbox: Boolean,
    onInboxRequestConsumed: () -> Unit,
    onUriRequestConsumed: () -> Unit,
    updateState: UpdateState,
    onDismissUpdate: () -> Unit,
) {
    val theme by viewModel.theme.collectAsStateWithLifecycle()
    val options by viewModel.feedOptions.collectAsStateWithLifecycle()
    val submissionTitles by viewModel.submissionTitles.collectAsStateWithLifecycle()
    val favorites by viewModel.favorites.collectAsStateWithLifecycle()
    val signingOut by viewModel.signingOut.collectAsStateWithLifecycle()
    var showOptions by rememberSaveable { mutableStateOf(false) }
    var confirmLogout by rememberSaveable { mutableStateOf(false) }
    val session by viewModel.session.collectAsStateWithLifecycle()
    val ownProfile by viewModel.profile.collectAsStateWithLifecycle()
    val home by viewModel.home.collectAsStateWithLifecycle()
    val browse by viewModel.browse.collectAsStateWithLifecycle()
    val watch by viewModel.watch.collectAsStateWithLifecycle()
    val inbox by viewModel.inbox.collectAsStateWithLifecycle()
    val navController = rememberNavController()
    val snackbar = remember { SnackbarHostState() }
    val context = LocalContext.current
    val downloads by viewModel.downloads.collectAsStateWithLifecycle()
    val downloadStatus = downloads.values.lastOrNull { it is DownloadStatus.InProgress } ?: downloads.values.lastOrNull()
    val commentPostedText = stringResource(R.string.action_comment)
    val actionFailedText = stringResource(R.string.retry_later)

    val loginLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult(),
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            viewModel.loginCompleted(result.data?.getStringExtra(FaWebActivity.EXTRA_RESULT_USERNAME))
            navController.currentBackStackEntry?.takeIf {
                it.destination.hasRoute<Route.Submission>() || it.destination.hasRoute<Route.Note>()
            }
                ?.savedStateHandle?.set(RETRY_AFTER_VERIFICATION, true)
        }
    }
    val verifyLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult(),
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            navController.currentBackStackEntry?.savedStateHandle?.set(RETRY_AFTER_VERIFICATION, true)
            if (showOptions) {
                showOptions = false
                viewModel.loadFilterCatalog(force = true)
            }
        }
    }
    val login: () -> Unit = { if (!signingOut) loginLauncher.launch(FaWebActivity.loginIntent(context)) }
    val verify: (String) -> Unit = { if (!signingOut) verifyLauncher.launch(FaWebActivity.verifyIntent(context, it)) }
    val accountWeb: (String) -> Unit = { if (!signingOut) context.startActivity(FaWebActivity.pageIntent(context, it)) }
    val openSettings = { context.startActivity(Intent(context, SettingsActivity::class.java)) }
    val openWeb: (String) -> Unit = context::openInBrowser
    val openFaLink: (String) -> Unit = { url ->
        val route = routeFromUri(Uri.parse(url))
        if (route != null) navController.navigate(route) else openWeb(url)
    }

    LaunchedEffect(theme.language) { viewModel.applyLanguage(theme.language) }
    LaunchedEffect(openInbox) {
        if (openInbox) {
            navigateTop(navController, Route.Inbox)
            onInboxRequestConsumed()
        }
    }
    LaunchedEffect(initialUri) {
        initialUri?.let {
            routeFromUri(it)?.let { route -> navController.navigate(route) }
            onUriRequestConsumed()
        }
    }
    val openSiteNews: (String) -> Unit = { url ->
        val journal = routeFromUri(Uri.parse(url)) as? Route.Journal
        if (journal != null) {
            val currentJournal = navController.currentBackStackEntry?.let { entry ->
                if (entry.destination.hasRoute<Route.Journal>()) entry.toRoute<Route.Journal>() else null
            }
            if (currentJournal?.id != journal.id || !currentJournal.fromSiteNews) {
                navController.navigate(journal.copy(fromSiteNews = true)) {
                    launchSingleTop = currentJournal?.id == journal.id
                }
            }
        } else if (viewModel.siteNews.value?.url == url) {
            openWeb(url)
        }
    }
    val eventMessage by rememberUpdatedState<(AppEvent) -> String> { event ->
        when (event) {
            AppEvent.CommentPosted -> commentPostedText
            AppEvent.ActionFailed -> actionFailedText
        }
    }
    LaunchedEffect(viewModel, snackbar) {
        viewModel.events.collect { snackbar.showSnackbar(eventMessage(it)) }
    }

    val currentEntry by navController.currentBackStackEntryAsState()
    val isHome = currentEntry?.destination?.hasRoute<Route.Home>() != false
    val catalogState by viewModel.filterCatalog.collectAsStateWithLifecycle()
    val filterCatalog = catalogState.menus
    val visibleHome = remember(home, options, filterCatalog) { options.applyTo(home, filterCatalog) }
    val visibleBrowse = remember(browse, options, filterCatalog) { options.applyTo(browse, filterCatalog) }
    val visibleWatch = remember(watch, options, filterCatalog) { options.applyTo(watch, filterCatalog) }
    LaunchedEffect(showOptions, session is SessionState.LoggedIn) {
        if (showOptions) viewModel.loadFilterCatalog()
    }
    val openOptions: () -> Unit = { showOptions = true }
    FawTheme(theme) {
        val motionScheme = MaterialTheme.motionScheme
        val defaultSpatialInt = motionScheme.defaultSpatialSpec<IntOffset>()
        val defaultSpatialFloat = motionScheme.defaultSpatialSpec<Float>()
        val defaultEffects = motionScheme.defaultEffectsSpec<Float>()
        val fastSpatialInt = motionScheme.fastSpatialSpec<IntOffset>()
        val fastSpatialFloat = motionScheme.fastSpatialSpec<Float>()
        val fastEffects = motionScheme.fastEffectsSpec<Float>()
        val rootEnter = fadeIn(motionScheme.slowEffectsSpec())
        AppShell(
            downloadStatus = downloadStatus,
            navController = navController,
            session = session,
            profile = ownProfile,
            onLoadAccount = { viewModel.loadProfile() },
            onSettings = openSettings,
            onFaPlus = { openWeb("https://www.furaffinity.net/plus/") },
            snackbar = snackbar,
            predictiveBackEnabled = theme.predictiveBackEnabled,
        ) { modifier, onOpenMenu ->
            NavHost(
                navController = navController,
                startDestination = Route.Home,
                modifier = modifier,
                enterTransition = {
                    if (isRootTransition(initialState, targetState)) {
                        rootEnter
                    } else {
                        fadeIn(defaultEffects) +
                            slideInHorizontally(defaultSpatialInt) { it / 12 } +
                            scaleIn(defaultSpatialFloat, initialScale = 0.985f)
                    }
                },
                exitTransition = {
                    if (isRootTransition(initialState, targetState)) {
                        ExitTransition.KeepUntilTransitionsFinished
                    } else {
                        fadeOut(fastEffects) +
                            slideOutHorizontally(fastSpatialInt) { -it / 16 } +
                            scaleOut(fastSpatialFloat, targetScale = 0.99f)
                    }
                },
                popEnterTransition = {
                    if (isRootTransition(initialState, targetState)) {
                        rootEnter
                    } else {
                        fadeIn(defaultEffects) +
                            slideInHorizontally(defaultSpatialInt) { -it / 12 } +
                            scaleIn(defaultSpatialFloat, initialScale = 0.985f)
                    }
                },
                popExitTransition = {
                    if (isRootTransition(initialState, targetState)) {
                        fadeOut(motionScheme.slowEffectsSpec())
                    } else {
                        fadeOut(fastEffects) +
                            slideOutHorizontally(fastSpatialInt) { it / 16 } +
                            scaleOut(fastSpatialFloat, targetScale = 0.99f)
                    }
                },
                predictivePopEnterTransition = {
                    EnterTransition.None
                },
                predictivePopExitTransition = { edge ->
                    if (theme.predictiveBackEnabled) {
                        // 手势进度用于定位动画时间，使用起步较缓的曲线跟随手指。
                        scaleOut(tween(240, easing = PredictivePageEasing), targetScale = 0.94f) +
                            slideOutHorizontally(tween(240, easing = PredictivePageEasing)) { width ->
                                if (edge == androidx.navigationevent.NavigationEvent.EDGE_RIGHT) -width / 20 else width / 20
                            }
                    } else ExitTransition.None
                },
            ) {
                composable<Route.Home> { entry ->
                    RetryAfterVerification(entry) { viewModel.loadHome(true) }
                    val news by viewModel.siteNews.collectAsStateWithLifecycle()
                    val dismissing by viewModel.dismissingNews.collectAsStateWithLifecycle()
                    HomeScreen(
                        state = visibleHome,
                        news = news?.takeUnless { it.url == dismissing?.url && it.text == dismissing?.text },
                        onOpenNews = { openSiteNews(it.url) },
                        onDismissNews = viewModel::dismissNews,
                        showTitles = submissionTitles ?: false,
                        onLoad = viewModel::loadHome,
                        onLoadMore = viewModel::loadMoreHome,
                        onOpenMenu = onOpenMenu,
                        onOptions = openOptions,
                        onLogin = login,
                        onVerify = verify,
                        onOpenWeb = openWeb,
                        onSubmission = { navController.navigate(Route.Submission(it.id)) },
                    )
                }
                composable<Route.Browse> { entry ->
                    RetryAfterVerification(entry) { viewModel.retrySearch() }
                    BrowseScreen(
                        state = visibleBrowse,
                        showTitles = submissionTitles ?: true,
                        onSearch = viewModel::search,
                        onLoadMore = viewModel::loadMoreBrowse,
                        onOpenMenu = onOpenMenu,
                        onOptions = openOptions,
                        onLogin = login,
                        onVerify = verify,
                        onOpenWeb = openWeb,
                        onSubmission = { navController.navigate(Route.Submission(it.id)) },
                    )
                }
                composable<Route.Watch> { entry ->
                    val watchTab by viewModel.watchTab.collectAsStateWithLifecycle()
                    val showAvatars by viewModel.showWatchListAvatars.collectAsStateWithLifecycle(initialValue = false)
                    RetryAfterVerification(entry) {
                        if (watchTab == WatchTab.LIST) viewModel.loadWatchList(true) else viewModel.loadWatch(true)
                    }
                    WatchScreen(
                        state = visibleWatch,
                        showTitles = submissionTitles ?: true,
                        session = session,
                        onLoad = viewModel::loadWatch,
                        onLoadMore = viewModel::loadMoreWatch,
                        onOpenMenu = onOpenMenu,
                        onOptions = openOptions,
                        onLogin = login,
                        onVerify = verify,
                        onOpenWeb = openWeb,
                        onSubmission = { navController.navigate(Route.Submission(it.id)) },
                        selectedTab = watchTab,
                        onSelectTab = viewModel::selectWatchTab,
                        watchList = viewModel.watchList.collectAsStateWithLifecycle().value,
                        onLoadWatchList = viewModel::loadWatchList,
                        onLoadMoreWatchList = viewModel::loadMoreWatchList,
                        onProfile = { navController.navigate(Route.User(it)) },
                        loadAvatar = viewModel::loadWatchListAvatar.takeIf { showAvatars },
                    )
                }
                composable<Route.Inbox> { entry ->
                    var tab by rememberSaveable { mutableStateOf(InboxTab.NOTIFICATIONS) }
                    val showAvatars by viewModel.showInboxAvatars.collectAsStateWithLifecycle(initialValue = false)
                    RetryAfterVerification(entry) { viewModel.loadInbox(tab, true) }
                    InboxScreen(
                        state = inbox,
                        session = session,
                        selectedTab = tab,
                        onSelectTab = { tab = it },
                        onLoad = viewModel::loadInbox,
                        onOpenMenu = onOpenMenu,
                        onOptions = openOptions,
                        onLogin = login,
                        onVerify = verify,
                        onOpenWeb = openWeb,
                        onOpenMessage = { url ->
                            val route = routeFromUri(Uri.parse(url))
                            if (route != null && route != Route.Inbox) navController.navigate(route)
                            else if (route == null) accountWeb(url)
                        },
                        avatar = if (showAvatars) {
                            { username, url ->
                                InboxAvatar(username, url, viewModel::observeUserAvatar, viewModel::loadInboxAvatar)
                            }
                        } else null,
                    )
                }
                composable<Route.Note> { entry ->
                    val route = entry.toRoute<Route.Note>()
                    val pageModel = hiltViewModel<FawViewModel>()
                    val note by pageModel.note.collectAsStateWithLifecycle()
                    val url = "https://www.furaffinity.net${route.path}"
                    LaunchedEffect(route.path) { pageModel.openNote(route.path) }
                    RetryAfterVerification(entry) { pageModel.openNote(route.path, true) }
                    PredictiveBackPage(entry, currentEntry, theme.predictiveBackEnabled) {
                        NoteScreen(
                            state = note,
                            onBack = { navController.popBackStack() },
                            onRetry = { pageModel.openNote(route.path, true) },
                            onLogin = login,
                            onVerify = verify,
                            onOpenNote = { accountWeb(url) },
                            onAuthor = { navController.navigate(Route.User(it)) },
                        )
                    }
                }
                composable<Route.Me> { entry ->
                    RetryAfterVerification(entry) { viewModel.loadProfile(null, force = true) }
                    val profile by viewModel.profile.collectAsStateWithLifecycle()
                    val profileFeed by viewModel.profileFeed.collectAsStateWithLifecycle()
                    val selectedTab by viewModel.selectedTab.collectAsStateWithLifecycle()
                    ProfileScreen(
                        state = profile,
                        feed = profileFeed,
                        session = session,
                        ownProfile = true,
                        selectedTab = selectedTab,
                        onLoad = { viewModel.loadProfile(null, force = it) },
                        onTabSelected = viewModel::selectProfileTab,
                        onLoadMore = viewModel::loadMoreProfile,
                        onOpenMenu = onOpenMenu,
                        onLogin = login,
                        onLogout = { confirmLogout = true },
                        onVerify = verify,
                        onOpenWeb = openWeb,
                        onSubmission = { navController.navigate(Route.Submission(it.id)) },
                        onJournal = { navController.navigate(Route.Journal(it)) },
                        onToggleWatch = viewModel::toggleWatch,
                        showTitles = submissionTitles ?: true,
                        onShowTitles = viewModel::setSubmissionTitles,
                        onMessage = accountWeb,
                        loadAvatar = viewModel::loadUserAvatar,
                        onProfile = { navController.navigate(Route.User(it)) },
                    )
                }
                composable<Route.Favorites> { entry ->
                    RetryAfterVerification(entry) { viewModel.loadFavorites(true) }
                    FavoritesScreen(
                        state = favorites,
                        showTitles = submissionTitles ?: true,
                        session = session,
                        onLoad = viewModel::loadFavorites,
                        onLoadMore = viewModel::loadMoreFavorites,
                        onOpenMenu = onOpenMenu,
                        onOptions = openOptions,
                        onLogin = login,
                        onVerify = verify,
                        onOpenWeb = openWeb,
                        onSubmission = { navController.navigate(Route.Submission(it.id)) },
                    )
                }
                composable<Route.Manage> {
                    AccountManagementScreen(session, onOpenMenu, openOptions, login, accountWeb)
                }
                composable<Route.Settings> {
                    LaunchedEffect(Unit) {
                        navController.popBackStack()
                        openSettings()
                    }
                }
                composable<Route.Submission> { entry ->
                    val route = entry.toRoute<Route.Submission>()
                    val pageModel = hiltViewModel<FawViewModel>()
                    val detail by pageModel.detail.collectAsStateWithLifecycle()
                    LaunchedEffect(pageModel) {
                        pageModel.events.collect { snackbar.showSnackbar(eventMessage(it)) }
                    }
                    RetryAfterVerification(entry) { pageModel.openSubmission(route.id) }
                    PredictiveBackPage(entry, currentEntry, theme.predictiveBackEnabled) {
                        SubmissionScreen(
                            id = route.id,
                            state = detail,
                            onLoad = { id, force -> pageModel.openSubmission(id, force) },
                            onBack = { navController.popBackStack() },
                            onFavorite = pageModel::toggleFavorite,
                            onFavoriteWeb = accountWeb,
                            onDownload = viewModel::download,
                            onPostComment = pageModel::postComment,
                            onAuthor = { navController.navigate(Route.User(it)) },
                            onAuthorGallery = { navController.navigate(Route.User(it, ProfileTab.GALLERY)) },
                            onFaLink = openFaLink,
                            onRelatedSubmission = { navController.navigate(Route.Submission(it.id)) },
                            showTitles = submissionTitles ?: true,
                            signedIn = session is SessionState.LoggedIn,
                            onLogin = login,
                            onVerify = verify,
                            onOpenWeb = openWeb,
                        )
                    }
                }
                composable<Route.User> { entry ->
                    val route = entry.toRoute<Route.User>()
                    val pageModel = hiltViewModel<FawViewModel>()
                    LaunchedEffect(pageModel, route.username, route.initialTab, route.folder) {
                        pageModel.loadProfile(route.username, false, route.initialTab, route.folder)
                    }
                    val profile by pageModel.profile.collectAsStateWithLifecycle()
                    val profileFeed by pageModel.profileFeed.collectAsStateWithLifecycle()
                    LaunchedEffect(pageModel) {
                        pageModel.events.collect { snackbar.showSnackbar(eventMessage(it)) }
                    }
                    val selectedTab by pageModel.selectedTab.collectAsStateWithLifecycle()
                    val loadProfile: (Boolean) -> Unit = { force ->
                        pageModel.loadProfile(route.username, force, route.initialTab, route.folder)
                    }
                    RetryAfterVerification(entry) { loadProfile(true) }
                    PredictiveBackPage(entry, currentEntry, theme.predictiveBackEnabled) {
                        ProfileScreen(
                            state = profile,
                            feed = profileFeed,
                            session = session,
                            username = route.username,
                            ownProfile = false,
                            onBack = { navController.popBackStack() },
                            selectedTab = selectedTab,
                            onLoad = loadProfile,
                            onTabSelected = pageModel::selectProfileTab,
                            onLoadMore = pageModel::loadMoreProfile,
                            onLogin = login,
                            onLogout = { confirmLogout = true },
                            onVerify = verify,
                            onOpenWeb = openWeb,
                            onSubmission = { navController.navigate(Route.Submission(it.id)) },
                            onJournal = { navController.navigate(Route.Journal(it)) },
                            onToggleWatch = pageModel::toggleWatch,
                            showTitles = submissionTitles ?: true,
                            onShowTitles = viewModel::setSubmissionTitles,
                            onMessage = accountWeb,
                            loadAvatar = pageModel::loadUserAvatar,
                            onProfile = { navController.navigate(Route.User(it)) },
                        )
                    }
                }
                composable<Route.Journal> { entry ->
                    val route = entry.toRoute<Route.Journal>()
                    val pageModel = hiltViewModel<FawViewModel>()
                    val journal by pageModel.journal.collectAsStateWithLifecycle()
                    var acknowledged by rememberSaveable { mutableStateOf(false) }
                    RetryAfterVerification(entry) { pageModel.openJournal(route.id) }
                    PredictiveBackPage(entry, currentEntry, theme.predictiveBackEnabled) {
                        JournalScreen(
                            id = route.id,
                            state = journal,
                            onLoad = { id, force -> pageModel.openJournal(id, force) },
                            onBack = { navController.popBackStack() },
                            onLogin = login,
                            onVerify = verify,
                            onOpenWeb = openWeb,
                        )
                    }
                    if (route.fromSiteNews && currentEntry == entry) {
                        val hideHint by viewModel.hideSiteNewsHint.collectAsStateWithLifecycle(initialValue = null)
                        if (hideHint == false && !acknowledged) {
                            SiteNewsHintDialog(
                                onConfirm = { acknowledged = true },
                                onDoNotShowAgain = {
                                    acknowledged = true
                                    viewModel.hideSiteNewsHint()
                                },
                            )
                        }
                    }
                }
            }
            BackHandler(enabled = !theme.predictiveBackEnabled && navController.previousBackStackEntry != null) {
                navController.popBackStack()
            }
        }

        OptionsDrawer(showOptions, onDismiss = { showOptions = false }) {
            FeedOptionsContent(
                value = options,
                onChange = viewModel::setFeedOptions,
                showTitles = submissionTitles ?: !isHome,
                onShowTitles = viewModel::setSubmissionTitles,
                catalog = filterCatalog,
                catalogError = catalogState.error,
                onRetryCatalog = { viewModel.loadFilterCatalog(force = true) },
                onVerifyCatalog = verify,
            )
        }
        (updateState.result as? UpdateResult.Available)?.let { update ->
            UpdateDialog(update, onDismissUpdate)
        }
        if (confirmLogout) {
            SplitActionDialog(
                onDismissRequest = { confirmLogout = false },
                title = { Text(stringResource(R.string.action_logout)) },
                text = { Text(stringResource(R.string.logout_confirm)) },
                dismissButton = {
                    androidx.compose.material3.TextButton(onClick = { confirmLogout = false }, shapes = ButtonDefaults.shapes()) {
                        Text(stringResource(R.string.action_cancel))
                    }
                },
                confirmButton = {
                    Button(shapes = ButtonDefaults.shapes(), onClick = {
                        confirmLogout = false
                        viewModel.logout()
                    }) { Text(stringResource(R.string.action_logout)) }
                },
            )
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun AppShell(
    downloadStatus: DownloadStatus?,
    navController: NavHostController,
    session: SessionState,
    profile: ProfileUiState,
    onLoadAccount: () -> Unit,
    onSettings: () -> Unit,
    onFaPlus: () -> Unit,
    snackbar: SnackbarHostState,
    predictiveBackEnabled: Boolean,
    content: @Composable (Modifier, () -> Unit) -> Unit,
) {
    val backStack by navController.currentBackStackEntryAsState()
    val drawerState = rememberDrawerState(DrawerValue.Closed)
    val scope = rememberCoroutineScope()
    val exitSnackbar = remember { SnackbarHostState() }
    val drawerMotion = MaterialTheme.motionScheme.defaultSpatialSpec<Float>()
    var closingDrawer by remember { mutableStateOf(false) }
    var drawerWidth by remember { mutableIntStateOf(0) }
    var selectedDrawerRoute by remember { mutableStateOf<Route?>(null) }
    val drawerVisible = closingDrawer || drawerState.isOpen ||
        drawerState.targetValue != DrawerValue.Closed || drawerState.isAnimationRunning
    val rootBackModifier = rootBackFeedback(
        rootEntryId = backStack?.id?.takeIf { !drawerVisible && navController.previousBackStackEntry == null },
        showGestureMotion = predictiveBackEnabled,
        snackbar = exitSnackbar,
    )
    val selectedRoute = backStack?.destination
    val selection = updateTransition(
        selectedDrawerRoute ?: topDestinations.firstOrNull { selectedRoute?.hasRoute(it.route::class) == true }?.route,
        label = "切换侧栏选中项",
    )
    val username = (session as? SessionState.LoggedIn)?.username.orEmpty()
    val account = (profile.loadState as? LoadState.Ready)?.value?.profile
        ?.takeIf { session is SessionState.LoggedIn && it.username.equals(username, ignoreCase = true) }
    LaunchedEffect(drawerState.targetValue, session) {
        if (drawerState.targetValue == DrawerValue.Open && session is SessionState.LoggedIn) onLoadAccount()
    }
    @Suppress("DEPRECATION") // DrawerState.close() 使用固定的快速效果，无法指定空间动效。
    fun closeDrawer(openActivity: (() -> Unit)? = null) {
        if (closingDrawer || drawerState.targetValue != DrawerValue.Open) return
        closingDrawer = true
        scope.launch {
            try {
                if (openActivity != null) delay(120)
                openActivity?.invoke()
                drawerState.animateTo(DrawerValue.Closed, drawerMotion)
            } finally {
                closingDrawer = false
                selectedDrawerRoute = null
            }
        }
    }
    val openDestination: (Route) -> Unit = { route ->
        if (!closingDrawer && drawerState.targetValue == DrawerValue.Open) {
            selectedDrawerRoute = route
            closeDrawer()
            if (navController.currentDestination?.hasRoute(route::class) != true) {
                navigateTop(navController, route)
            }
        }
    }

    ModalNavigationDrawer(
        drawerState = drawerState,
        scrimColor = Color.Unspecified,
        // 避免拖动组件在动画期间抢占抽屉菜单的点击。
        gesturesEnabled = drawerState.isOpen && !drawerState.isAnimationRunning && !closingDrawer,
        drawerContent = {
            ModalDrawerSheet(
                drawerState = drawerState,
                modifier = Modifier.widthIn(max = 280.dp).fillMaxWidth(0.8f)
                    .onSizeChanged { drawerWidth = it.width },
            ) {
                Column(Modifier.weight(1f).verticalScroll(rememberScrollState())) {
                    Spacer(Modifier.height(12.dp))
                    val avatarUrl = account?.avatarUrl.orEmpty().ifBlank {
                        (session as? SessionState.LoggedIn)?.avatarUrl.orEmpty()
                    }
                    Column(
                        modifier = Modifier.fillMaxWidth()
                            .clickable(role = Role.Button) { openDestination(Route.Me) }
                            .padding(horizontal = 16.dp, vertical = 8.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        UserAvatar(avatarUrl, size = 56.dp)
                        AccountNames(
                            username = username,
                            displayName = account?.displayName.orEmpty().takeUnless { it.equals(username, true) }
                                .orEmpty().ifBlank { (session as? SessionState.LoggedIn)?.displayName.orEmpty() },
                            centered = true,
                            placeholder = stringResource(R.string.nav_me),
                            hasFaPlus = account?.hasFaPlus ?: ((session as? SessionState.LoggedIn)?.hasFaPlus == true),
                        )
                        if (session !is SessionState.LoggedIn) {
                            Text(
                                stringResource(R.string.drawer_guest_subtitle),
                                style = MaterialTheme.typography.bodySmall,
                                textAlign = TextAlign.Center,
                            )
                        }
                    }
                    Spacer(Modifier.height(12.dp))
                    HorizontalDivider(Modifier.padding(horizontal = 28.dp))
                    Spacer(Modifier.height(8.dp))
                    topDestinations.forEach { destination ->
                        val label = stringResource(destination.label)
                        AnimatedDrawerItem(
                            label = { Text(label) },
                            route = destination.route,
                            selection = selection,
                            onClick = { openDestination(destination.route) },
                            icon = { Icon(destination.icon, contentDescription = null) },
                            modifier = Modifier.padding(horizontal = 12.dp),
                        )
                    }
                }
                HorizontalDivider(Modifier.padding(horizontal = 28.dp))
                NavigationDrawerItem(
                    label = { Text(stringResource(R.string.nav_fa_plus)) },
                    selected = false,
                    onClick = { closeDrawer(openActivity = onFaPlus) },
                    icon = { Icon(Icons.Filled.Pets, contentDescription = null) },
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp),
                )
                NavigationDrawerItem(
                    label = { Text(stringResource(R.string.action_settings)) },
                    selected = false,
                    onClick = { closeDrawer(openActivity = onSettings) },
                    icon = { Icon(Icons.Filled.Settings, contentDescription = null) },
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                )
            }
        },
    ) {
        Scaffold(
            contentWindowInsets = WindowInsets(0, 0, 0, 0),
            snackbarHost = {
                Column(Modifier.navigationBarsPadding(), horizontalAlignment = Alignment.CenterHorizontally) {
                    DownloadProgressCard(
                        downloadStatus,
                        Modifier.padding(horizontal = 20.dp, vertical = 12.dp),
                    )
                    SnackbarHost(snackbar)
                    SnackbarHost(exitSnackbar) { data ->
                        Surface(
                            modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp).widthIn(max = 440.dp),
                            shape = MaterialTheme.shapes.extraLarge,
                            color = MaterialTheme.colorScheme.surfaceContainerHigh,
                            contentColor = MaterialTheme.colorScheme.onSurface,
                            shadowElevation = 4.dp,
                        ) {
                            Box(Modifier.heightIn(min = 48.dp).padding(horizontal = 16.dp, vertical = 12.dp),
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(data.visuals.message, textAlign = TextAlign.Center, style = MaterialTheme.typography.bodyMedium)
                            }
                        }
                    }
                }
            },
        ) { padding ->
            Box(Modifier.fillMaxSize()) {
                content(Modifier.fillMaxSize().padding(padding).consumeWindowInsets(padding).then(rootBackModifier)) {
                    scope.launch { drawerState.open() }
                }
                BackHandler(enabled = drawerVisible && drawerState.targetValue == DrawerValue.Closed) {}
                if (drawerVisible) {
                    Scrim(
                        contentDescription = stringResource(R.string.close),
                        onClick = if (!closingDrawer && drawerState.targetValue == DrawerValue.Open) {
                            { closeDrawer() }
                        } else null,
                        alpha = {
                            if (drawerWidth == 0 || !drawerState.currentOffset.isFinite()) 0f
                            else 1f + drawerState.currentOffset / drawerWidth
                        },
                        color = DrawerDefaults.scrimColor,
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun AnimatedDrawerItem(
    label: @Composable () -> Unit,
    route: Route,
    selection: Transition<Route?>,
    onClick: () -> Unit,
    icon: @Composable () -> Unit,
    modifier: Modifier = Modifier,
) {
    val scheme = MaterialTheme.colorScheme
    val motion = MaterialTheme.motionScheme
    val opacity by selection.animateFloat({ motion.slowEffectsSpec() }, label = "侧栏选中色") {
        if (it == route) 1f else 0f
    }
    val widthScale by selection.animateFloat({ motion.defaultSpatialSpec() }, label = "侧栏指示条展开") {
        if (it == route) 1f else 0.72f
    }
    val foreground = lerp(scheme.onSurfaceVariant, scheme.onSecondaryContainer, opacity.coerceIn(0f, 1f))
    Box(modifier) {
        Box(Modifier.matchParentSize()
            .graphicsLayer {
                alpha = opacity.coerceIn(0f, 1f)
                scaleX = widthScale.coerceAtMost(1f)
                shape = CircleShape
                clip = true
            }
            .background(scheme.secondaryContainer))
        NavigationDrawerItem(
            label = label,
            selected = selection.targetState == route,
            onClick = onClick,
            icon = icon,
            colors = NavigationDrawerItemDefaults.colors(
                selectedContainerColor = Color.Transparent,
                unselectedContainerColor = Color.Transparent,
                selectedIconColor = foreground,
                unselectedIconColor = foreground,
                selectedTextColor = foreground,
                unselectedTextColor = foreground,
            ),
        )
    }
}

private fun isRootTransition(from: NavBackStackEntry, to: NavBackStackEntry): Boolean {
    fun isRoot(entry: NavBackStackEntry) = entry.destination.hasRoute<Route.Me>() ||
        topDestinations.any { entry.destination.hasRoute(it.route::class) }
    return isRoot(from) && isRoot(to)
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun PredictiveBackPage(
    entry: NavBackStackEntry,
    currentEntry: NavBackStackEntry?,
    enabled: Boolean,
    content: @Composable () -> Unit,
) {
    val dispatcher = requireNotNull(LocalNavigationEventDispatcherOwner.current).navigationEventDispatcher
    val gesture by dispatcher.transitionState.collectAsStateWithLifecycle()
    val isCurrent = currentEntry == entry
    val swipingBack = enabled && isCurrent &&
        (gesture as? NavigationEventTransitionState.InProgress)?.direction ==
        NavigationEventTransitionState.TRANSITIONING_BACK
    var wasSwiping by remember(entry) { mutableStateOf(false) }
    LaunchedEffect(isCurrent, swipingBack) {
        if (swipingBack) wasSwiping = true
        else if (isCurrent) {
            withFrameNanos {}
            wasSwiping = false
        }
    }
    val leaving = !isCurrent && wasSwiping
    val opacity by animateFloatAsState(
        targetValue = if (leaving) 0f else 1f,
        animationSpec = MaterialTheme.motionScheme.fastEffectsSpec(),
        label = "返回页面淡出",
    )
    val corners = MaterialTheme.shapes.extraLarge
    Box(Modifier.fillMaxSize().graphicsLayer {
        alpha = opacity
        shape = if (swipingBack || leaving) corners else RectangleShape
        clip = swipingBack || leaving
    }) { content() }
}

private const val RETRY_AFTER_VERIFICATION = "retry_after_verification"

@Composable
private fun RetryAfterVerification(entry: NavBackStackEntry, onRetry: () -> Unit) {
    val retryFlow = remember(entry) {
        entry.savedStateHandle.getStateFlow(RETRY_AFTER_VERIFICATION, false)
    }
    val retry by retryFlow.collectAsStateWithLifecycle()
    LaunchedEffect(retry) {
        if (retry) {
            entry.savedStateHandle[RETRY_AFTER_VERIFICATION] = false
            onRetry()
        }
    }
}

private fun navigateTop(navController: NavHostController, route: Route) {
    navController.navigate(
        route,
        navOptions {
            popUpTo(navController.graph.id) {
                inclusive = true
                saveState = false
            }
            launchSingleTop = true
        },
    )
}

private fun routeFromUri(uri: Uri): Route? {
    val segments = when {
        uri.scheme == "fawoo" -> listOfNotNull(uri.host) + uri.pathSegments
        uri.scheme == "https" && uri.host in setOf("furaffinity.net", "www.furaffinity.net") &&
            (uri.port == -1 || uri.port == 443) && uri.userInfo == null -> uri.pathSegments
        else -> return null
    }
    val section = segments.getOrNull(0) ?: return null
    val value = segments.getOrNull(1) ?: return null
    return when (section) {
        "view", "full" -> value.takeIf { it.all(Char::isDigit) }?.let { Route.Submission(it) }
        "journal" -> value.takeIf { it.all(Char::isDigit) }?.let { Route.Journal(it) }
        "msg" -> when {
            value != "pms" -> null
            segments.size == 2 -> Route.Inbox
            segments.size == 3 && segments[2].all(Char::isDigit) ->
                Route.Note("/msg/pms/${segments[2]}/")
            segments.size == 4 && (segments[2] == "view" || segments[2].all(Char::isDigit)) &&
                segments[3].all(Char::isDigit) -> Route.Note("/msg/pms/${segments[2]}/${segments[3]}/")
            else -> null
        }
        "user", "gallery", "scraps", "favorites", "journals" -> {
            if (!value.matches(Regex("[A-Za-z0-9_~.-]+")) || value == "." || value == "..") return null
            val tab = when (section) {
                "gallery" -> ProfileTab.GALLERY
                "scraps" -> ProfileTab.SCRAPS
                "favorites" -> ProfileTab.FAVORITES
                "journals" -> ProfileTab.JOURNALS
                else -> ProfileTab.ABOUT
            }
            val folder = if (section == "gallery" && segments.getOrNull(2) == "folder") {
                segments.getOrNull(3)?.takeIf { it.all(Char::isDigit) } ?: return null
            } else null
            Route.User(value, tab, folder)
        }
        else -> null
    }
}
