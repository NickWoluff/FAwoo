package com.nickwoluff.fawoo.data.parser

import com.nickwoluff.fawoo.data.model.CommentItem
import com.nickwoluff.fawoo.data.model.ContentRating
import com.nickwoluff.fawoo.data.model.FormField
import com.nickwoluff.fawoo.data.model.FavoriteForm
import com.nickwoluff.fawoo.data.model.FilterChoice
import com.nickwoluff.fawoo.data.model.FilterField
import com.nickwoluff.fawoo.data.model.FilterMenu
import com.nickwoluff.fawoo.data.model.SearchFilterForm
import com.nickwoluff.fawoo.data.model.SessionState
import com.nickwoluff.fawoo.data.model.SiteNews
import com.nickwoluff.fawoo.data.model.JournalDetail
import com.nickwoluff.fawoo.data.model.NoteItem
import com.nickwoluff.fawoo.data.model.NoteDetail
import com.nickwoluff.fawoo.data.model.NotificationItem
import com.nickwoluff.fawoo.data.model.Paged
import com.nickwoluff.fawoo.data.model.ProfileLink
import com.nickwoluff.fawoo.data.model.SubmissionFolder
import com.nickwoluff.fawoo.data.model.SubmissionMetadata
import java.net.URI
import com.nickwoluff.fawoo.data.model.SubmissionCard
import com.nickwoluff.fawoo.data.model.SubmissionDetail
import com.nickwoluff.fawoo.data.model.SubmissionKind
import com.nickwoluff.fawoo.data.model.UserProfile
import com.nickwoluff.fawoo.data.model.WatchUser
import javax.inject.Inject
import javax.inject.Singleton
import org.jsoup.Jsoup
import org.jsoup.nodes.Document
import org.jsoup.nodes.Element
import org.jsoup.safety.Safelist
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull

class ParserDriftException(message: String) : IllegalStateException(message)

@Singleton
class FaParser @Inject constructor() {
    fun readSiteNews(document: Document, pageUrl: String): SiteNews? {
        if (faPath(pageUrl, BASE_URL) == null) return null
        val banner = document.selectFirst("#news") ?: return null
        if (banner.hasAttr("hidden") || banner.hasClass("hidden") ||
            banner.attr("style").replace(" ", "").contains("display:none", ignoreCase = true)
        ) return null
        val link = banner.select("a[href]:not(#c-newsBlockDismiss)").firstOrNull {
            val href = it.attr("href").trim()
            href.isNotEmpty() && !href.startsWith("#") && faPath(href, pageUrl) != null && it.text().isNotBlank()
        } ?: return null
        return SiteNews(link.text(), absolute(link.attr("href"), pageUrl), pageUrl)
    }

    fun parseFilterCatalog(html: String, baseUrl: String): Map<FilterField, FilterMenu> {
        val document = Jsoup.parse(html, baseUrl)
        return filterControls(document).mapValues { (_, control) -> FilterMenu(control.second) }
    }

    fun parseSearchFilterForm(html: String, baseUrl: String): SearchFilterForm? {
        val document = Jsoup.parse(html, baseUrl)
        val form = document.select("form:has([name=q])").firstOrNull {
            (it.attr("method").isBlank() || it.attr("method").equals("get", true)) &&
                faPath(it.attr("action").ifBlank { baseUrl }, baseUrl)?.trimEnd('/') == "/search" &&
                filterControls(it).isNotEmpty()
        } ?: return null
        return SearchFilterForm(absolute(form.attr("action").ifBlank { baseUrl }, baseUrl), filterControls(form))
    }

    fun parseBrowseFilterForm(html: String, baseUrl: String): SearchFilterForm? {
        val form = Jsoup.parse(html, baseUrl).selectFirst("form:has(select[name=cat]):has(select[name=atype])")
            ?: return null
        val action = absolute(form.attr("action").ifBlank { baseUrl }, baseUrl)
        if (faPath(action, baseUrl)?.trimEnd('/') != "/browse" ||
            form.attr("method").let { it.isNotBlank() && !it.equals("get", true) }
        ) return null
        val defaults = form.select("select[name]:not([disabled])").mapNotNull { select ->
            val options = select.select("option:not([disabled])")
            val option = options.firstOrNull { ANY_FILTER.matches(it.text()) }
                ?: options.firstOrNull { it.hasAttr("selected") } ?: options.firstOrNull()
            option?.let { FormField(select.attr("name"), it.attr("value")) }
        }
        val submit = form.selectFirst("input[type=submit][name], button[type=submit][name]")
        return SearchFilterForm(
            action, filterControls(form),
            defaults + FormField("page", "1") + listOfNotNull(submit?.let { FormField(it.attr("name"), it.attr("value")) }),
        )
    }

    private fun filterControls(scope: Element): Map<FilterField, Pair<String, List<FilterChoice>>> =
        FILTER_FIELDS.mapNotNull { (field, names) ->
            val select = scope.select("select[name]:not([disabled])").firstOrNull { it.attr("name") in names }
            val control = if (select == null && field == FilterField.GENDER) {
                val checks = scope.select("input[type=checkbox][name][value]:not([disabled])")
                    .filter { it.attr("name") in names }
                checks.firstOrNull()?.let { first ->
                    val name = first.attr("name")
                    name to checks.filter { it.attr("name") == name }.mapNotNull { check ->
                        val label = check.closest("label")?.text()?.takeIf(String::isNotBlank)
                            ?: scope.select("label[for]").firstOrNull {
                                check.id().isNotBlank() && it.attr("for") == check.id()
                            }?.text()
                            ?: return@mapNotNull null
                        FilterChoice(check.attr("value"), label)
                    }
                }
            } else select?.let {
                it.attr("name") to it.select("option:not([disabled])").mapNotNull { option ->
                    if (option.closest("optgroup[disabled]") != null) return@mapNotNull null
                    val label = option.text().trim()
                    if (label.isBlank() || ANY_FILTER.matches(label)) return@mapNotNull null
                    FilterChoice(option.attr("value").ifBlank { label }, label, option.closest("optgroup")?.attr("label").orEmpty())
                }
            }
            control?.takeIf { it.second.isNotEmpty() }?.let { field to (it.first to it.second.distinctBy(FilterChoice::value)) }
        }.toMap()

    fun parseFeed(html: String, baseUrl: String): Paged<SubmissionCard> {
        val document = Jsoup.parse(html, baseUrl)
        val cards = submissionCards(document, baseUrl)
        if (cards.isNotEmpty()) return Paged(cards, findNextUrl(document, baseUrl))

        val path = faPath(baseUrl, BASE_URL).orEmpty()
        val isUserGallery = USER_GALLERY_PATH.matches(path)
        val gallery = document.selectFirst(GALLERY_CONTAINERS)
        val hasSubmissionMarkup = document.select(GALLERY_ITEMS).any {
            it.selectFirst("img, a[href]") != null
        } || document.select("a[href]:has(img)").any { submissionId(it.attr("href"), baseUrl) != null }
        if (hasSubmissionMarkup || isLoginPage(document) || document.selectFirst("#challenge-form") != null) {
            throw ParserDriftException("Gallery items could not be read")
        }

        val explicitMessage = document.select(
            ".section-body, .notice, .message, .no-results, .gallery-empty, .gallery-message, #gallery, #main-window",
        ).any { isEmptyGalleryMessage(it.text()) }
        val emptyUserGallery = isUserGallery &&
            document.selectFirst("userpage-nav-header, .userpage-nav-header, #userpage-header") != null &&
            document.select("p, td, div, span").any { isEmptyGalleryMessage(it.text()) }
        if (explicitMessage || emptyUserGallery) {
            return Paged(emptyList())
        }
        if (gallery != null && gallery.selectFirst("a[href]:has(img), $GALLERY_ITEMS") == null) {
            return Paged(emptyList(), findNextUrl(document, baseUrl))
        }
        throw ParserDriftException("No readable gallery found")
    }

