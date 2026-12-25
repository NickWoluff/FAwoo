package com.nickwoluff.fawoo.ui

import android.content.Context
import android.os.Build
import android.os.LocaleList
import android.webkit.CookieManager
import android.webkit.WebStorage
import android.webkit.WebView
import android.widget.Toast
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.nickwoluff.fawoo.data.local.CacheCategory
import com.nickwoluff.fawoo.data.local.CacheStorage
import com.nickwoluff.fawoo.data.FaRepository
import com.nickwoluff.fawoo.R
import com.nickwoluff.fawoo.data.MediaDownloader
import com.nickwoluff.fawoo.data.model.AppError
import com.nickwoluff.fawoo.data.model.DetailUiState
import com.nickwoluff.fawoo.data.model.FeedUiState
import com.nickwoluff.fawoo.data.model.FilterCatalog
import com.nickwoluff.fawoo.data.model.InboxUiState
import com.nickwoluff.fawoo.data.model.InboxTab
import com.nickwoluff.fawoo.data.model.NoteDetail
import com.nickwoluff.fawoo.data.model.JournalUiState
import com.nickwoluff.fawoo.data.model.LoadState
import com.nickwoluff.fawoo.data.model.ProfileTab
import com.nickwoluff.fawoo.data.model.ProfileUiState
import com.nickwoluff.fawoo.data.model.WatchDirection
import com.nickwoluff.fawoo.data.model.WatchListUiState
import com.nickwoluff.fawoo.data.model.WatchTab
import com.nickwoluff.fawoo.data.model.WatchUser
import com.nickwoluff.fawoo.data.model.RepoResult
import com.nickwoluff.fawoo.data.model.SearchQuery
import com.nickwoluff.fawoo.data.model.SessionState
import com.nickwoluff.fawoo.data.model.SiteNews
import com.nickwoluff.fawoo.data.preferences.AccentColor
import com.nickwoluff.fawoo.data.preferences.AppLanguage
import com.nickwoluff.fawoo.data.preferences.AppPreferences
import com.nickwoluff.fawoo.data.preferences.FeedOptions
import com.nickwoluff.fawoo.data.preferences.PaletteStyle
import com.nickwoluff.fawoo.data.preferences.ThemeMode
import com.nickwoluff.fawoo.data.preferences.ThemePreferences
import com.nickwoluff.fawoo.worker.NotificationWorker
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import kotlin.coroutines.resume
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine

sealed interface AppEvent {
    data object CommentPosted : AppEvent
    data object ActionFailed : AppEvent
}

sealed interface DownloadStatus {
    data class InProgress(val bytes: Long = 0, val total: Long? = null) : DownloadStatus
    class Finished(val saved: Boolean) : DownloadStatus
}

