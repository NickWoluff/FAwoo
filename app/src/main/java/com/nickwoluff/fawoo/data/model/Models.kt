package com.nickwoluff.fawoo.data.model

import kotlinx.serialization.Serializable

@Serializable
enum class ContentRating { GENERAL, MATURE, ADULT }

@Serializable
enum class SubmissionKind { IMAGE, TEXT, AUDIO, VIDEO, OTHER }

@Serializable
data class Paged<T>(
    val items: List<T>,
    val nextUrl: String? = null,
)

@Serializable
data class SubmissionCard(
    val id: String,
    val title: String,
    val author: String,
    val rating: ContentRating,
    val kind: SubmissionKind,
    val thumbnailUrl: String,
    val pageUrl: String,
    val thumbnailAspectRatio: Float? = null,
    val tags: List<String> = emptyList(),
    val category: String = "",
    val species: String = "",
    val gender: String = "",
    val type: String = "",
)

enum class FilterField { TYPE, CATEGORY, SPECIES, GENDER }

data class FilterChoice(val value: String, val label: String, val group: String = "")

data class FilterMenu(val choices: List<FilterChoice>)

data class FilterCatalog(
    val menus: Map<FilterField, FilterMenu> = emptyMap(),
    val error: AppError? = null,
)

data class SearchFilterForm(
    val action: String,
    val controls: Map<FilterField, Pair<String, List<FilterChoice>>>,
    val defaults: List<FormField> = emptyList(),
)

@Serializable
data class SearchQuery(
    val text: String = "",
)

@Serializable
data class FormField(
    val name: String,
    val value: String,
)

@Serializable
data class FavoriteForm(val action: String, val fields: List<FormField>)

@Serializable
data class SubmissionDetail(
    val id: String,
    val title: String,
    val author: String,
    val authorUrl: String,
    val avatarUrl: String,
    val postedAt: String,
    val descriptionHtml: String,
    val rating: ContentRating,
    val kind: SubmissionKind,
    val mediaUrl: String,
    val previewUrl: String,
    val downloadUrl: String,
    val favoriteUrl: String,
    val isFavorite: Boolean,
    val views: String,
    val commentCount: String,
    val favoriteCount: String,
    val comments: List<CommentItem>,
    val commentAction: String,
    val commentFields: List<FormField>,
    val metadata: List<SubmissionMetadata> = emptyList(),
    val keywords: List<String> = emptyList(),
    val folders: List<SubmissionFolder> = emptyList(),
    val related: List<SubmissionCard> = emptyList(),
    val mediaHtml: String = "",
    val favoriteForm: FavoriteForm? = null,
    val authorUsername: String = "",
    val authorHasFaPlus: Boolean = false,
)

@Serializable
data class SubmissionMetadata(val label: String, val value: String)

@Serializable
data class SubmissionFolder(val name: String, val url: String)

@Serializable
data class CommentItem(
    val id: String,
    val author: String,
    val avatarUrl: String,
    val postedAt: String,
    val bodyHtml: String,
    val depth: Int = 0,
    val authorHasFaPlus: Boolean = false,
)

@Serializable
data class UserProfile(
    val username: String,
    val displayName: String,
    val avatarUrl: String,
    val bannerUrl: String,
    val title: String,
    val profileHtml: String,
    val joinDate: String,
    val views: String,
    val submissions: String,
    val favorites: String,
    val watching: String,
    val watchedBy: String,
    val watchUrl: String,
    val isWatched: Boolean,
    val contacts: List<ProfileLink> = emptyList(),
    val commissionStatus: String = "",
    val messageUrl: String = "",
    val joinedAtEpochSeconds: Long? = null,
    val commentsReceived: String = "",
    val commentsPosted: String = "",
    val journals: String = "",
    val personalDetails: List<SubmissionMetadata> = emptyList(),
    val hasFaPlus: Boolean = false,
    val mobileBannerUrl: String = "",
)

@Serializable
data class WatchUser(val username: String, val displayName: String, val avatarUrl: String, val hasFaPlus: Boolean = false)