    private fun isEmptyGalleryMessage(text: String): Boolean =
        text.length <= 160 && EMPTY_GALLERY.containsMatchIn(text)

    fun parseProfilePreview(html: String, baseUrl: String): Paged<SubmissionCard> {
        val document = Jsoup.parse(html, baseUrl)
        val owner = USER_PATH.matchEntire(faPath(baseUrl, BASE_URL).orEmpty())?.groupValues?.get(1)
        val cards = document.select("#gallery-latest-submissions, .userpage-submissions, #gallery-gallery")
            .filter { it.closest(FAVORITES_SECTION) == null }
            .flatMap { section ->
                section.select("$GALLERY_ITEMS, $GALLERY_IMAGE_LINKS")
                    .filter { it.closest(FAVORITES_SECTION) == null }
                    .filter { item ->
                        val author = authorLink(item.closest(GALLERY_ITEMS) ?: item)?.attr("href")?.let { faPath(it, baseUrl) }
                            ?.let(USER_PATH::matchEntire)?.groupValues?.get(1)
                        owner == null || author == null || author.equals(owner, true)
                    }
                    .mapNotNull { parseCard(it, baseUrl) }
            }.distinctBy { it.id }
        return Paged(cards.take(12))
    }

    fun parseRecentWatchUsers(html: String, baseUrl: String, followers: Boolean): List<WatchUser> {
        val document = Jsoup.parse(html, baseUrl)
        val section = if (followers) ".watched-by-block" else ".is-watching-block"
        return document.select("$section a[href]").mapNotNull { watchUser(it, baseUrl, it.parent()) }
            .groupBy { it.username.lowercase() }.values.map(::mergeWatchUser)
    }

    fun parseSubmission(html: String, id: String, baseUrl: String): SubmissionDetail {
        val document = Jsoup.parse(html, baseUrl)
        val image = document.selectFirst(
            "#submissionImg, #submission-image, img.submission-image, .submission-area a[href*=/art/] img",
        )
        val audio = document.selectFirst(".submission-area audio, .submission-content audio")
        val video = document.selectFirst(".submission-area video, .submission-content video")
        val story = document.selectFirst(
            ".submission-area .story, .submission-area .text, #submission_text, " +
                ".submission-content .story, #submission-story, .submission-story-body",
        )
        val description = document.selectFirst(
            ".submission-description-text, #submission-description, .submission-description .user-submitted-links, " +
                ".submission-content .submission-description, .submission-description",
        )
        val title = document.selectFirst(
            ".submission-title h2, .submission-title h1, h1.submission-title, h2.submission-title, " +
                ".classic-submission-title, #submission-title",
        )?.text()?.takeIf(String::isNotBlank)
            ?: document.selectFirst(".submission-title")?.ownText()?.takeIf(String::isNotBlank)
            ?: document.selectFirst("meta[property=og:title]")?.attr("content")?.takeIf {
                it.isNotBlank() && listOf(image, description, story, audio, video).any { element -> element != null }
            }?.substringBeforeLast(" by ")
            ?: throw ParserDriftException("Submission title missing")

        val artist = document.selectFirst(
            ".submission-description-artist, .submission-artist, .submission-author, #submission_author",
        )
        val authorLink = artist?.selectFirst("a.c-usernameBlock__userName[href], a.c-usernameBlockSimple__userName[href]")
            ?.takeIf { USER_PATH.matches(faPath(it.attr("href"), baseUrl).orEmpty()) }
            ?: authorLink(artist) ?: authorLink(document.selectFirst(".submission-title"))
            ?: authorLink(document.selectFirst(".submission-id-sub-container, .submission-header"))
        val player = audio ?: video
        val mediaUrl = absolute(
            image?.firstAttr("data-fullview-src", "data-full-src", "src", "data-src")
                ?: player?.firstAttr("src", "data-src")
                ?: player?.selectFirst("source[src]")?.attr("src"),
            baseUrl,
        )
        val previewUrl = absolute(image?.firstAttr("data-preview-src", "src", "data-src"), baseUrl)
        val download = document.selectFirst("a[download], .download a[href], a.download[href], #download-button[href]")
            ?: document.select("a[href]").firstOrNull { it.text().equals("Download", true) }
        val favoritePath = Regex("/(fav|unfav)/${Regex.escape(id)}/?")
        fun favoriteAction(raw: String): String? =
            absolute(raw, baseUrl).takeIf { faPath(it, baseUrl)?.matches(favoritePath) == true }

        val options = document.selectFirst("#submission-options")
        fun favoriteLink(scope: Element) = scope.select("a[href], button[data-url]")
            .firstNotNullOfOrNull { element -> favoriteAction(element.firstAttr("href", "data-url").orEmpty()) }
        val favoriteUrl = options?.let(::favoriteLink) ?: favoriteLink(document)
        val favoriteForm = if (favoriteUrl == null) document.select("form[action]").firstNotNullOfOrNull { form ->
            val action = favoriteAction(form.attr("action")) ?: return@firstNotNullOfOrNull null
            val fields = form.select("input[type=hidden][name]:not([disabled])")
                .map { FormField(it.attr("name"), it.attr("value")) }
            when {
                form.attr("method").equals("post", true) -> FavoriteForm(action, fields)
                else -> null
            }
        } else null
        val form = document.selectFirst(
            "#add_comment_form, #comment-form, form[action*=/comment/], form:has(textarea[name=reply])",
        )
        val commentAction = form?.firstAttr("action")?.let { action ->
            absolute(action, baseUrl).takeIf {
                form.attr("method").equals("post", true) && faPath(it, baseUrl) != null
            }
        }.orEmpty()
        val fields = form?.select("input[type=hidden][name]")
            ?.map { FormField(it.attr("name"), it.attr("value")) }.orEmpty()
        val metadata = readLabeledValues(document.select(
            ".submission-page-stats > div, .submission-stats > *, .submission-sidebar .info > div, " +
                ".submission-sidebar dl dt, .submission-metadata dl dt, .submission-metadata .metadata-row, " +
                ".submission-info tr, .submission-sidebar .stats-container > div, .submission-sidebar .info .section-body > div, " +
                ".submission-sidebar tr, .submission-sidebar dl dt",
        ))

        val keywords = document.select(
            ".tags-row a, .submission-tags a, #submission-tags a, .tags a[href*=/search/]",
        ).map(Element::text).filter(String::isNotBlank).distinct()
        val folders = document.select(
            ".submission-sidebar a[href], .submission-content a[href*=/folder/], .folder-list a[href]",
        ).mapNotNull {
            val href = it.attr("href")
            if (faPath(href, baseUrl)?.matches(FOLDER_PATH) != true || it.text().isBlank()) null
            else SubmissionFolder(it.text(), absolute(href, baseUrl))
        }.distinctBy { it.url }
        val related = document.select(
            ".mini-gallery, .submission-mini-gallery, .submission-gallery, .submission-related, " +
                "#mini-gallery, .preview-gallery, .submission-sidebar",
        ).flatMap { container ->
            submissionCards(container, baseUrl) + container.select("a[href]:has(img)").mapNotNull {
                parseCard(it, baseUrl)
            }
        }.filter { it.id != id }.distinctBy { it.id }.take(12)

        return SubmissionDetail(
            id = id,
            title = title.trim(),
            author = artist?.selectFirst(".c-usernameBlock__displayName, .c-usernameBlockSimple__displayName")
                ?.text()?.takeIf(String::isNotBlank) ?: authorLink?.text().orEmpty(),
            authorUrl = absolute(authorLink?.attr("href"), baseUrl),
            authorHasFaPlus = authorLink.hasFaPlus(artist),
            authorUsername = authorLink?.attr("href")?.let { faPath(it, baseUrl) }
                ?.let(USER_PATH::matchEntire)?.groupValues?.get(1).orEmpty(),
            avatarUrl = profileImageUrl(
                artist?.selectFirst("img.submission-user-icon, img.avatar, img[src*=avatar], img[src*=a.furaffinity.net]"),
                baseUrl,
            ),
            postedAt = dateText(artist) ?: dateText(document.selectFirst(
                ".submission-header, .submission-id-sub-container, .submission-title",
            )).orEmpty(),
            descriptionHtml = sanitize(description?.html().orEmpty()),
            rating = parseRating(document, metadata),
            kind = when {
                image != null -> SubmissionKind.IMAGE
                audio != null -> SubmissionKind.AUDIO
                video != null -> SubmissionKind.VIDEO
                story != null -> SubmissionKind.TEXT
                else -> SubmissionKind.OTHER
            },
            mediaUrl = mediaUrl,
            previewUrl = previewUrl.ifBlank { mediaUrl },
            downloadUrl = absolute(download?.attr("href"), baseUrl).ifBlank { mediaUrl },
            favoriteUrl = favoriteUrl.orEmpty(),
            isFavorite = faPath(favoriteUrl ?: favoriteForm?.action, baseUrl)?.startsWith("/unfav/") == true,
            favoriteForm = favoriteForm,
            views = metadataValue(metadata, "Views"),
            commentCount = metadataValue(metadata, "Comments"),
            favoriteCount = metadataValue(metadata, "Favorites", "Favourites").ifBlank {
                document.selectFirst(".submission-page-stats > div:nth-child(3) > div:first-child")
                    ?.text()?.takeIf { it.matches(STAT_NUMBER) }.orEmpty()
            },
            comments = parseComments(document, baseUrl),
            commentAction = commentAction,
            commentFields = fields,
            metadata = metadata.filterNot { it.label.lowercase() in SUBMISSION_STAT_LABELS },
            keywords = keywords,
            folders = folders,
            related = related,
            mediaHtml = sanitize(story?.html().orEmpty()),
        )
    }

