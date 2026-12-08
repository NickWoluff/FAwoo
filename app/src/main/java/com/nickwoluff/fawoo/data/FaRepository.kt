package com.nickwoluff.fawoo.data

import android.util.Log
import android.os.SystemClock
import com.nickwoluff.fawoo.data.local.CachedPageEntity
import com.nickwoluff.fawoo.data.local.CacheStorage
import com.nickwoluff.fawoo.data.model.AppError
import com.nickwoluff.fawoo.data.model.ContentRating
import com.nickwoluff.fawoo.data.model.DirectoryPage
import com.nickwoluff.fawoo.data.model.JournalDetail
import com.nickwoluff.fawoo.data.model.NoteItem
import com.nickwoluff.fawoo.data.model.NoteDetail
import com.nickwoluff.fawoo.data.model.NotificationItem
import com.nickwoluff.fawoo.data.model.Paged
import com.nickwoluff.fawoo.data.model.RepoResult
import com.nickwoluff.fawoo.data.model.SearchQuery
import com.nickwoluff.fawoo.data.model.SiteNews
import com.nickwoluff.fawoo.data.model.SearchFilterForm
import com.nickwoluff.fawoo.data.preferences.FeedOptions
import okhttp3.HttpUrl.Companion.toHttpUrl
import com.nickwoluff.fawoo.data.model.FilterField
import com.nickwoluff.fawoo.data.model.FilterCatalog
import com.nickwoluff.fawoo.data.model.FilterMenu
import com.nickwoluff.fawoo.data.model.FormField
import com.nickwoluff.fawoo.data.model.SubmissionCard
import com.nickwoluff.fawoo.data.model.SubmissionDetail
import com.nickwoluff.fawoo.data.model.UserProfile
import com.nickwoluff.fawoo.data.model.WatchDirection
import com.nickwoluff.fawoo.data.model.WatchUser
import com.nickwoluff.fawoo.data.network.CookieStore
import com.nickwoluff.fawoo.data.network.FaHttpClient
import com.nickwoluff.fawoo.data.network.FaHttpResponse
import com.nickwoluff.fawoo.data.network.FaOfflineException
import com.nickwoluff.fawoo.data.network.FaRateLimitedException
import com.nickwoluff.fawoo.data.network.FaNewsDismissal
import com.nickwoluff.fawoo.data.parser.FaParser
import com.nickwoluff.fawoo.data.parser.ParserDriftException
import java.net.URLEncoder
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import org.jsoup.Jsoup