enum class WatchDirection(val path: String) { FOLLOWERS("to"), FOLLOWING("by") }

data class WatchListUiState(
    val loadState: LoadState<Paged<WatchUser>> = LoadState.Idle,
    val loadingMore: Boolean = false,
    val pageError: AppError? = null,
)

enum class WatchTab { ACTIVITY, LIST }

enum class InboxTab { NOTIFICATIONS, NOTES }

@Serializable
data class ProfileLink(val label: String, val url: String)

@Serializable
data class JournalDetail(
    val id: String,
    val title: String,
    val author: String,
    val authorUrl: String,
    val avatarUrl: String,
    val postedAt: String,
    val bodyHtml: String,
    val comments: List<CommentItem>,
    val authorHasFaPlus: Boolean = false,
)

@Serializable
data class NotificationItem(
    val id: String,
    val title: String,
    val summary: String,
    val url: String,
    val kind: String,
    val timestamp: String = "",
    val titleHasFaPlus: Boolean = false,
    val username: String = "",
    val avatarUrl: String = "",
)

@Serializable
data class NoteItem(
    val id: String,
    val subject: String,
    val sender: String,
    val preview: String,
    val url: String,
    val senderHasFaPlus: Boolean = false,
    val username: String = "",
    val avatarUrl: String = "",
)

data class NoteDetail(
    val subject: String,
    val sender: String,
    val bodyHtml: String,
    val username: String,
    val avatarUrl: String,
)

@Serializable
data class DirectoryPage(
    val profile: UserProfile,
    val submissions: Paged<SubmissionCard>,
    val recentFollowers: List<WatchUser> = emptyList(),
    val recentlyWatched: List<WatchUser> = emptyList(),
)

@Serializable
sealed interface SessionState {
    @Serializable
    data object LoggedOut : SessionState

    @Serializable
    data class LoggedIn(
        val username: String,
        val avatarUrl: String = "",
        val displayName: String = "",
        val hasFaPlus: Boolean = false,
    ) : SessionState
}

data class SiteNews(val text: String, val url: String, val pageUrl: String)

sealed interface AppError {
    data object Offline : AppError
    data object SessionExpired : AppError
    data object SubmissionMembersOnly : AppError
    data object RateLimited : AppError
    data class ChallengeRequired(val url: String) : AppError
    data class ParserChanged(val url: String) : AppError
    data class Network(val message: String) : AppError
    data class Unknown(val message: String) : AppError
}

sealed interface LoadState<out T> {
    data object Idle : LoadState<Nothing>
    data object Loading : LoadState<Nothing>
    data class Ready<T>(val value: T) : LoadState<T>
    data class Failed(val error: AppError) : LoadState<Nothing>
}

sealed interface RepoResult<out T> {
    data class Success<T>(val value: T) : RepoResult<T>
    data class Failure(val error: AppError) : RepoResult<Nothing>
}

data class FeedUiState(
    val loadState: LoadState<Paged<SubmissionCard>> = LoadState.Idle,
    val refreshing: Boolean = false,
    val loadingMore: Boolean = false,
    val serverFilters: Set<FilterField> = emptySet(),
    val pageError: AppError? = null,
)

data class DetailUiState(
    val loadState: LoadState<SubmissionDetail> = LoadState.Idle,
    val actionInProgress: Boolean = false,
)

data class JournalUiState(
    val loadState: LoadState<JournalDetail> = LoadState.Idle,
)

data class ProfileUiState(
    val loadState: LoadState<DirectoryPage> = LoadState.Idle,
    val selectedTab: ProfileTab = ProfileTab.ABOUT,
)

@Serializable
enum class ProfileTab { ABOUT, GALLERY, SCRAPS, FAVORITES, JOURNALS }

data class InboxUiState(
    val notifications: LoadState<List<NotificationItem>> = LoadState.Idle,
    val notes: LoadState<List<NoteItem>> = LoadState.Idle,
)