    fun parseUser(html: String, username: String, baseUrl: String): UserProfile {
        val document = Jsoup.parse(html, baseUrl)
        val routeUser = username.ifBlank {
            USER_PATH.matchEntire(faPath(baseUrl, BASE_URL).orEmpty())?.groupValues?.get(1).orEmpty()
        }
        if (routeUser.isBlank()) throw ParserDriftException("User identity missing")
        val header = document.selectFirst(
            "userpage-nav-header, .userpage-nav-header, .userpage-header, #userpage-header, " +
                ".userpage-flex-item.username, #user-profile-header, .username-block, .userpage-user-header",
        )
        val profileBody = document.selectFirst(
            ".userpage-profile .user-submitted-links, #userpage-profile .user-submitted-links, " +
                "#userpage-profile, .userpage-profile, #user-profile .user-submitted-links, #userpage .user-submitted-links",
        )
        if (header == null && profileBody == null) throw ParserDriftException("User profile structure missing")
        val avatar = header?.selectFirst(
            "userpage-nav-avatar img, .userpage-nav-avatar img, img.avatar, img.user-icon, " +
                "img.userpage-avatar, img[src*=avatar], img[data-src*=avatar]",
        ) ?: document.selectFirst(
            "userpage-nav-avatar img, .userpage-nav-avatar img, .user-profile-avatar img, " +
                ".userpage-avatar img, img.userpage-avatar, img.user-icon, #userpage .avatar img",
        )
        val banner = document.select(
            ".userpage-banner img, #userpage-banner img, .user-banner img",
        ).firstOrNull { profileImageUrl(it, baseUrl).isNotBlank() }
            ?: document.selectFirst("#header site-banner img")
        val mobileBanner = banner?.closest("picture")?.select("source[srcset]")?.firstOrNull {
            MOBILE_BANNER_MEDIA.containsMatchIn(it.attr("media"))
        }
        val message = document.select("a[href]").firstOrNull {
            val path = faPath(it.attr("href"), baseUrl)
            path == "/newpm/" || path?.startsWith("/newpm/" + routeUser + "/") == true
        }
        val watch = document.select("a[href]").firstOrNull {
            faPath(it.attr("href"), baseUrl)?.matches(WATCH_PATH) == true
        }
        val classicStats = document.select(
            ".userpage-section-right .table .table-row, .userpage-left-column .table .table-row",
        )
        val stats = readLabeledValues(classicStats + document.select(
            ".userpage-stats li, .user-stats li, .userpage-stats > div, .userpage-stats-container .stat, " +
                ".userpage-stats-container > div, #user-stats li",
        )) + classicStats.flatMap { row -> parseProfileStatLines(row.text()) } +
            document.select(".userpage-section-right .table, .userpage-left-column .table")
                .flatMap { parseProfileStatLines(it.text()) }
        val personalDetails = document.select("#userpage-contact-item .table-row:not(.profile-empty)").mapNotNull { row ->
            val label = row.children().firstOrNull()?.text()?.trimEnd(':').orEmpty()
            val value = row.text().removePrefix(row.children().firstOrNull()?.text().orEmpty()).trimStart(' ', ':')
            if (label.isBlank() || value.isBlank() || PROFILE_SYSTEM_FIELD.containsMatchIn(label)) null
            else SubmissionMetadata(label, value)
        }
        val contacts = document.select(
            ".userpage-contact a[href], #userpage-contact a[href], #user-contacts a[href], .user-contacts a[href], .contacts a[href]",
        ).mapNotNull {
            val url = absolute(it.attr("href"), baseUrl)
            val label = it.text().ifBlank { it.firstAttr("title", "aria-label").orEmpty() }
            if (url.isBlank() || label.isBlank()) null else ProfileLink(label, url)
        }.distinctBy { it.url }
        val explicitDate = document.selectFirst(".user-join-date, .userpage-registered")
        val registration = header?.selectFirst(".user-title .popup_date, .user-title time, .userpage-user-title .popup_date")
            ?: explicitDate?.selectFirst(".popup_date, time") ?: explicitDate
            ?: header?.selectFirst("time[datetime]")
        val joinedAt = registration?.firstAttr("data-time", "data-timestamp")?.toLongOrNull()
            ?.takeIf { it in 1..253402300799 }
            ?: registration?.firstAttr("datetime")?.let { date ->
                runCatching { java.time.Instant.parse(date).epochSecond }.getOrNull()
            }
        val registrationDate = registration?.firstAttr("title", "datetime")
            ?: registration?.text()?.takeIf(String::isNotBlank)
        return UserProfile(
            username = routeUser,
            hasFaPlus = header?.select("a[href]")?.filter {
                profileUsername(it).equals(routeUser, ignoreCase = true)
            }?.any { it.hasFaPlus(header) } == true ||
                (header?.select("a[href]")?.none { profileUsername(it) != null } == true && header.containsFaPlus()),
            displayName = header?.selectFirst(
                "a.c-usernameBlock__displayName, .c-usernameBlockSimple__displayName, .username, h1",
            )?.text().orEmpty().ifBlank { header?.ownText().orEmpty().ifBlank { routeUser } },
            avatarUrl = profileImageUrl(avatar, baseUrl),
            bannerUrl = profileImageUrl(banner, baseUrl),
            mobileBannerUrl = profileImageUrl(mobileBanner, baseUrl),
            title = header?.selectFirst(".user-title, .userpage-user-title")?.let { node ->
                // 官网同一行还包含注册日期和内部 ID。
                node.clone().apply {
                    select(".popup_date, time").remove()
                    select("a[href*=/user/id:]").forEach { link ->
                        link.parent()?.takeIf { it != this && it.text().contains("Unique ID", true) }?.remove()
                        link.remove()
                    }
                }.text().substringBefore('|').replace(PROFILE_TITLE_SUFFIX, "").trim()
            }.orEmpty(),
            profileHtml = sanitize(profileBody?.html().orEmpty()),
            joinDate = registrationDate.orEmpty(),
            joinedAtEpochSeconds = joinedAt,
            views = metadataValue(stats, "Views", "Pageviews"),
            submissions = metadataValue(stats, "Submissions"),
            favorites = metadataValue(stats, "Favorites", "Favourites", "Favs"),
            commentsReceived = metadataValue(stats, "Comments Earned", "Comments Received"),
            commentsPosted = metadataValue(stats, "Comments Made", "Comments Given", "Comments Posted", "Comments Sent"),
            journals = metadataValue(stats, "Journals"),
            personalDetails = personalDetails,
            watching = metadataValue(stats, "Watching"),
            watchedBy = metadataValue(stats, "Watchers"),
            watchUrl = absolute(watch?.attr("href"), baseUrl),
            isWatched = faPath(watch?.attr("href"), baseUrl)?.startsWith("/unwatch/") == true,
            contacts = contacts,
            commissionStatus = document.selectFirst(".userpage-commission-status, .commission-status, #commission-status")
                ?.text().orEmpty(),
            messageUrl = absolute(message?.attr("href"), baseUrl),
        )
    }