@HiltViewModel
class FawViewModel @Inject constructor(
    private val repository: FaRepository,
    private val preferences: AppPreferences,
    private val downloader: MediaDownloader,
    private val cacheStorage: CacheStorage,
    @ApplicationContext private val context: Context,
) : ViewModel() {
    val theme: StateFlow<ThemePreferences> = preferences.theme.stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5_000),
        ThemePreferences(),
    )

    val feedOptions = preferences.feedOptions.stateIn(viewModelScope, SharingStarted.Eagerly, FeedOptions())
    val submissionTitles = preferences.submissionTitles.stateIn(viewModelScope, SharingStarted.Eagerly, null)
    val siteNews = repository.siteNews
    val showWatchListAvatars = preferences.showWatchListAvatars
    val showInboxAvatars = preferences.showInboxAvatars

    fun setShowInboxAvatars(enabled: Boolean) {
        viewModelScope.launch { preferences.setShowInboxAvatars(enabled) }
    }

    fun observeUserAvatar(username: String) = repository.observeUserAvatar(username)

    suspend fun loadInboxAvatar(username: String, listedUrl: String) =
        repository.userAvatar(username, listedUrl)

    private val _note = MutableStateFlow<LoadState<NoteDetail>>(LoadState.Idle)
    val note = _note.asStateFlow()
    private var noteJob: Job? = null

    fun openNote(path: String, force: Boolean = false) {
        if (noteJob?.isActive == true || (!force && _note.value is LoadState.Ready)) return
        noteJob = viewModelScope.launch {
            _note.value = LoadState.Loading
            _note.value = when (val result = repository.note(path)) {
                is RepoResult.Success -> LoadState.Ready(result.value)
                is RepoResult.Failure -> LoadState.Failed(result.error)
            }
        }
    }

    fun setShowWatchListAvatars(enabled: Boolean) {
        viewModelScope.launch { preferences.setShowWatchListAvatars(enabled) }
    }
    val hideSiteNewsHint = preferences.hideSiteNewsHint

    fun hideSiteNewsHint() {
        viewModelScope.launch { preferences.hideSiteNewsHint() }
    }
    private val _dismissingNews = MutableStateFlow<SiteNews?>(null)
    val dismissingNews = _dismissingNews.asStateFlow()

    fun dismissNews(news: SiteNews) {
        if (_dismissingNews.value != null || _signingOut.value) return
        _dismissingNews.value = news
        viewModelScope.launch {
            try {
                if (!repository.dismissNews(news)) {
                    Toast.makeText(context, R.string.site_news_dismiss_failed, Toast.LENGTH_SHORT).show()
                }
            } finally {
                _dismissingNews.value = null
            }
        }
    }

    fun setFeedOptions(value: FeedOptions) = viewModelScope.launch {
        val previous = feedOptions.value
        preferences.setFeedOptions(value)
        if (value.fields != previous.fields) {
            homeJob?.cancel()
            homeJob = null
            loadHome(force = true, options = value)
            lastSearch?.let { search(it, value) }
        }
    }

    fun setSubmissionTitles(value: Boolean) = viewModelScope.launch { preferences.setSubmissionTitles(value) }
    fun setShowRatingBadges(value: Boolean) = viewModelScope.launch { preferences.setShowRatingBadges(value) }
    fun setPredictiveBackEnabled(value: Boolean) = viewModelScope.launch { preferences.setPredictiveBackEnabled(value) }

    private val _filterCatalog = MutableStateFlow(FilterCatalog())
    val filterCatalog = _filterCatalog.asStateFlow()
    private var filterCatalogJob: Job? = null

    fun loadFilterCatalog(force: Boolean = false) {
        if (filterCatalogJob?.isActive == true) {
            if (!force) return
            filterCatalogJob?.cancel()
        }
        filterCatalogJob = viewModelScope.launch {
            _filterCatalog.value = _filterCatalog.value.copy(error = null)
            _filterCatalog.value = repository.filterCatalog(force)
        }
    }

    val notificationsEnabled: StateFlow<Boolean> = preferences.notificationsEnabled.stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5_000),
        false,
    )

    private val _session = MutableStateFlow(
        if (repository.hasSession()) {
            accountSession(repository.currentUsername().orEmpty())
        } else {
            SessionState.LoggedOut
        },
    )
    val session: StateFlow<SessionState> = _session.asStateFlow()

    private val _home = MutableStateFlow(FeedUiState())
    val home: StateFlow<FeedUiState> = _home.asStateFlow()

    private val _browse = MutableStateFlow(FeedUiState())
    val browse: StateFlow<FeedUiState> = _browse.asStateFlow()

    private val _watch = MutableStateFlow(FeedUiState())
    val watch: StateFlow<FeedUiState> = _watch.asStateFlow()
    private val _watchTab = MutableStateFlow(WatchTab.ACTIVITY)
    val watchTab = _watchTab.asStateFlow()

    fun selectWatchTab(tab: WatchTab) {
        _watchTab.value = tab
    }

    private val _inbox = MutableStateFlow(InboxUiState())
    val inbox: StateFlow<InboxUiState> = _inbox.asStateFlow()

    private val _detail = MutableStateFlow(DetailUiState())
    val detail: StateFlow<DetailUiState> = _detail.asStateFlow()

    private val _journal = MutableStateFlow(JournalUiState())
    val journal: StateFlow<JournalUiState> = _journal.asStateFlow()

    private val _profile = MutableStateFlow(ProfileUiState())
    val profile: StateFlow<ProfileUiState> = _profile.asStateFlow()

    private val _profileFeed = MutableStateFlow(FeedUiState())
    val profileFeed: StateFlow<FeedUiState> = _profileFeed.asStateFlow()

    private val _selectedTab = MutableStateFlow(ProfileTab.ABOUT)
    val selectedTab: StateFlow<ProfileTab> = _selectedTab.asStateFlow()

    private val _watchList = MutableStateFlow(WatchListUiState())
    val watchList: StateFlow<WatchListUiState> = _watchList.asStateFlow()
    suspend fun loadUserAvatar(username: String): String = repository.userAvatar(username)

    suspend fun loadWatchListAvatar(user: WatchUser): String =
        repository.userAvatar(user.username, user.avatarUrl)
    private var watchListJob: Job? = null
    private var watchListOwner: String? = null

    fun loadWatchList(force: Boolean = false) {
        if (!repository.hasSession()) {
            _watchList.value = WatchListUiState(LoadState.Failed(AppError.SessionExpired))
            return
        }
        if (watchListJob?.isActive == true) return
        if (!force && watchListOwner == repository.currentUsername() &&
            _watchList.value.loadState is LoadState.Ready
        ) return
        watchListJob = viewModelScope.launch {
            _watchList.value = WatchListUiState(LoadState.Loading)
            val username = repository.currentUsername() ?: repository.detectCurrentUsername()
            watchListOwner = username
            _watchList.value = when (val result = username?.let { repository.watchList(it, WatchDirection.FOLLOWING) }) {
                null -> WatchListUiState(LoadState.Failed(AppError.SessionExpired))
                is RepoResult.Success -> WatchListUiState(LoadState.Ready(result.value))
                is RepoResult.Failure -> WatchListUiState(LoadState.Failed(result.error))
            }
        }
    }

    fun loadMoreWatchList() {
        if (watchListJob?.isActive == true) return
        val username = watchListOwner ?: return
        val page = (_watchList.value.loadState as? LoadState.Ready)?.value ?: return
        val next = page.nextUrl ?: return
        watchListJob = viewModelScope.launch {
            _watchList.value = _watchList.value.copy(loadingMore = true, pageError = null)
            when (val result = repository.watchList(
                username,
                WatchDirection.FOLLOWING,
                next,
            )) {
                is RepoResult.Success -> {
                    val combined = (page.items + result.value.items).distinctBy { it.username.lowercase() }
                    _watchList.value = WatchListUiState(
                        LoadState.Ready(result.value.copy(items = combined, nextUrl = result.value.nextUrl?.takeUnless { it == next })),
                    )
                }
                is RepoResult.Failure -> {
                    _events.tryEmit(AppEvent.ActionFailed)
                    _watchList.value = _watchList.value.copy(
                        loadingMore = false,
                        pageError = result.error,
                    )
                }
            }
        }
    }

    private val _events = MutableSharedFlow<AppEvent>(extraBufferCapacity = 4)
    val events = _events.asSharedFlow()

    private var homeJob: Job? = null
    private var browseJob: Job? = null
    private var profileJob: Job? = null
    private var journalJob: Job? = null
    private var detailJob: Job? = null
    private var profileFeedJob: Job? = null
    private var lastSearch: SearchQuery? = null

    fun loadHome(force: Boolean = false) = loadHome(force, feedOptions.value)

    private fun loadHome(force: Boolean, options: FeedOptions) {
        if (homeJob?.isActive == true || (!force && _home.value.loadState !is LoadState.Idle)) return
        homeJob = viewModelScope.launch {
            val previous = _home.value.loadState as? LoadState.Ready
            _home.value = _home.value.copy(
                loadState = previous ?: LoadState.Loading,
                refreshing = previous != null,
                loadingMore = false,
            )
            val (result, filters) = if (options.fields.isEmpty()) repository.home() to emptySet()
            else repository.browse(SearchQuery(), options)
            _home.value = when (result) {
                is RepoResult.Success -> FeedUiState(LoadState.Ready(result.value), serverFilters = filters)
                is RepoResult.Failure -> {
                    if (previous != null) _events.tryEmit(AppEvent.ActionFailed)
                    FeedUiState(previous ?: LoadState.Failed(result.error))
                }
            }
            refreshSession()
        }
    }

    fun loadMoreHome() {
        if (homeJob?.isActive == true) return
        val page = (_home.value.loadState as? LoadState.Ready)?.value ?: return
        if (page.nextUrl == null) return
        homeJob = loadMore(_home, page)
    }

    fun search(query: SearchQuery) = search(query, feedOptions.value)

    private fun search(query: SearchQuery, options: FeedOptions) {
        lastSearch = query
        browseJob?.cancel()
        browseJob = viewModelScope.launch {
            _browse.value = FeedUiState(LoadState.Loading)
            val (result, filters) = repository.browse(query, options)
            _browse.value = when (result) {
                is RepoResult.Success -> FeedUiState(LoadState.Ready(result.value), serverFilters = filters)
                is RepoResult.Failure -> FeedUiState(LoadState.Failed(result.error))
            }
        }
    }

    fun retrySearch() {
        lastSearch?.let(::search)
    }

    fun loadMoreBrowse() {
        if (browseJob?.isActive == true) return
        val page = (_browse.value.loadState as? LoadState.Ready)?.value ?: return
        if (page.nextUrl == null) return
        browseJob = loadMore(_browse, page)
    }

    private fun loadMore(
        state: MutableStateFlow<FeedUiState>,
        page: com.nickwoluff.fawoo.data.model.Paged<com.nickwoluff.fawoo.data.model.SubmissionCard>,
    ) = viewModelScope.launch {
        val next = page.nextUrl ?: return@launch
        state.value = state.value.copy(loadingMore = true, pageError = null)
        state.value = when (val result = repository.nextPage(next)) {
            is RepoResult.Success -> state.value.copy(
                loadingMore = false,
                loadState = LoadState.Ready(page.copy(
                    items = (page.items + result.value.items).distinctBy { it.id },
                    nextUrl = result.value.nextUrl?.takeUnless { it == next },
                )),
            )
            is RepoResult.Failure -> {
                _events.tryEmit(AppEvent.ActionFailed)
                state.value.copy(
                    loadState = LoadState.Ready(page),
                    loadingMore = false,
                    pageError = result.error,
                )
            }
        }
    }

    private var watchJob: Job? = null

    fun loadMoreWatch() {
        if (watchJob?.isActive == true) return
        val page = (_watch.value.loadState as? LoadState.Ready)?.value ?: return
        if (page.nextUrl != null) watchJob = loadMore(_watch, page)
    }

    private val _favorites = MutableStateFlow(FeedUiState())
    val favorites = _favorites.asStateFlow()
    private var favoritesJob: Job? = null
    private var favoritesOwner: String? = null

    fun loadFavorites(force: Boolean = false) {
        if (!repository.hasSession() || favoritesJob?.isActive == true) return
        if (!force && favoritesOwner != null && favoritesOwner == repository.currentUsername() &&
            _favorites.value.loadState is LoadState.Ready
        ) return
        favoritesJob = viewModelScope.launch {
            _favorites.value = FeedUiState(LoadState.Loading)
            val username = repository.currentUsername() ?: repository.detectCurrentUsername()
            favoritesOwner = username
            _favorites.value = when (val result = username?.let { repository.favorites(it) }) {
                null -> FeedUiState(LoadState.Failed(AppError.SessionExpired))
                is RepoResult.Success -> FeedUiState(LoadState.Ready(result.value))
                is RepoResult.Failure -> FeedUiState(LoadState.Failed(result.error))
            }
        }
    }

    fun loadMoreFavorites() {
        if (favoritesJob?.isActive == true) return
        val page = (_favorites.value.loadState as? LoadState.Ready)?.value ?: return
        if (page.nextUrl != null) favoritesJob = loadMore(_favorites, page)
    }

    fun loadWatch(force: Boolean = false) {
        if (!repository.hasSession()) {
            _watch.value = FeedUiState(LoadState.Failed(AppError.SessionExpired))
            return
        }
        if (!force && _watch.value.loadState !is LoadState.Idle) return
        if (watchJob?.isActive == true) return
        watchJob = viewModelScope.launch {
            _watch.value = FeedUiState(LoadState.Loading)
            _watch.value = when (val result = repository.watchFeed()) {
                is RepoResult.Success -> FeedUiState(LoadState.Ready(result.value))
                is RepoResult.Failure -> FeedUiState(LoadState.Failed(result.error))
            }
        }
    }

    private val inboxJobs = mutableMapOf<InboxTab, Job>()

    fun loadInbox(tab: InboxTab, force: Boolean = false) {
        if (!repository.hasSession() || inboxJobs[tab]?.isActive == true) return
        val state = _inbox.value
        val current = when (tab) {
            InboxTab.NOTIFICATIONS -> state.notifications
            InboxTab.NOTES -> state.notes
        }
        if (!force && current !is LoadState.Idle) return
        inboxJobs[tab] = viewModelScope.launch {
            when (tab) {
                InboxTab.NOTIFICATIONS -> {
                    _inbox.value = _inbox.value.copy(notifications = LoadState.Loading)
                    val notifications = when (val result = repository.notifications()) {
                        is RepoResult.Success -> LoadState.Ready(result.value)
                        is RepoResult.Failure -> LoadState.Failed(result.error)
                    }
                    _inbox.value = _inbox.value.copy(notifications = notifications)
                }
                InboxTab.NOTES -> {
                    _inbox.value = _inbox.value.copy(notes = LoadState.Loading)
                    val notes = when (val result = repository.notes()) {
                        is RepoResult.Success -> LoadState.Ready(result.value)
                        is RepoResult.Failure -> LoadState.Failed(result.error)
                    }
                    _inbox.value = _inbox.value.copy(notes = notes)
                }
            }
        }
    }

    fun openSubmission(id: String, force: Boolean = true) {
        if (!force && (_detail.value.loadState is LoadState.Ready || detailJob?.isActive == true)) return
        detailJob?.cancel()
        detailJob = viewModelScope.launch {
            _detail.value = DetailUiState(LoadState.Loading)
            _detail.value = when (val result = repository.submission(id)) {
                is RepoResult.Success -> DetailUiState(LoadState.Ready(result.value))
                is RepoResult.Failure -> DetailUiState(LoadState.Failed(result.error))
            }
        }
    }

    fun openJournal(id: String, force: Boolean = true) {
        if (!force && (_journal.value.loadState is LoadState.Ready || journalJob?.isActive == true)) return
        journalJob?.cancel()
        journalJob = viewModelScope.launch {
            _journal.value = JournalUiState(LoadState.Loading)
            _journal.value = when (val result = repository.journal(id)) {
                is RepoResult.Success -> JournalUiState(LoadState.Ready(result.value))
                is RepoResult.Failure -> JournalUiState(LoadState.Failed(result.error))
            }
        }
    }

    fun loadProfile(
        username: String? = null,
        force: Boolean = false,
        initialTab: ProfileTab = ProfileTab.ABOUT,
        galleryFolder: String? = null,
    ) {
        val target = username?.takeIf { it.isNotBlank() }
            ?: repository.currentUsername()
            ?: (session.value as? SessionState.LoggedIn)?.username?.takeIf { it.isNotBlank() }
        if (target == null) {
            if (session.value !is SessionState.LoggedIn || profileJob?.isActive == true) return
            profileJob = viewModelScope.launch {
                val detected = repository.detectCurrentUsername()
                if (detected == null) {
                    _profile.value = ProfileUiState(LoadState.Failed(AppError.SessionExpired), initialTab)
                } else {
                    refreshSession()
                    loadProfile(detected, force = true, initialTab = initialTab, galleryFolder = galleryFolder)
                }
            }
            return
        }
        val ready = (_profile.value.loadState as? LoadState.Ready)?.value
        if (ready?.profile?.username == target && !force) return
        if (profileJob?.isActive == true && !force) return
        if (_profile.value.loadState is LoadState.Idle || ready?.profile?.username != target) {
            _selectedTab.value = initialTab
            profileFolder = galleryFolder
            profileGalleryUrl = null
            profileScrapsUrl = null
            profileFavoritesUrl = null
            _profileFeed.value = FeedUiState()
        }
        if (!force && _profile.value.loadState !is LoadState.Idle &&
            _profile.value.loadState !is LoadState.Failed) return
        profileJob?.cancel()
        profileFeedJob?.cancel()
        profileJob = viewModelScope.launch {
            if (ready?.profile?.username != target) _profile.value = ProfileUiState(LoadState.Loading, _selectedTab.value)
            _profile.value = when (val result = repository.directory(target)) {
                is RepoResult.Success -> ProfileUiState(LoadState.Ready(result.value), _selectedTab.value)
                is RepoResult.Failure -> ProfileUiState(LoadState.Failed(result.error), _selectedTab.value)
            }
            refreshSession()
            selectProfileTab(_selectedTab.value)
        }
    }

    private var profileFolder: String? = null
    private var profileGalleryUrl: String? = null
    private var profileScrapsUrl: String? = null
    private var profileFavoritesUrl: String? = null

    fun loadMoreProfile() {
        if (profileFeedJob?.isActive == true || selectedTab.value == ProfileTab.JOURNALS) return
        val page = (_profileFeed.value.loadState as? LoadState.Ready)?.value ?: return
        val next = page.nextUrl ?: return
        val username = (_profile.value.loadState as? LoadState.Ready)?.value?.profile?.username ?: return
        val loader: suspend () -> RepoResult<com.nickwoluff.fawoo.data.model.Paged<com.nickwoluff.fawoo.data.model.SubmissionCard>> =
            when (selectedTab.value) {
                ProfileTab.GALLERY -> ({ repository.gallery(username, profileFolder, next) })
                ProfileTab.SCRAPS -> ({ repository.scraps(username, next) })
                ProfileTab.FAVORITES -> ({ repository.favorites(username, next) })
                else -> return
            }
        profileFeedJob = viewModelScope.launch {
            _profileFeed.value = _profileFeed.value.copy(loadingMore = true, pageError = null)
            _profileFeed.value = when (val result = loader()) {
                is RepoResult.Success -> {
                    val combined = page.copy(
                        items = (page.items + result.value.items).distinctBy { it.id },
                        nextUrl = result.value.nextUrl?.takeUnless { it == next },
                    )
                    when (selectedTab.value) {
                        ProfileTab.GALLERY -> profileGalleryUrl = combined.nextUrl
                        ProfileTab.SCRAPS -> profileScrapsUrl = combined.nextUrl
                        ProfileTab.FAVORITES -> profileFavoritesUrl = combined.nextUrl
                        else -> Unit
                    }
                    FeedUiState(LoadState.Ready(combined))
                }
                is RepoResult.Failure -> {
                    _events.tryEmit(AppEvent.ActionFailed)
                    _profileFeed.value.copy(
                        loadState = LoadState.Ready(page),
                        loadingMore = false,
                        pageError = result.error,
                    )
                }
            }
        }
    }

    fun selectProfileTab(tab: ProfileTab) {
        profileFeedJob?.cancel()
        _selectedTab.value = tab
        val page = (_profile.value.loadState as? LoadState.Ready)?.value ?: return
        when (tab) {
            ProfileTab.GALLERY -> loadProfileFeed {
                repository.gallery(page.profile.username, profileFolder, profileGalleryUrl)
            }
            ProfileTab.SCRAPS -> loadProfileFeed {
                repository.scraps(page.profile.username, profileScrapsUrl)
            }
            ProfileTab.FAVORITES -> loadProfileFeed {
                repository.favorites(page.profile.username, profileFavoritesUrl)
            }
            ProfileTab.JOURNALS -> loadProfileFeed { repository.journals(page.profile.username) }
            ProfileTab.ABOUT -> Unit
        }
    }

    fun toggleFavorite() {
        val detail = (_detail.value.loadState as? LoadState.Ready)?.value ?: return
        if (_detail.value.actionInProgress || (detail.favoriteUrl.isBlank() && detail.favoriteForm == null)) return
        val nextFavorite = !detail.isFavorite
        _detail.value = _detail.value.copy(
            loadState = LoadState.Ready(detail.copy(isFavorite = nextFavorite)),
            actionInProgress = true,
        )
        viewModelScope.launch {
            val success = repository.toggleFavorite(detail) is RepoResult.Success
            if (success) {
                val fresh = (repository.submission(detail.id) as? RepoResult.Success)?.value
                    ?.takeIf { it.isFavorite == nextFavorite }
                val current = (_detail.value.loadState as? LoadState.Ready)?.value
                if (current?.id == detail.id) _detail.value = _detail.value.copy(
                    loadState = LoadState.Ready(current.copy(
                        favoriteCount = fresh?.favoriteCount ?: current.favoriteCount,
                        favoriteUrl = fresh?.favoriteUrl.orEmpty(),
                        favoriteForm = fresh?.favoriteForm,
                    )),
                    actionInProgress = false,
                )
            } else {
                _detail.value = _detail.value.copy(
                    loadState = LoadState.Ready(detail),
                    actionInProgress = false,
                )
                _events.emit(AppEvent.ActionFailed)
            }
        }
    }

    private var watchAction: Job? = null

    fun toggleWatch() {
        val current = _profile.value
        val page = (current.loadState as? LoadState.Ready)?.value ?: return
        val profile = page.profile
        if (profile.watchUrl.isBlank() || watchAction?.isActive == true) return
        watchAction = viewModelScope.launch {
            if (repository.toggleWatch(profile.watchUrl) is RepoResult.Success) {
                when (val updated = repository.user(profile.username)) {
                    is RepoResult.Success -> {
                        _profile.value = _profile.value.copy(loadState = LoadState.Ready(page.copy(profile = updated.value)))
                    }
                    is RepoResult.Failure -> {
                        val changed = profile.copy(isWatched = !profile.isWatched, watchUrl = "")
                        _profile.value = _profile.value.copy(loadState = LoadState.Ready(page.copy(profile = changed)))
                        _events.emit(AppEvent.ActionFailed)
                    }
                }
            } else {
                _events.emit(AppEvent.ActionFailed)
            }
        }
    }

    fun postComment(text: String) {
        val detail = (_detail.value.loadState as? LoadState.Ready)?.value ?: return
        if (text.isBlank()) return
        viewModelScope.launch {
            _detail.value = _detail.value.copy(actionInProgress = true)
            if (repository.postComment(detail.commentAction, detail.commentFields, text) is RepoResult.Success) {
                val fresh = (repository.submission(detail.id) as? RepoResult.Success)?.value
                _detail.value = _detail.value.copy(
                    loadState = LoadState.Ready(detail.copy(
                        comments = fresh?.comments ?: detail.comments,
                        commentCount = fresh?.commentCount ?: detail.commentCount,
                        commentFields = fresh?.commentFields ?: detail.commentFields,
                    )),
                    actionInProgress = false,
                )
                _events.emit(AppEvent.CommentPosted)
            } else {
                _detail.value = _detail.value.copy(actionInProgress = false)
                _events.emit(AppEvent.ActionFailed)
            }
        }
    }

    private val _downloads = MutableStateFlow<Map<String, DownloadStatus>>(emptyMap())
    val downloads = _downloads.asStateFlow()

    fun download(url: String, name: String? = null) {
        if (url.isBlank()) return
        if (_downloads.value[url] is DownloadStatus.InProgress) return
        val initial = DownloadStatus.InProgress()
        _downloads.update { it - url + (url to initial) }
        viewModelScope.launch {
            val result = downloader.download(url, name) { bytes, total ->
                _downloads.update { it + (url to DownloadStatus.InProgress(bytes, total)) }
            }
            val completed = DownloadStatus.Finished(result.isSuccess)
            _downloads.update { it + (url to completed) }
            delay(4_000)
            _downloads.update { if (it[url] === completed) it - url else it }
        }
    }

    fun setThemeMode(mode: ThemeMode) = viewModelScope.launch {
        preferences.setThemeMode(mode)
    }

    fun setDynamicColor(enabled: Boolean) = viewModelScope.launch {
        preferences.setDynamicColor(enabled)
    }

    fun setAccent(accent: AccentColor) = viewModelScope.launch {
        preferences.setAccent(accent)
    }

    fun setPaletteStyle(style: PaletteStyle) = viewModelScope.launch {
        preferences.setPaletteStyle(style)
    }

    fun setLanguage(language: AppLanguage) {
        viewModelScope.launch {
            preferences.setLanguage(language)
            applyLanguage(language)
        }
    }

    fun setNotificationsEnabled(enabled: Boolean) = viewModelScope.launch {
        preferences.setNotificationsEnabled(enabled)
        if (enabled) NotificationWorker.schedule(context) else NotificationWorker.cancel(context)
    }

    fun loginCompleted(username: String?) {
        if (!username.isNullOrBlank()) repository.setCurrentUsername(username)
        refreshSession()
        resetAccountPages()
        loadHome(force = true)
    }

    private val _signingOut = MutableStateFlow(false)
    val signingOut = _signingOut.asStateFlow()

    fun logout() {
        if (_signingOut.value) return
        _signingOut.value = true
        viewModelScope.launch {
            try {
                resetAccountPages()
                repository.logout()
                _session.value = SessionState.LoggedOut
                NotificationWorker.cancel(context)
                val cookies = CookieManager.getInstance()
                suspendCancellableCoroutine { completion ->
                    cookies.removeAllCookies { completion.resume(Unit) }
                }
                cookies.flush()
                WebStorage.getInstance().deleteAllData()
                WebView(context).apply {
                    clearCache(true)
                    clearFormData()
                    clearHistory()
                    destroy()
                }
                CacheCategory.entries.forEach { cacheStorage.clear(it) }
            } catch (cancelled: kotlinx.coroutines.CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                _events.tryEmit(AppEvent.ActionFailed)
            } finally {
                _signingOut.value = false
                loadHome(force = true)
            }
        }
    }

    private fun resetAccountPages() {
        homeJob?.cancel()
        homeJob = null
        browseJob?.cancel()
        browseJob = null
        lastSearch = null
        profileJob?.cancel()
        profileJob = null
        profileFeedJob?.cancel()
        favoritesJob?.cancel()
        favoritesJob = null
        favoritesOwner = null
        watchJob?.cancel()
        watchJob = null
        watchListJob?.cancel()
        watchListJob = null
        watchListOwner = null
        _watchList.value = WatchListUiState()
        inboxJobs.values.forEach { it.cancel() }
        inboxJobs.clear()
        _selectedTab.value = ProfileTab.ABOUT
        _home.value = FeedUiState()
        _browse.value = FeedUiState()
        _watch.value = FeedUiState()
        _watchTab.value = WatchTab.ACTIVITY
        _inbox.value = InboxUiState()
        _profile.value = ProfileUiState()
        _profileFeed.value = FeedUiState()
        _favorites.value = FeedUiState()
    }

    fun applyLanguage(language: AppLanguage) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return
        val locale = when (language) {
            AppLanguage.SYSTEM -> LocaleList.getEmptyLocaleList()
            AppLanguage.CHINESE -> LocaleList.forLanguageTags("zh-CN")
            AppLanguage.ENGLISH -> LocaleList.forLanguageTags("en")
        }
        context.getSystemService(android.app.LocaleManager::class.java)
            ?.applicationLocales = locale
    }

    private fun refreshSession() {
        _session.value = if (repository.hasSession()) {
            val username = repository.currentUsername()
                ?: (session.value as? SessionState.LoggedIn)?.username
                ?: ""
            accountSession(username)
        } else {
            SessionState.LoggedOut
        }
    }

    private fun accountSession(username: String) = SessionState.LoggedIn(
        username, repository.currentAvatarUrl(), repository.currentDisplayName(), repository.currentHasFaPlus(),
    )

    private fun loadProfileFeed(
        loader: suspend () -> RepoResult<com.nickwoluff.fawoo.data.model.Paged<com.nickwoluff.fawoo.data.model.SubmissionCard>>,
    ) {
        profileFeedJob = viewModelScope.launch {
            _profileFeed.value = FeedUiState(LoadState.Loading)
            _profileFeed.value = when (val result = loader()) {
                is RepoResult.Success -> FeedUiState(LoadState.Ready(result.value))
                is RepoResult.Failure -> FeedUiState(LoadState.Failed(result.error))
            }
        }
    }
}