@Singleton
class FaRepository @Inject constructor(
    private val http: FaHttpClient,
    private val parser: FaParser,
    private val cache: CacheStorage,
    private val cookieStore: CookieStore,
    private val newsDismissal: FaNewsDismissal,
) {
    private val newsLock = Any()
    private var newsRevision = 0L
    private var newestNewsResponse = 0L
    private val _siteNews = MutableStateFlow<SiteNews?>(null)
    val siteNews = _siteNews.asStateFlow()
    private val avatarLookup = Mutex()
    private val avatarRetryAfter = mutableMapOf<String, Long>()

    fun hasSession(): Boolean = cookieStore.hasSession()

    fun currentAvatarUrl(): String = cookieStore.currentAvatarUrl()

    fun currentDisplayName(): String = cookieStore.currentDisplayName()

    fun currentHasFaPlus(): Boolean = cookieStore.currentHasFaPlus()

    fun currentUsername(): String? = cookieStore.currentUsername()

    fun setCurrentUsername(username: String?) = cookieStore.setCurrentUsername(username)

    fun logout() {
        synchronized(newsLock) {
            newestNewsResponse = ++newsRevision
            _siteNews.value = null
        }
        cookieStore.clear()
    }

    suspend fun dismissNews(news: SiteNews): Boolean {
        if (!newsDismissal.dismiss(news)) return false
        synchronized(newsLock) {
            newestNewsResponse = ++newsRevision
            if (_siteNews.value?.url == news.url && _siteNews.value?.text == news.text) {
                _siteNews.value = null
            }
        }
        return true
    }

    suspend fun filterCatalog(force: Boolean = false): FilterCatalog {
        val sources = listOf("/browse/" to "browse-filter-catalog", "/search/" to "search-filter-catalog")
        val cachedPages = sources.map { (_, key) -> cache.get(key) }
        val now = System.currentTimeMillis()
        val freshMenus = sources.zip(cachedPages).reversed().flatMap { (source, cached) ->
            if (cached != null && now - cached.updatedAt < FILTER_CATALOG_MAX_AGE_MS) {
                parser.parseFilterCatalog(cached.payload, http.absoluteUrl(source.first)).entries
            } else emptySet()
        }.associate { it.key to it.value }
        if (!force && freshMenus.size == FilterField.entries.size) return FilterCatalog(freshMenus)

        val menus = mutableMapOf<FilterField, FilterMenu>()
        var error: AppError? = null
        for ((path, key) in sources) {
            when (val response = fetchParsed(path, key) { html, url ->
                parser.parseFilterCatalog(html, url).ifEmpty {
                    throw ParserDriftException("No readable filter controls")
                }
            }) {
                is RepoResult.Success -> response.value.forEach { (field, menu) -> menus.putIfAbsent(field, menu) }
                is RepoResult.Failure -> {
                    if (error == null || response.error is AppError.ChallengeRequired) error = response.error
                    // 两个表单使用同一站点会话。已知受阻时保留缓存，不再请求另一张验证页。
                    if (response.error is AppError.ChallengeRequired || response.error == AppError.Offline ||
                        response.error == AppError.RateLimited
                    ) break
                }
            }
            if (menus.size == FilterField.entries.size) return FilterCatalog(menus)
        }
        sources.zip(cachedPages).forEach { (source, cached) ->
            if (cached != null) {
                parser.parseFilterCatalog(cached.payload, http.absoluteUrl(source.first)).forEach { (field, menu) ->
                    menus.putIfAbsent(field, menu)
                }
            }
        }
        return FilterCatalog(
            menus,
            if (menus.size == FilterField.entries.size) null
            else error ?: AppError.ParserChanged(http.absoluteUrl("/browse/")),
        )
    }

    suspend fun home(): RepoResult<Paged<SubmissionCard>> =
        fetchParsed("/", "home") { html, url -> parser.parseFeed(html, url) }

    suspend fun browse(
        query: SearchQuery,
        options: FeedOptions,
    ): Pair<RepoResult<Paged<SubmissionCard>>, Set<FilterField>> {
        val form = if (options.fields.isEmpty()) null else filterForm(search = query.text.isNotBlank())
        val selections = options.fields.mapNotNull { (field, selected) ->
            val (name, choices) = form?.controls?.get(field) ?: return@mapNotNull null
            val choice = choices.firstOrNull { option ->
                option.label.equals(selected, true) || option.value == selected ||
                    (field == FilterField.TYPE && options.matchesType(selected, option.label))
            }
                ?: return@mapNotNull null
            field to FormField(name, choice.value)
        }.toMap()
        val path = when {
            form != null && selections.isNotEmpty() -> form.action.toHttpUrl().newBuilder()
                .apply {
                    form.defaults.forEach { setQueryParameter(it.name, it.value) }
                    if (query.text.isNotBlank()) {
                        setQueryParameter("q", query.text)
                        setQueryParameter("order-by", "date")
                        setQueryParameter("order-direction", "desc")
                    }
                    selections.values.forEach { setQueryParameter(it.name, it.value) }
                }
                .build().toString()
            query.text.isNotBlank() -> buildSearchUrl(query)
            else -> "/browse/"
        }
        val result = fetchParsed(path, "browse:$path", parse = parser::parseFeed)
        return result to selections.keys
    }

    private suspend fun filterForm(search: Boolean): SearchFilterForm? {
        val path = if (search) "/search/" else "/browse/"
        val key = if (search) "search-filter-catalog" else "browse-filter-catalog"
        val parse = if (search) parser::parseSearchFilterForm else parser::parseBrowseFilterForm
        val cached = cache.get(key)
        if (cached != null && System.currentTimeMillis() - cached.updatedAt < FILTER_CATALOG_MAX_AGE_MS) {
            parse(cached.payload, http.absoluteUrl(path))?.let { return it }
        }
        val result = fetchParsed(path, key) { html, url ->
            parse(html, url) ?: throw ParserDriftException("Filter form missing")
        }
        return (result as? RepoResult.Success)?.value
            ?: cached?.let { parse(it.payload, http.absoluteUrl(path)) }
    }

    suspend fun nextPage(url: String): RepoResult<Paged<SubmissionCard>> =
        fetchParsed(url, "page:${url.hashCode()}") { html, finalUrl -> parser.parseFeed(html, finalUrl) }

    suspend fun watchFeed(): RepoResult<Paged<SubmissionCard>> =
        fetchParsed("/msg/submissions/", "watch", requireSession = true) { html, url ->
            parser.parseFeed(html, url)
        }

    suspend fun submission(id: String): RepoResult<SubmissionDetail> =
        fetchParsed("/view/$id/", "submission:$id", checkSubmissionVisibility = true, onFresh = { detail ->
            storeAvatar(detail.authorUsername, detail.avatarUrl)
        }) { html, url ->
            parser.parseSubmission(html, id, url)
        }

    suspend fun user(username: String): RepoResult<UserProfile> =
        fetchParsed("/user/$username/", "user:$username", onFresh = { profile ->
            storeAvatar(profile.username, profile.avatarUrl)
        }) { html, url ->
            parser.parseUser(html, username, url)
        }

    suspend fun userAvatar(username: String, listedUrl: String = ""): String {
        if (!username.matches(Regex("[A-Za-z0-9_~.-]+")) || username == "." || username == "..") return listedUrl
        val key = avatarKey(username)
        cache.get(key)?.let { return it.payload }
        if (listedUrl.isNotBlank()) {
            cache.store(CachedPageEntity(key, listedUrl, System.currentTimeMillis()), onlyIfAbsent = true)
            return cache.get(key)?.payload ?: listedUrl
        }
        return avatarLookup.withLock {
            cache.get(key)?.let { return@withLock it.payload }
            val url = http.absoluteUrl("/user/$username/")
            val cached = cache.get("user:$username")?.let { page ->
                runCatching { parser.parseUser(page.payload, username, url) }.getOrNull()?.avatarUrl
            }
            val avatar = cached?.takeIf(String::isNotBlank)
                ?: run {
                    val now = SystemClock.elapsedRealtime()
                    avatarRetryAfter.entries.removeAll { it.value <= now }
                    if (key in avatarRetryAfter) return@withLock ""
                    avatarRetryAfter[key] = now + AVATAR_RETRY_INTERVAL_MS
                    when (val result = user(username)) {
                        is RepoResult.Success -> {
                            avatarRetryAfter.remove(key)
                            result.value.avatarUrl
                        }
                        is RepoResult.Failure -> {
                            avatarRetryAfter[key] = SystemClock.elapsedRealtime() + AVATAR_RETRY_INTERVAL_MS
                            return@withLock ""
                        }
                    }
                }
            cache.store(CachedPageEntity(key, avatar, System.currentTimeMillis()), onlyIfAbsent = true)
            cache.get(key)?.payload ?: avatar
        }
    }

    private fun avatarKey(username: String) = "avatar:${username.lowercase()}"

    fun observeUserAvatar(username: String) = cache.observeAvatar(avatarKey(username))

    private suspend fun storeAvatar(username: String, url: String) {
        if (username.isBlank() || url.isBlank()) return
        val key = avatarKey(username)
        if (cache.get(key)?.payload != url) cache.store(CachedPageEntity(key, url, System.currentTimeMillis()))
    }

    suspend fun watchList(username: String, direction: WatchDirection, pageUrl: String? = null): RepoResult<Paged<WatchUser>> {
        val path = pageUrl ?: "/watchlist/${direction.path}/$username/"
        return fetchParsed(path, "watchlist:$username:${direction.path}:$path") { html, url ->
            parser.parseWatchList(html, url)
        }
    }

    suspend fun directory(username: String): RepoResult<DirectoryPage> {
        val result = fetchParsed("/user/$username/", "user:$username", onFresh = { page ->
            storeAvatar(page.profile.username, page.profile.avatarUrl)
        }) { html, url ->
            val profile = parser.parseUser(html, username, url)
            if (hasSession() && profile.username.equals(currentUsername(), ignoreCase = true)) {
                if (profile.displayName.isNotBlank()) cookieStore.setCurrentDisplayName(profile.displayName)
                if (profile.avatarUrl.isNotBlank()) cookieStore.setCurrentAvatarUrl(profile.avatarUrl)
            }
            val preview = parser.parseProfilePreview(html, url)
            DirectoryPage(
                profile, preview,
                recentFollowers = parser.parseRecentWatchUsers(html, url, followers = true),
                recentlyWatched = parser.parseRecentWatchUsers(html, url, followers = false),
            )
        }
        val page = (result as? RepoResult.Success)?.value ?: return result
        if (page.submissions.items.isNotEmpty() || page.profile.submissions == "0") return result
        val ownGallery = (gallery(username) as? RepoResult.Success)?.value ?: return result
        return RepoResult.Success(page.copy(submissions = Paged(ownGallery.items.take(12))))
    }

    suspend fun gallery(
        username: String,
        folder: String? = null,
        pageUrl: String? = null,
    ): RepoResult<Paged<SubmissionCard>> {
        val path = pageUrl ?: ("/gallery/$username/" + if (folder == null) "" else "folder/$folder/")
        return fetchParsed(path, "gallery:$username:$folder:$path") { html, url ->
            parser.parseFeed(html, url)
        }
    }

    suspend fun scraps(username: String, pageUrl: String? = null): RepoResult<Paged<SubmissionCard>> =
        fetchParsed(pageUrl ?: "/scraps/$username/", listOf("scraps", username, pageUrl ?: "first").joinToString(":")) { html, url ->
            parser.parseFeed(html, url)
        }

    suspend fun favorites(username: String, pageUrl: String? = null): RepoResult<Paged<SubmissionCard>> =
        fetchParsed(pageUrl ?: "/favorites/$username/", listOf("favorites", username, pageUrl ?: "first").joinToString(":")) { html, url ->
            parser.parseFeed(html, url)
        }

    suspend fun journals(username: String): RepoResult<Paged<SubmissionCard>> =
        fetchParsed("/journals/$username/", "journals:$username") { html, url ->
            val links = org.jsoup.Jsoup.parse(html, url)
                .select("a[href^=/journal/]")
                .distinctBy { it.attr("href") }
                .mapNotNull { link ->
                    val journalUrl = http.absoluteUrl(link.attr("href"), url)
                    val id = Regex("""/journal/(\d+)""").find(journalUrl)?.groupValues?.getOrNull(1)
                        ?: return@mapNotNull null
                    SubmissionCard(
                        id = id,
                        title = link.text().trim().ifBlank { "Journal" },
                        author = username,
                        rating = ContentRating.GENERAL,
                        kind = com.nickwoluff.fawoo.data.model.SubmissionKind.TEXT,
                        thumbnailUrl = "",
                        pageUrl = journalUrl,
                    )
                }
            Paged(links)
        }

    suspend fun journal(id: String): RepoResult<JournalDetail> =
        fetchParsed("/journal/$id/", "journal:$id") { html, url ->
            parser.parseJournal(html, id, url)
        }

    suspend fun notifications(): RepoResult<List<NotificationItem>> =
        fetchParsed("/msg/others/", "activity-notifications", requireSession = true) { html, url ->
            parser.parseNotifications(html, url, currentUsername().orEmpty())
        }

    suspend fun submissionNotifications(): RepoResult<List<NotificationItem>> =
        fetchParsed("/msg/submissions/", "notifications", requireSession = true, parse = { html, url ->
            parser.parseNotifications(html, url)
        })

    suspend fun notes(): RepoResult<List<NoteItem>> =
        fetchParsed("/msg/pms/", "notes", requireSession = true) { html, url ->
            parser.parseNotes(html, url)
        }

    suspend fun note(path: String): RepoResult<NoteDetail> =
        fetchParsed(path, cacheKey = null, requireSession = true, onFresh = { note ->
            storeAvatar(note.username, note.avatarUrl)
        }, parse = parser::parseNote)

    suspend fun toggleFavorite(detail: SubmissionDetail): RepoResult<Unit> {
        val form = detail.favoriteForm
        if (form == null) return mutate(detail.favoriteUrl)
        if (!hasSession()) return RepoResult.Failure(AppError.SessionExpired)
        return mutationResult(safePost(form.action, form.fields.associate { it.name to it.value }))
    }

    suspend fun toggleWatch(url: String): RepoResult<Unit> =
        mutate(url)

    suspend fun postComment(
        action: String,
        hiddenFields: List<com.nickwoluff.fawoo.data.model.FormField>,
        text: String,
        replyTo: String? = null,
    ): RepoResult<Unit> {
        val fields = linkedMapOf<String, String>().apply {
            hiddenFields.forEach { put(it.name, it.value) }
            put("action", "reply")
            if (!replyTo.isNullOrBlank()) put("replyto", replyTo)
            put("reply", text)
            put("submit", "Post Comment")
        }
        return when (val response = safePost(action, fields)) {
            is RepoResult.Failure -> response
            is RepoResult.Success -> {
                if (response.value.statusCode in 200..399) RepoResult.Success(Unit)
                else RepoResult.Failure(AppError.Network("HTTP ${response.value.statusCode}"))
            }
        }
    }

    suspend fun detectCurrentUsername(): String? {
        currentUsername()?.let { return it }
        val result = fetchParsed("/", "session-user", requireSession = true) { html, _ ->
            parser.parseCurrentUsername(html)
        }
        return (result as? RepoResult.Success)?.value?.also { cookieStore.setCurrentUsername(it) }
    }

    private suspend fun mutate(pathOrUrl: String): RepoResult<Unit> {
        if (!hasSession()) return RepoResult.Failure(AppError.SessionExpired)
        return mutationResult(safeGet(pathOrUrl))
    }

    private fun mutationResult(response: RepoResult<FaHttpResponse>): RepoResult<Unit> =
        when (response) {
            is RepoResult.Failure -> response
            is RepoResult.Success -> {
                val value = response.value
                when {
                    value.isCloudflareChallenge -> RepoResult.Failure(AppError.ChallengeRequired(value.finalUrl))
                    parser.isLoginPage(value.body) -> RepoResult.Failure(AppError.SessionExpired)
                    value.statusCode in 200..399 -> RepoResult.Success(Unit)
                    else -> RepoResult.Failure(AppError.Network("HTTP ${value.statusCode}"))
                }
            }
        }

    private suspend fun <T> fetchParsed(
        pathOrUrl: String,
        cacheKey: String?,
        requireSession: Boolean = false,
        checkSubmissionVisibility: Boolean = false,
        onFresh: suspend (T) -> Unit = {},
        parse: (String, String) -> T,
    ): RepoResult<T> {
        if (requireSession && !hasSession()) return RepoResult.Failure(AppError.SessionExpired)
        val requestRevision = synchronized(newsLock) { ++newsRevision }
        val response = when (val result = safeGet(pathOrUrl)) {
            is RepoResult.Failure -> {
                val cached = cacheKey?.let { cache.get(it) } ?: return result
                val cachedUrl = http.absoluteUrl(pathOrUrl)
                return runCatching { parse(cached.payload, cachedUrl) }
                    .fold(
                        onSuccess = { RepoResult.Success(it) },
                        onFailure = { RepoResult.Failure(AppError.ParserChanged(cachedUrl)) },
                    )
            }
            is RepoResult.Success -> result.value
        }

        if (response.isCloudflareChallenge) {
            return RepoResult.Failure(AppError.ChallengeRequired(response.finalUrl))
        }
        val document = if (response.statusCode in 200..299 || (checkSubmissionVisibility && response.statusCode == 403)) {
            Jsoup.parse(response.body, response.finalUrl)
        } else null
        when {
            checkSubmissionVisibility && document != null && parser.isMembersOnlySubmission(document) ->
                return RepoResult.Failure(if (hasSession()) AppError.SessionExpired else AppError.SubmissionMembersOnly)
            response.statusCode == 404 ->
                return RepoResult.Failure(AppError.Network("404"))
            response.statusCode !in 200..299 || document == null ->
                return RepoResult.Failure(AppError.Network("HTTP ${response.statusCode}"))
            (requireSession || checkSubmissionVisibility) && parser.isLoginPage(document) ->
                return RepoResult.Failure(AppError.SessionExpired)
        }

        if (document.selectFirst("nav, #site-header, #main-window") != null && !parser.isLoginPage(document)) {
            val news = parser.readSiteNews(document, response.finalUrl)
            synchronized(newsLock) {
                if (requestRevision > newestNewsResponse) {
                    newestNewsResponse = requestRevision
                    _siteNews.value = news
                }
            }
        }
        if (hasSession()) parser.parseAccount(document, response.finalUrl)?.let { account ->
            if (cookieStore.currentUsername() != account.username) cookieStore.setCurrentUsername(account.username)
            if (account.avatarUrl.isNotBlank()) cookieStore.setCurrentAvatarUrl(account.avatarUrl)
            if (account.displayName.isNotBlank()) cookieStore.setCurrentDisplayName(account.displayName)
            cookieStore.setCurrentHasFaPlus(account.hasFaPlus)
        }
        return try {
            val parsed = parse(response.body, response.finalUrl)
            if (cacheKey != null) cache.store(CachedPageEntity(cacheKey, response.body, System.currentTimeMillis()))
            onFresh(parsed)
            RepoResult.Success(parsed)
        } catch (error: ParserDriftException) {
            RepoResult.Failure(AppError.ParserChanged(response.finalUrl))
        } catch (error: kotlinx.coroutines.CancellationException) {
            throw error
        } catch (error: Exception) {
            RepoResult.Failure(AppError.Unknown(error.message.orEmpty()))
        }
    }

    private suspend fun safeGet(pathOrUrl: String): RepoResult<FaHttpResponse> =
        try {
            RepoResult.Success(http.get(pathOrUrl))
        } catch (_: FaOfflineException) {
            RepoResult.Failure(AppError.Offline)
        } catch (_: FaRateLimitedException) {
            RepoResult.Failure(AppError.RateLimited)
        } catch (error: kotlinx.coroutines.CancellationException) {
            throw error
        } catch (error: Exception) {
            Log.w(LOG_TAG, "Fur Affinity GET failed: ${pathOrUrl.substringBefore('?')}", error)
            RepoResult.Failure(AppError.Network(error.message.orEmpty()))
        }

    private suspend fun safePost(
        pathOrUrl: String,
        fields: Map<String, String>,
    ): RepoResult<FaHttpResponse> =
        try {
            RepoResult.Success(http.post(pathOrUrl, fields))
        } catch (_: FaOfflineException) {
            RepoResult.Failure(AppError.Offline)
        } catch (_: FaRateLimitedException) {
            RepoResult.Failure(AppError.RateLimited)
        } catch (error: kotlinx.coroutines.CancellationException) {
            throw error
        } catch (error: Exception) {
            Log.w(LOG_TAG, "Fur Affinity POST failed: ${pathOrUrl.substringBefore('?')}", error)
            RepoResult.Failure(AppError.Network(error.message.orEmpty()))
        }

    private fun buildSearchUrl(query: SearchQuery): String {
        val encoded = URLEncoder.encode(query.text, "UTF-8")
        return "/search/?q=$encoded&order-by=date&order-direction=desc"
    }

    private companion object {
        const val FILTER_CATALOG_MAX_AGE_MS = 86_400_000L
        const val AVATAR_RETRY_INTERVAL_MS = 60_000L
        const val LOG_TAG = "FawooRepository"
    }
}