    fun parseWatchList(html: String, baseUrl: String): Paged<WatchUser> {
        val path = faPath(baseUrl, BASE_URL) ?: throw ParserDriftException("Watch list route missing")
        if (!WATCH_LIST_PATH.matches(path)) throw ParserDriftException("Watch list route missing")
        val document = Jsoup.parse(html, baseUrl)
        val rows = document.select(".watch-list-items")
        val users = rows.mapNotNull { row ->
            val matches = row.select("a[href]").mapNotNull { watchUser(it, baseUrl, row) }
            val user = matches.firstOrNull() ?: return@mapNotNull null
            mergeWatchUser(matches.filter { it.username.equals(user.username, true) })
        }.distinctBy { it.username.lowercase() }
        val empty = document.selectFirst("main, #main-window")?.text().orEmpty()
        if (users.isEmpty() && (rows.isNotEmpty() ||
                (!EMPTY_WATCH_LIST.containsMatchIn(empty) && document.selectFirst(".watch-list") == null))
        ) throw ParserDriftException("Watch list structure missing")
        val nextForm = document.selectFirst(
            "section .floatright form[method=get]:has(input[name=page][value]):not(:has([disabled]))",
        )
        val nextFormUrl = nextForm?.let { form ->
            val action = absolute(form.attr("action").ifBlank { baseUrl }, baseUrl)
            val page = form.selectFirst("input[name=page]")?.attr("value")?.toIntOrNull()
            page?.takeIf { it > 0 }?.let { action.toHttpUrlOrNull()?.newBuilder()
                ?.setQueryParameter("page", it.toString())?.fragment(null)?.build()?.toString() }
        }
        val next = (findNextUrl(document, baseUrl) ?: nextFormUrl)?.takeIf {
            faPath(it, baseUrl)?.trimEnd('/') == path.trimEnd('/') && it != baseUrl
        }
        return Paged(users, next.takeIf { users.isNotEmpty() })
    }

    private fun mergeWatchUser(matches: List<WatchUser>): WatchUser {
        val user = matches.first()
        return user.copy(
            displayName = matches.firstOrNull { !it.displayName.equals(it.username, true) }?.displayName ?: user.displayName,
            avatarUrl = matches.firstOrNull { it.avatarUrl.isNotBlank() }?.avatarUrl.orEmpty(),
            hasFaPlus = matches.any { it.hasFaPlus },
        )
    }

    private fun watchUser(link: Element, baseUrl: String, scope: Element?): WatchUser? {
        val path = faPath(link.attr("href"), baseUrl).orEmpty()
        val username = USER_PATH.matchEntire(path)?.groupValues?.get(1)?.takeIf(USER_NAME::matches) ?: return null
        val name = link.selectFirst(".c-usernameBlock__displayName, .c-usernameBlockSimple__displayName, .display-name")
            ?.text() ?: link.text()
        return WatchUser(
            username, name.trimStart('~', ' ').ifBlank { username },
            profileImageUrl(link.selectFirst("img"), baseUrl), link.hasFaPlus(scope),
        )
    }

    private fun parseProfileStatLines(text: String): List<SubmissionMetadata> =
        PROFILE_STAT.findAll(text).map {
            SubmissionMetadata(it.groupValues[1].replace(" Cmts ", " ", ignoreCase = true), it.groupValues[2].trim())
        }.toList()

    fun parseJournals(html: String, username: String, baseUrl: String): Paged<SubmissionCard> {
        val document = Jsoup.parse(html, baseUrl)
        val journalSections = document.select("section").mapNotNull { section ->
            if (!section.id().startsWith("jid:") && section.selectFirst(".journal-body") == null) {
                return@mapNotNull null
            }
            val sectionId = section.id().removePrefix("jid:").takeIf { it.matches(JOURNAL_ID) }
            val journalLink = section.select("a[href]").firstNotNullOfOrNull { link ->
                val path = faPath(link.attr("href"), baseUrl) ?: return@firstNotNullOfOrNull null
                JOURNAL_PATH.matchEntire(path)?.groupValues?.get(1)
            }
            val id = sectionId ?: journalLink ?: return@mapNotNull null
            val title = section.selectFirst(".section-header h2, h2, .journal-title")
                ?.text()?.trim()?.takeIf(String::isNotBlank)
                .orEmpty().ifBlank { "Journal" }
            SubmissionCard(
                id = id,
                title = title,
                author = username,
                rating = ContentRating.GENERAL,
                kind = SubmissionKind.TEXT,
                thumbnailUrl = "",
                pageUrl = absolute("/journal/$id/", baseUrl),
            )
        }.distinctBy { it.id }
        if (journalSections.isNotEmpty()) {
            return Paged(journalSections)
        }

        val linksByJournal = linkedMapOf<String, MutableList<Element>>()
        document.select("a[href]").forEach { link ->
            val path = faPath(link.attr("href"), baseUrl) ?: return@forEach
            val id = JOURNAL_PATH.matchEntire(path)?.groupValues?.get(1) ?: return@forEach
            linksByJournal.getOrPut(id) { mutableListOf() }.add(link)
        }
        val journals = linksByJournal.map { (id, links) ->
            val titleLink = links
                .filterNot { isJournalActionLink(it, baseUrl) }
                .maxByOrNull { journalTitleLinkScore(it, baseUrl) }
            SubmissionCard(
                id = id,
                title = titleLink?.let(::journalLinkText).orEmpty().ifBlank { "Journal" },
                author = username,
                rating = ContentRating.GENERAL,
                kind = SubmissionKind.TEXT,
                thumbnailUrl = "",
                pageUrl = absolute("/journal/$id/", baseUrl),
            )
        }
        return Paged(journals)
    }

    private fun isJournalActionLink(link: Element, baseUrl: String): Boolean {
        val fragment = runCatching { URI(absolute(link.attr("href"), baseUrl)).fragment }
            .getOrNull().orEmpty()
        return fragment.contains("comment", ignoreCase = true) ||
            JOURNAL_ACTION_TEXT.matches(journalLinkText(link))
    }

    private fun journalTitleLinkScore(link: Element, baseUrl: String): Int {
        val uri = runCatching { URI(absolute(link.attr("href"), baseUrl)) }.getOrNull()
        val text = journalLinkText(link)
        var score = 0
        if (uri?.fragment.isNullOrBlank()) score += 20 else score -= 100
        if (uri?.query.isNullOrBlank()) score += 2 else score -= 4
        if (text.isNotBlank()) score += 4
        if (link.attr("title").isNotBlank() || link.selectFirst("img[alt]")?.attr("alt")?.isNotBlank() == true) {
            score += 3
        }
        if (link.parents().any { parent ->
                parent.tagName() in JOURNAL_TITLE_TAGS ||
                    parent.hasClass("journal-title") ||
                    parent.hasClass("journal-list-title") ||
                    parent.hasClass("title")
            }
        ) {
            score += 12
        }
        if (link.parents().any { parent ->
                parent.hasClass("journal-footer") ||
                    parent.hasClass("journal-list-footer") ||
                    parent.hasClass("metadata") ||
                    parent.hasClass("section-footer")
            }
        ) {
            score -= 12
        }
        return score
    }

    private fun journalLinkText(link: Element): String =
        link.text().trim()
            .ifBlank { link.attr("title").trim() }
            .ifBlank { link.selectFirst("img[alt]")?.attr("alt").orEmpty().trim() }

    fun parseJournal(html: String, id: String, baseUrl: String): JournalDetail {
        val document = Jsoup.parse(html, baseUrl)
        val body = document.selectFirst(".journal-content, .journal-body")
            ?: document.selectFirst(".user-submitted-links:not(.journal-header):not(.journal-footer)")
            ?: throw ParserDriftException("Journal body missing")
        val section = body.closest("section")
        val title = document.selectFirst(".journal-title, .journal-header h2, #journal-title")
            ?.text()?.trim()?.takeIf(String::isNotBlank)
            ?: section?.selectFirst("h3")?.text()?.takeIf(String::isNotBlank)
            ?: document.title().substringBefore("--").trim()
        val profile = document.selectFirst("userpage-nav-header, .userpage-nav-header")
        val authorLink = document.selectFirst(".journal-title a[href^=/user/], .journal-header a[href^=/user/]")
            ?: profile?.selectFirst("a.c-usernameBlock__displayName, a.c-usernameBlock__userName")
        return JournalDetail(
            id = id,
            title = title,
            author = authorLink.nickname(),
            authorUrl = absolute(authorLink?.attr("href"), baseUrl),
            authorHasFaPlus = authorLink.hasFaPlus(profile ?: authorLink?.parent()),
            avatarUrl = profileImageUrl(
                document.selectFirst(".journal-header img.avatar") ?: profile?.selectFirst("userpage-nav-avatar img"),
                baseUrl,
            ),
            postedAt = dateText(section) ?: dateText(document.selectFirst(".journal-header")).orEmpty(),
            bodyHtml = sanitize(body.html()),
            comments = parseComments(document, baseUrl),
        )
    }

    fun parseNotifications(html: String, baseUrl: String, recipient: String = ""): List<NotificationItem> {
        val document = Jsoup.parse(html, baseUrl)
        val rows = document.select("ul.message-stream > li")
        if (rows.isNotEmpty()) return rows.mapNotNull { row ->
            val section = row.closest("section[id], div[id^=messages-]")?.id().orEmpty()
            val author = authorLink(row)
            val username = author?.let(::profileUsername).orEmpty()
            val kind = section.removePrefix("messages-")
            val subject = row.select("a[href]").firstOrNull { link ->
                val path = faPath(link.attr("href"), baseUrl).orEmpty()
                path.startsWith("/view/") || path.startsWith("/journal/") || path.startsWith("/full/")
            }
            val url = when {
                subject != null -> absolute(subject.attr("href"), baseUrl)
                kind == "shouts" && USER_NAME.matches(recipient) -> absolute("/user/$recipient/", baseUrl)
                author != null -> absolute(author.attr("href"), baseUrl)
                else -> return@mapNotNull null
            }
            val title = subject?.text()?.takeIf(String::isNotBlank) ?: author.nickname()
            if (title.isBlank()) return@mapNotNull null
            val time = dateText(row).orEmpty()
            val summary = row.text()
            NotificationItem(
                id = "$kind:${row.selectFirst("input[type=checkbox]")?.attr("value").orEmpty()}:$url:$username:$time",
                title = title,
                summary = summary,
                url = url,
                kind = kind,
                timestamp = time,
                titleHasFaPlus = subject == null && author.hasFaPlus(row),
                username = username,
                avatarUrl = messageAvatar(row, username, baseUrl),
            )
        }.distinctBy { it.id }
        val links = document.select(
            ".notification-list a[href], .message-center a[href], #messages a[href], " +
                ".section-body a[href^=/view/], .section-body a[href^=/journal/], " +
                ".section-body a[href^=/user/]",
        )
        return links.mapNotNull { link ->
            val href = absolute(link.attr("href"), baseUrl).takeIf { faPath(it, baseUrl) != null }.orEmpty()
            val title = link.text().trim().ifBlank {
                link.attr("title").trim()
            }
            if (href.isBlank() || title.isBlank()) return@mapNotNull null
            val kind = when {
                href.contains("/view/") -> "submission"
                href.contains("/journal/") -> "journal"
                href.contains("/user/") -> "shout"
                else -> "activity"
            }
            val container = link.closest("li, article, figure") ?: link
            val author = authorLink(container)
            val username = author?.let(::profileUsername).orEmpty()
            NotificationItem(
                id = href.hashCode().toUInt().toString(16),
                title = title,
                summary = link.closest("li, article, div")?.text()?.trim().orEmpty(),
                url = href,
                kind = kind,
                titleHasFaPlus = kind == "shout" && link.hasFaPlus(link.parent()),
                username = username,
                avatarUrl = messageAvatar(container, username, baseUrl),
            )
        }.distinctBy { it.url }.take(100)
    }

    fun parseNotes(html: String, baseUrl: String): List<NoteItem> {
        val document = Jsoup.parse(html, baseUrl)
        return document.select(
            "#notes-list a.notelink[href], a[href*=/msg/pms/]",
        ).mapNotNull { link ->
            val href = absolute(link.attr("href"), baseUrl)
            val id = faPath(href, baseUrl)?.let(NOTE_PATH::matchEntire)?.groupValues?.get(1)
                ?: return@mapNotNull null
            val container = link.closest(".c-noteListItem, tr, li, article, .note, .message") ?: link
            val sender = authorLink(container.selectFirst(".note-list-sender") ?: container)
            val username = sender?.let(::profileUsername).orEmpty()
            NoteItem(
                id = id,
                subject = link.text().trim().ifBlank { container.text().trim() },
                sender = sender.nickname().ifBlank { container.selectFirst(".user-name-deleted")?.text().orEmpty() },
                senderHasFaPlus = sender.hasFaPlus(container),
                preview = container.selectFirst(".c-noteListItem__preview, .note-list-preview")?.text()
                    ?: dateText(container).orEmpty(),
                url = href,
                username = username,
                avatarUrl = messageAvatar(container, username, baseUrl),
            )
        }.distinctBy { it.id }
    }

    fun parseNote(html: String, baseUrl: String): NoteDetail {
        val document = Jsoup.parse(html, baseUrl)
        val header = document.selectFirst(".message-center-note-information.addresses, .message-center-note-information:has(h2)")
            ?: throw ParserDriftException("Note header missing")
        val body = document.selectFirst("section .section-body .user-submitted-links")
            ?: header.closest("section")?.selectFirst(".section-body")
            ?: throw ParserDriftException("Note body missing")
        val author = authorLink(header)
        val avatar = document.selectFirst(".message-center-note-information.avatar img.avatar")
        return NoteDetail(
            subject = header.selectFirst("h2")?.text().orEmpty(),
            sender = author.nickname(),
            bodyHtml = sanitize(body.html()),
            username = author?.let(::profileUsername).orEmpty(),
            avatarUrl = profileImageUrl(avatar, baseUrl),
        )
    }

    private fun messageAvatar(row: Element, username: String, baseUrl: String): String {
        if (username.isBlank()) return ""
        return row.select("img").firstNotNullOfOrNull { image ->
            val owner = image.closest("a[href]")?.let(::profileUsername)
            val url = profileImageUrl(image, baseUrl)
            url.takeIf {
                it.isNotBlank() && !image.isFaPlusBadge() &&
                    (owner.equals(username, true) || (owner == null && image.hasClass("avatar")))
            }
        }.orEmpty()
    }

    fun parseAccount(html: String, baseUrl: String): SessionState.LoggedIn? {
        return parseAccount(Jsoup.parse(html, baseUrl), baseUrl)
    }

    fun parseAccount(document: Document, baseUrl: String): SessionState.LoggedIn? {
        val navLinks = document.select("#my-username a[href], a#my-username[href], #my-userpage a[href]")
        val avatar = document.selectFirst(
            "img.loggedin_user_avatar, .loggedin_user_avatar img, #my-username img, #my-userpage img",
        )
        val username = (listOfNotNull(avatar?.closest("a[href]")) + navLinks).firstNotNullOfOrNull {
            USER_PATH.matchEntire(faPath(it.attr("href"), baseUrl).orEmpty())?.groupValues?.get(1)
        } ?: avatar?.firstAttr("data-username", "alt")?.takeIf { USER_NAME.matches(it) && it != "Guest" }
            ?: return null
        val name = document.selectFirst(
            "#my-username .c-usernameBlock__displayName, #my-username .c-usernameBlockSimple__displayName, " +
                "a#my-username.c-usernameBlock__displayName",
        )?.text().orEmpty()
        val accountLink = navLinks.firstOrNull { profileUsername(it).equals(username, true) }
        val accountScope = document.selectFirst("#my-username")
        return SessionState.LoggedIn(username, profileImageUrl(avatar, baseUrl), name, accountLink.hasFaPlus(accountScope))
    }

    fun parseCurrentUsername(html: String): String? = parseAccount(html, BASE_URL)?.username

    fun isLoginPage(html: String): Boolean = isLoginPage(Jsoup.parse(html))

    fun isMembersOnlySubmission(document: Document): Boolean {
        val notice = document.selectFirst("section.notice-message .redirect-message, main > .notice, main > .error")
            ?: return false
        return MEMBERS_ONLY_NOTICE.containsMatchIn(notice.text())
    }

    fun isLoginPage(document: Document): Boolean =
        document.selectFirst("form[action*=/login], input[name=loginname], input[name=pass]") != null ||
            document.title().contains("Login", ignoreCase = true)

    fun isNoticePage(document: Document): Boolean =
        document.selectFirst(".error, .notice, .message, .section-header h2")?.text()
            ?.let { text ->
                listOf("error", "notice", "not found", "disabled").any { text.contains(it, true) }
            } == true

    fun sanitize(html: String): String {
        val safelist = Safelist.relaxed()
            .addTags("span", "div", "br", "p", "blockquote", "del", "s", "center")
            .addAttributes("a", "href", "title")
            .addAttributes("img", "src", "alt", "title")
            .addProtocols("a", "href", "http", "https")
            .addProtocols("img", "src", "http", "https")
        return Jsoup.clean(html, "https://www.furaffinity.net/", safelist)
    }

    private fun submissionCards(scope: Element, baseUrl: String): List<SubmissionCard> =
        scope.select("$GALLERY_ITEMS, $GALLERY_IMAGE_LINKS")
            .mapNotNull { parseCard(it, baseUrl) }.distinctBy { it.id }

    private fun parseCard(container: Element, baseUrl: String): SubmissionCard? {
        val links = if (container.normalName() == "a") listOf(container) else container.select("a[href]")
        val link = links.firstOrNull { submissionId(it.attr("href"), baseUrl) != null } ?: return null
        val id = submissionId(link.attr("href"), baseUrl) ?: return null
        val image = link.selectFirst("img") ?: container.selectFirst("img")
        val caption = container.selectFirst("figcaption a[href*=/view/], .submission-title, .gallery-item-title")
        val title = caption?.firstAttr("title") ?: caption?.text()?.takeIf(String::isNotBlank)
            ?: link.firstAttr("title", "aria-label") ?: image?.firstAttr("alt", "title") ?: link.text()
        if (title.isBlank() && image == null) return null
        val item = container.closest(GALLERY_ITEMS) ?: container
        val classes = listOf(item, link, image).filterNotNull()
            .flatMap { it.classNames() }.map(String::lowercase).toSet()
        val dataRating = item.firstAttr("data-rating") ?: link.firstAttr("data-rating")
        val tags = listOf(item, link, image).filterNotNull().flatMap { element ->
            listOf("data-tags", "data-keywords")
                .map(element::attr)
        }.flatMap { it.split(',', ';', '|', ' ') }
            .plus(item.select(".tags a, .keywords a, [rel=tag]").map(Element::text))
            .map(String::trim).filter(String::isNotBlank).distinct()
        val width = image?.attr("width")?.toIntOrNull()?.takeIf { it > 0 }
        val height = image?.attr("height")?.toIntOrNull()?.takeIf { it > 0 }
        val ratio = image?.firstAttr("data-aspect-ratio", "data-aspect")?.toFloatOrNull()
            ?: if (width != null && height != null) width.toFloat() / height else null
        return SubmissionCard(
            id = id,
            title = title,
            author = authorLink(container)?.text().orEmpty(),
            rating = when {
                dataRating.equals("adult", true) || "r-adult" in classes ||
                    item.selectFirst(".r-adult, .c-contentRating--adult") != null -> ContentRating.ADULT
                dataRating.equals("mature", true) || "r-mature" in classes ||
                    item.selectFirst(".r-mature, .c-contentRating--mature") != null -> ContentRating.MATURE
                else -> ContentRating.GENERAL
            },
            kind = when {
                "t-text" in classes -> SubmissionKind.TEXT
                "t-audio" in classes -> SubmissionKind.AUDIO
                "t-video" in classes -> SubmissionKind.VIDEO
                image != null -> SubmissionKind.IMAGE
                else -> SubmissionKind.OTHER
            },
            thumbnailUrl = absolute(image?.firstAttr("data-src", "data-original", "src"), baseUrl),
            pageUrl = absolute(link.attr("href"), baseUrl),
            thumbnailAspectRatio = ratio?.takeIf { it.isFinite() }?.coerceIn(0.1f, 10f),
            tags = tags,
            category = (item.firstAttr("data-category", "data-cat") ?: link.firstAttr("data-category", "data-cat")).orEmpty(),
            species = (item.firstAttr("data-species") ?: link.firstAttr("data-species")).orEmpty(),
            gender = (item.firstAttr("data-gender") ?: link.firstAttr("data-gender")).orEmpty(),
            type = (item.firstAttr("data-type", "data-atype") ?: link.firstAttr("data-type", "data-atype")).orEmpty(),
        )
    }

    private fun submissionId(url: String, baseUrl: String): String? =
        SUBMISSION_PATH.matchEntire(faPath(url, baseUrl).orEmpty())?.groupValues?.get(1)

    private fun authorLink(element: Element?): Element? = element?.select("a[href]")?.firstOrNull {
        faPath(it.attr("href"), BASE_URL)?.matches(USER_PATH) == true && it.text().isNotBlank()
    } ?: element?.selectFirst("a[href^=/user/]")

    private fun dateText(container: Element?): String? {
        val date = container?.selectFirst(".popup_date, time, .submission-date, .date") ?: return null
        return date.firstAttr("title", "datetime") ?: date.text().takeIf(String::isNotBlank)
    }

    private fun parseComments(document: Document, baseUrl: String): List<CommentItem> {
        val comments = document.select(
            "#comments-submission .comment_container, #comments-submission .comment, " +
                ".comments-list .comment_container, .comments-list .comment, " +
                ".comment-list .comment, article.comment",
        )
        return comments.mapIndexedNotNull { index, comment ->
            val authorLink = comment.selectFirst("a.c-usernameBlock__displayName[href]")
                ?: comment.selectFirst("a.c-usernameBlock__userName[href]")
                ?: comment.select("a[href^=/user/]").firstOrNull { it.text().isNotBlank() }
                ?: return@mapIndexedNotNull null
            val body = comment.selectFirst(
                "comment-user-text, .comment_text, .comment-user-text, .comment-text, .message, .user-submitted-links",
            ) ?: return@mapIndexedNotNull null
            CommentItem(
                id = comment.attr("data-comment-id").ifBlank {
                    comment.selectFirst(".comment_anchor[id]")?.id()?.removePrefix("cid:")
                        ?.takeIf(String::isNotBlank)
                        ?: comment.id().removePrefix("cid:").ifBlank { "comment-$index" }
                },
                author = authorLink.nickname(),
                authorHasFaPlus = authorLink.hasFaPlus(comment),
                avatarUrl = absolute(comment.selectFirst("img.comment_useravatar, img.avatar")?.attr("src"), baseUrl),
                postedAt = comment.selectFirst(".comment-date, .popup_date, time")?.text().orEmpty(),
                bodyHtml = sanitize(body.html()),
                depth = comment.parents().count {
                    it.hasClass("comment") || it.hasClass("comment_container")
                },
            )
        }
    }

    private fun parseRating(document: Document, metadata: List<SubmissionMetadata>): ContentRating {
        val rating = metadataValue(metadata, "Rating")
        return when {
            rating.equals("Adult", true) ||
                document.selectFirst(".c-contentRating--adult, .submission-rating.r-adult") != null -> ContentRating.ADULT
            rating.equals("Mature", true) ||
                document.selectFirst(".c-contentRating--mature, .submission-rating.r-mature") != null -> ContentRating.MATURE
            else -> ContentRating.GENERAL
        }
    }

    private fun findNextUrl(document: Document, baseUrl: String): String? {
        val link = document.selectFirst(
            "a[rel=next], a.next, .pagination a:containsOwn(Next), .navigation-links a:containsOwn(Next), " +
                ".pagination a[aria-label^=Next], a[title^=Next Page]",
        )
        link?.firstAttr("href")?.let { if (faPath(it, baseUrl) != null) return absolute(it, baseUrl) }

        val form = document.select("form").firstOrNull { candidate ->
            (candidate.attr("method").isBlank() || candidate.attr("method").equals("get", true)) &&
                candidate.select("button:not([disabled]), input[type=submit]:not([disabled])").any {
                    it.text().contains("Next", true) || it.attr("value").contains("Next", true)
                }
        } ?: return null
        val nextControl = form.select("button:not([disabled]), input[type=submit]:not([disabled])")
            .firstOrNull {
                it.text().contains("Next", true) || it.attr("value").contains("Next", true)
            } ?: return null
        val action = absolute(form.attr("action").ifBlank { baseUrl }, baseUrl)
        if (faPath(action, baseUrl) == null) return null
        val currentUrl = baseUrl.toHttpUrlOrNull()
        val url = action.toHttpUrlOrNull()?.newBuilder()?.fragment(null) ?: return null
        if (faPath(action, baseUrl) == faPath(baseUrl, baseUrl)) {
            // 浏览分页表单可能省略当前性别或搜索参数。
            currentUrl?.queryParameterNames?.forEach { name ->
                url.removeAllQueryParameters(name)
                currentUrl.queryParameterValues(name).forEach { url.addQueryParameter(name, it) }
            }
        }
        val parameters = form.select("input[name]:not([disabled]):not([type=submit])").groupBy { it.attr("name") }
        parameters.forEach { (name, values) ->
            url.removeAllQueryParameters(name)
            values.forEach { url.addQueryParameter(name, it.attr("value")) }
        }
        val nextName = nextControl.attr("name").trim()
        val nextValue = nextControl.attr("value").trim()
        if (nextName.isNotBlank() && nextValue.isNotBlank()) {
            url.removeAllQueryParameters(nextName)
            url.addQueryParameter(nextName, nextValue)
        }
        return url.build().toString().takeUnless { it == baseUrl }
    }

    private fun readLabeledValues(items: List<Element>): List<SubmissionMetadata> =
        items.mapNotNull { item ->
            val labelNode = item.selectFirst(".highlight, .label, .stat-label, th, .metadata-label, b")
            val label = if (item.normalName() == "dt") item.text() else {
                labelNode?.text() ?: item.firstAttr("data-label", "title")
            }
            val name = label?.trim()?.trimEnd(':') ?: return@mapNotNull null
            val value = when {
                item.normalName() == "dt" -> item.nextElementSibling()?.takeIf { it.normalName() == "dd" }?.text()
                labelNode != null -> item.selectFirst(".value, .stat-value, .metadata-value, td, strong")
                    ?.takeIf { it != labelNode }?.text() ?: item.text().replaceFirst(labelNode.text(), "").trimStart(':', ' ')
                else -> item.selectFirst(".value, .stat-value, div, strong, span")?.text() ?: item.text()
            }.orEmpty().trim()
            if (name.isBlank() || value.isBlank() || name == value) null else SubmissionMetadata(name, value)
        }.distinctBy { it.label.lowercase() }

    private fun metadataValue(items: List<SubmissionMetadata>, vararg labels: String): String =
        items.firstOrNull { item -> labels.any { it.equals(item.label, true) } }?.value.orEmpty()

    private fun Element.firstAttr(vararg names: String): String? =
        names.firstNotNullOfOrNull { name -> attr(name).trim().takeIf(String::isNotBlank) }

    private fun profileImageUrl(image: Element?, baseUrl: String): String {
        if (image == null) return ""
        val responsive = image.firstAttr("srcset")?.substringBefore(',')?.trim()?.substringBefore(' ')
        return listOf(image.firstAttr("data-src", "data-original"), image.firstAttr("src"), responsive)
            .firstNotNullOfOrNull { raw ->
                absolute(raw, baseUrl).takeIf {
                    it.isNotBlank() && isFaHost(URI(it).host)
                }
            }.orEmpty()
    }

    private fun absolute(value: String?, baseUrl: String): String {
        if (value.isNullOrBlank()) return ""
        return runCatching {
            val base = URI(baseUrl)
            val reference = value.trim().replace(" ", "%20")
            val uri = if (reference.startsWith("?")) {
                URI(base.toString().substringBefore('#').substringBefore('?') + reference)
            } else base.resolve(reference)
            val safeUri = if (uri.scheme.equals("http", true) && isFaHost(uri.host)) {
                URI("https:" + uri.toString().substringAfter(':'))
            } else uri
            safeUri.takeIf {
                it.host != null && it.userInfo == null &&
                    (it.scheme.equals("https", true) || it.scheme.equals("http", true))
            }?.toString().orEmpty()
        }.getOrDefault("")
    }

    private fun faPath(value: String?, baseUrl: String): String? = runCatching {
        val uri = URI(absolute(value, baseUrl))
        uri.path.takeIf {
            uri.scheme.equals("https", true) &&
                (uri.host.equals("www.furaffinity.net", true) || uri.host.equals("furaffinity.net", true)) &&
                (uri.port == -1 || uri.port == 443)
        }
    }.getOrNull()

    private fun isFaHost(host: String?): Boolean =
        host.equals("furaffinity.net", true) || host?.endsWith(".furaffinity.net", true) == true

    private fun profileUsername(link: Element): String? =
        faPath(link.attr("href"), BASE_URL)?.let(USER_PATH::matchEntire)?.groupValues?.get(1)

    private fun Element?.nickname(): String =
        this?.closest(USERNAME_BLOCK)?.selectFirst(
            ".c-usernameBlock__displayName, .c-usernameBlockSimple__displayName",
        )?.text()?.takeIf(String::isNotBlank) ?: this?.text().orEmpty()

    private fun Element?.hasFaPlus(scope: Element?): Boolean {
        val link = this ?: return false
        val username = profileUsername(link) ?: return false
        val block = link.closest(USERNAME_BLOCK)
        if (link.containsFaPlus() || block.containsFaPlus()) return true
        if (scope == null || scope.select("a[href]").any {
                profileUsername(it)?.equals(username, ignoreCase = true) == false
            }
        ) return false
        return scope.select("img.faplus-icon, usericon-block-before img, usericon-block-after img").any {
            it.closest("a[href]")?.let(::profileUsername).let { owner ->
                (owner == null || owner.equals(username, ignoreCase = true)) && it.isFaPlusBadge()
            }
        }
    }

    private fun Element?.containsFaPlus(): Boolean = this?.select("img")?.any { it.isFaPlusBadge() } == true

    private fun Element.isFaPlusBadge(): Boolean {
        val url = absolute(attr("src"), BASE_URL).toHttpUrlOrNull() ?: return false
        return url.isHttps && url.host == "d.furaffinity.net" && url.port == 443 &&
            url.encodedPath in FA_PLUS_BADGES
    }

    private companion object {
        val MOBILE_BANNER_MEDIA = Regex("""max-width\s*:\s*799px""", RegexOption.IGNORE_CASE)
        val NOTE_PATH = Regex("""/msg/pms/(?:\d+/|view/)?(\d+)/?""")
        val MEMBERS_ONLY_NOTICE = Regex(
            """\bthe owner of this (?:page|submission) has elected to make it available to registered users only\b""",
            RegexOption.IGNORE_CASE,
        )
        const val USERNAME_BLOCK = ".c-usernameBlock, .c-usernameBlockSimple"
        val FA_PLUS_BADGES = setOf(
            "/media/static/img/icons/badges/the-golden-pawb.png",
            "/media/static/img/icons/badges/the-golden-pawb.webp",
        )
        val FILTER_FIELDS = mapOf(
            FilterField.TYPE to setOf("atype", "arttype", "type", "art-type"),
            FilterField.CATEGORY to setOf("cat", "category"),
            FilterField.SPECIES to setOf("species"),
            FilterField.GENDER to setOf("gender", "gender[]"),
        )
        val ANY_FILTER = Regex("(?:all|any|unspecified\\s*/\\s*any)(?: (?:categories|types|species|genders))?", RegexOption.IGNORE_CASE)
        const val BASE_URL = "https://www.furaffinity.net/"
        const val GALLERY_CONTAINERS = "section.gallery, #gallery-gallery, #gallery-scraps, #gallery-favorites, " +
            ".gallery, #search-results, #gallery-browse, #gallery-frontpage-submissions, #gallery-frontpage-writing"
        const val GALLERY_ITEMS = "[id^=sid-], [data-submission-id], .gallery-item, .gallery-container .thumbnail"
        const val GALLERY_IMAGE_LINKS =
            "section.gallery a[href]:has(img), .gallery a[href]:has(img), #search-results a[href]:has(img), " +
                ".gallery-container a[href]:has(img), #gallery-gallery a[href]:has(img), " +
                "#gallery-scraps a[href]:has(img), #gallery-favorites a[href]:has(img), " +
                ".featured-submission a[href]:has(img), #gallery-latest-submissions a[href]:has(img)"
        val SUBMISSION_PATH = Regex("/(?:view|full)/([0-9]+)/?")
        val JOURNAL_ID = Regex("[0-9]+")
        val JOURNAL_PATH = Regex("/journal/([0-9]+)/?")
        val JOURNAL_ACTION_TEXT = Regex(
            "^(?:view journal|(?:(?:[0-9][0-9,.]*|no)\\s+)?comments?)$",
            RegexOption.IGNORE_CASE,
        )
        val JOURNAL_TITLE_TAGS = setOf("h1", "h2", "h3", "h4")
        val USER_NAME = Regex("[A-Za-z0-9_~.-]+")
        val USER_PATH = Regex("/user/([^/]+)/?")
        val USER_GALLERY_PATH = Regex("/(?:gallery|scraps|favorites)/[^/]+(?:/folder/[^/]+)?/?")
        const val FAVORITES_SECTION = "[id*=favorite], [class*=favorites], [id*=favourites], [class*=favourites]"
        val STAT_NUMBER = Regex("[0-9][0-9,. ]*")
        val WATCH_PATH = Regex("/(?:watch|unwatch)/[^/]+/?")
        val WATCH_LIST_PATH = Regex("/watchlist/(?:by|to)/[A-Za-z0-9_~.-]+/?")
        val EMPTY_WATCH_LIST = Regex("\\b(?:no (?:users|watches|watchers|results)|not watch(?:ing|ed)|watchlist is empty)\\b", RegexOption.IGNORE_CASE)
        val PROFILE_SYSTEM_FIELD = Regex("^(?:Registered|Unique ID)\\b", RegexOption.IGNORE_CASE)
        val PROFILE_TITLE_SUFFIX = Regex("\\b(?:Registered|Unique ID)\\s*:.*", RegexOption.IGNORE_CASE)
        val PROFILE_STAT = Regex(
            "(Views|Pageviews|Submissions|Favou?rites|Favs|Comments (?:Cmts )?(?:Earned|Received|Made|Given|Posted|Sent)|Journals)\\s*:\\s*([0-9][0-9,. ]*)",
            RegexOption.IGNORE_CASE,
        )
        val FOLDER_PATH = Regex("/gallery/[^/]+/folder/[0-9]+(?:/[^/]+)?/?")
        val EMPTY_GALLERY = Regex(
            "(?:no|zero)\\s+(?:(?:new|recent|matching)\\s+)?(?:submissions?|results?|artworks?|favorites?|scraps?|items?)" +
                "|nothing to (?:show|display)|(?:gallery|favorites?|scraps?) (?:is )?empty",
            RegexOption.IGNORE_CASE,
        )
        val SUBMISSION_STAT_LABELS = setOf("views", "comments", "favorites", "favourites", "rating")
    }
}
