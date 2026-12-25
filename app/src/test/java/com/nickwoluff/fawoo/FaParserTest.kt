package com.nickwoluff.fawoo

import com.google.common.truth.Truth.assertThat
import com.nickwoluff.fawoo.data.model.ContentRating
import com.nickwoluff.fawoo.data.model.FilterField
import com.nickwoluff.fawoo.data.model.SubmissionKind
import com.nickwoluff.fawoo.data.parser.FaParser
import org.junit.Assert.assertThrows
import org.junit.Test
import org.jsoup.Jsoup

class FaParserTest {
    private val parser = FaParser()
    private val base = "https://www.furaffinity.net/"

    @Test
    fun messageRowsKeepTheirOwnDestinationAndAvatar() {
        val notifications = parser.parseNotifications(
            """
            <section id="messages-watches"><ul class="message-stream">
              <li><a href="/user/viewer/"><img class="avatar" src="//a.furaffinity.net/viewer.gif"></a>
                  <a href="/user/viewer/">Viewer</a></li>
            </ul></section>
            <section id="messages-comments-submission"><ul class="message-stream">
              <li><a href="/user/artist/">Artist</a>
                  <a href="/view/42/#cid:10">Artwork</a></li>
            </ul></section>
            <section id="messages-journals"><ul class="message-stream">
              <li><a href="/user/artist/">Artist</a>
                  <a href="/journal/43/">Journal</a></li>
            </ul></section>
            """.trimIndent(),
            "${base}msg/others/",
        )
        assertThat(notifications.map { it.url }).containsExactly(
            "${base}user/viewer/", "${base}view/42/#cid:10", "${base}journal/43/",
        ).inOrder()
        assertThat(notifications.map { it.avatarUrl }).containsExactly(
            "https://a.furaffinity.net/viewer.gif", "", "",
        ).inOrder()
        assertThat(notifications.map { it.username }).containsExactly("viewer", "artist", "artist").inOrder()
    }

    @Test
    fun notesUseTheMessageIdRatherThanTheFolderId() {
        val notes = parser.parseNotes(
            """
            <div id="notes-list">
              <div class="c-noteListItem">
                <div class="note-list-sender"><a href="/user/artist/"><img src="//a.furaffinity.net/artist.gif">Artist</a></div>
                <a class="notelink" href="/msg/pms/1/42/#message">First</a>
              </div>
              <div class="c-noteListItem">
                <div class="note-list-sender"><a href="/user/viewer/">Viewer</a></div>
                <a class="notelink" href="/msg/pms/1/43/#message">Second</a>
              </div>
            </div>
            """.trimIndent(),
            "${base}msg/pms/",
        )
        assertThat(notes.map { it.id }).containsExactly("42", "43").inOrder()
        assertThat(notes.map { it.username }).containsExactly("artist", "viewer").inOrder()
        assertThat(notes.map { it.avatarUrl }).containsExactly("https://a.furaffinity.net/artist.gif", "").inOrder()
        val detail = parser.parseNote(
            """
            <section>
              <div class="message-center-note-information addresses"><h2>First</h2><a href="/user/artist/">Artist</a></div>
              <div class="section-body"><div class="user-submitted-links">Private message</div></div>
            </section>
            """.trimIndent(),
            notes.first().url,
        )
        assertThat(detail.subject).isEqualTo("First")
        assertThat(detail.username).isEqualTo("artist")
        assertThat(detail.bodyHtml).isEqualTo("Private message")
    }

    @Test
    fun journalBodyTakesPrecedenceOverItsDecorativeHeader() {
        val journal = parser.parseJournal(
            """
            <userpage-nav-header>
              <a class="c-usernameBlock__displayName" href="/user/example/">Example</a>
            </userpage-nav-header>
            <section>
              <h3>Announcement title</h3>
              <span class="popup_date" title="July 2, 2026">5 months ago</span>
              <div class="journal-header user-submitted-links">Support links</div>
              <div class="journal-content user-submitted-links">Announcement body</div>
            </section>
            """.trimIndent(), "123456", "${base}journal/123456/",
        )
        assertThat(journal.title).isEqualTo("Announcement title")
        assertThat(journal.author).isEqualTo("Example")
        assertThat(journal.postedAt).isEqualTo("July 2, 2026")
        assertThat(journal.bodyHtml).isEqualTo("Announcement body")
    }

    @Test
    fun journalListIgnoresCommentCountLinksAndKeepsArticleTitles() {
        val page = parser.parseJournals(
            """
            <section id="jid:1001">
              <div class="section-header">
                <h2>Opening announcement</h2>
              </div>
              <div class="section-body journal-body-theme">
                <div class="journal-body user-submitted-links">First journal body</div>
              </div>
              <div class="section-footer">
                <a href="/journal/1001/"><span>0</span> Comments</a> |
                <a href="/journal/1001/">View Journal</a>
              </div>
            </section>
            <section id="jid:1002">
              <div class="section-header">
                <h2>Commission queue update</h2>
              </div>
              <div class="section-body journal-body-theme">
                <div class="journal-body user-submitted-links">Second journal body</div>
              </div>
              <div class="section-footer">
                <a href="/journal/1002/"><span>12</span> comments</a> |
                <a href="/journal/1002/">View Journal</a>
              </div>
            </section>
            """.trimIndent(),
            "example",
            "${base}journals/example/",
        )

        assertThat(page.items.map { it.id }).containsExactly("1001", "1002").inOrder()
        assertThat(page.items.map { it.title }).containsExactly(
            "Opening announcement",
            "Commission queue update",
        ).inOrder()
        assertThat(page.items.map { it.pageUrl }).containsExactly(
            "${base}journal/1001/",
            "${base}journal/1002/",
        ).inOrder()
    }

    @Test
    fun membersOnlySubmissionNoticeIsDistinctFromSubmissionContent() {
        val notice = "The owner of this page has elected to make it available to registered users only."
        assertThat(parser.isMembersOnlySubmission(Jsoup.parse(
            """
            <main id="main-window">
              <section class="aligncenter notice-message user-submitted-links">
                <div class="section-body alignleft"><div class="redirect-message">
                  <p class="link-override">$notice<br>To view the contents of this page please
                    <a href="/login?ref=%2Fview%2F123456%2F">log in</a> or
                    <a href="/register/">create an account</a>.
                  </p>
                </div></div>
              </section>
            </main>
            """.trimIndent(),
        ))).isTrue()
        assertThat(parser.isMembersOnlySubmission(Jsoup.parse(
            "<main><div class='submission-description'>$notice</div></main>",
        ))).isFalse()
        assertThat(parser.isMembersOnlySubmission(Jsoup.parse(
            "<main><section class='notice-message'><div class='redirect-message'>This submission contains Mature or Adult content.</div></section></main>",
        ))).isFalse()
    }

    @Test
    fun siteNewsUsesOfficialLinkAndIgnoresHiddenBanner() {
        val banner = """
            <div id="news">
                <a id="c-newsBlockDismiss" href="#">Close</a>
                <a href="https://example.org/unrelated">External link</a>
                <a href="/journal/123456/">Current site news (G)</a>
            </div>
        """.trimIndent()
        val news = parser.readSiteNews(Jsoup.parse(banner), base)
        assertThat(news?.text).isEqualTo("Current site news (G)")
        assertThat(news?.url).isEqualTo("${base}journal/123456/")
        assertThat(parser.readSiteNews(Jsoup.parse(banner.replace("id=\"news\"", "id=\"news\" hidden")), base)).isNull()
        assertThat(parser.readSiteNews(Jsoup.parse("<main></main>"), base)).isNull()
        assertThat(parser.readSiteNews(Jsoup.parse(banner), "https://example.org/")).isNull()
    }

    @Test
    fun watchListOnlyMarksTheOwnerOfAnOfficialGoldenPaw() {
        val page = parser.parseWatchList(
            """
            <main>
              <div class="watch-list-items">
                <usericon-block-before><picture><img class="userIcon faplus-icon"
                  src="//d.furaffinity.net/media/static/img/icons/badges/the-golden-pawb.png"></picture></usericon-block-before>
                <span class="c-usernameBlockSimple"><a href="/user/member/">Member Name</a></span>
              </div>
              <div class="watch-list-items">
                <img class="faplus-icon" src="https://example.org/media/static/img/icons/badges/the-golden-pawb.png">
                <span class="c-usernameBlockSimple"><a href="/user/guest/">Guest Name</a></span>
              </div>
              <div class="watch-list-items">
                <a href="/user/other/">Other Name</a>
                <span class="c-usernameBlockSimple"><a href="/user/member/"><img class="faplus-icon"
                  src="//d.furaffinity.net/media/static/img/icons/badges/the-golden-pawb.png"></a></span>
              </div>
            </main>
            """.trimIndent(), "${base}watchlist/by/creator/",
        )
        assertThat(page.items.map { it.username to it.hasFaPlus }).containsExactly(
            "member" to true, "guest" to false, "other" to false,
        ).inOrder()
    }

    @Test
    fun `parses gallery cards and opaque next page`() {
        val page = parser.parseFeed(
            FEED_HTML,
            "https://www.furaffinity.net/browse/",
        )

        assertThat(page.items).hasSize(2)
        assertThat(page.items.first().id).isEqualTo("60099018")
        assertThat(page.items.first().title).isEqualTo("Commission 13")
        assertThat(page.items.first().author).isEqualTo("iresuds")
        assertThat(page.items.first().rating).isEqualTo(ContentRating.GENERAL)
        assertThat(page.items.first().kind).isEqualTo(SubmissionKind.IMAGE)
        assertThat(page.items.first().thumbnailUrl).isEqualTo("https://t.furaffinity.net/60099018.jpg")
        assertThat(page.nextUrl).contains("page=2")
    }

    @Test
    fun `parses submission details and extracts action fields`() {
        val detail = parser.parseSubmission(
            SUBMISSION_HTML,
            id = "49338772",
            baseUrl = "https://www.furaffinity.net/view/49338772/",
        )

        assertThat(detail.title).isEqualTo("The hookah")
        assertThat(detail.author).isEqualTo("AnnetPeas")
        assertThat(detail.rating).isEqualTo(ContentRating.GENERAL)
        assertThat(detail.mediaUrl).isEqualTo(
            "https://d.furaffinity.net/art/annetpeas/1665402309/the-hookah.png",
        )
        assertThat(detail.favoriteUrl).contains("/fav/49338772/")
        assertThat(detail.commentFields.map { it.name }).containsExactly("f", "action")
        assertThat(detail.comments).hasSize(1)
        assertThat(detail.comments.first().author).isEqualTo("Commenter")
    }

    @Test
    fun `parses current comment container markup`() {
        val detail = parser.parseSubmission(
            """
            <html><body>
              <h1 class="submission-title">Comment markup</h1>
              <div id="comments-submission">
                <div class="comment_container" data-timestamp="1797077893">
                  <a id="cid:194835834" class="comment_anchor"></a>
                  <comment-container>
                    <div class="avatar">
                      <a href="/user/rumok/"><img class="comment_useravatar" src="//a.furaffinity.net/rumok.gif"></a>
                    </div>
                    <div class="comment-content">
                      <comment-username>
                        <div class="c-usernameBlock">
                          <a class="c-usernameBlock__displayName" href="/user/rumok/">Rumo_K</a>
                          <a class="c-usernameBlock__userName" href="/user/rumok/">rumok</a>
                        </div>
                      </comment-username>
                      <comment-date><span class="popup_date">several minutes ago</span></comment-date>
                      <comment-user-text class="comment_text">
                        <div class="user-submitted-links">Answer</div>
                      </comment-user-text>
                    </div>
                  </comment-container>
                </div>
              </div>
            </body></html>
            """.trimIndent(),
            id = "67320991",
            baseUrl = "https://www.furaffinity.net/view/67320991/",
        )

        assertThat(detail.comments).hasSize(1)
        assertThat(detail.comments.first().id).isEqualTo("194835834")
        assertThat(detail.comments.first().author).isEqualTo("Rumo_K")
        assertThat(detail.comments.first().bodyHtml).contains("Answer")
    }

    @Test
    fun readsProfileBannerWithTheSiteHeaderAsFallback() {
        val siteBanner = """
            <div id="header"><site-banner><picture>
                <source media="(max-width: 799px)" srcset="//d.furaffinity.net/media/banners/modern/site_mobile.jpg">
                <source media="(min-width: 800px)" srcset="//d.furaffinity.net/media/banners/modern/site.jpg">
                <img src="//d.furaffinity.net/media/banners/modern/site.jpg">
            </picture></site-banner></div>
        """.trimIndent()
        val personalBanner = """
            <div class="userpage-banner">
                <img src="/placeholder.png" data-src="//a.furaffinity.net/banner/profile.png">
            </div>
        """.trimIndent()
        val pageUrl = "${base}user/example_user/"
        val siteProfile = parser.parseUser(siteBanner + USER_HTML, "example_user", pageUrl)
        assertThat(siteProfile.bannerUrl)
            .isEqualTo("https://d.furaffinity.net/media/banners/modern/site.jpg")
        assertThat(siteProfile.mobileBannerUrl)
            .isEqualTo("https://d.furaffinity.net/media/banners/modern/site_mobile.jpg")
        assertThat(parser.parseUser(siteBanner + personalBanner + USER_HTML, "example_user", pageUrl).bannerUrl)
            .isEqualTo("https://a.furaffinity.net/banner/profile.png")
        assertThat(parser.parseUser(USER_HTML, "example_user", pageUrl).bannerUrl).isEmpty()
    }

    @Test
    fun `parses user profile`() {
        val profile = parser.parseUser(
            USER_HTML,
            username = "example_user",
            baseUrl = "https://www.furaffinity.net/user/example_user/",
        )

        assertThat(profile.displayName).isEqualTo("Example User")
        assertThat(profile.avatarUrl).isEqualTo("https://a.furaffinity.net/example.gif")
        assertThat(profile.title).isEqualTo("Digital Artist")
        assertThat(profile.isWatched).isTrue()
    }

    @Test
    fun emptyGalleryScrapsAndFavoritesAreValidPages() {
        listOf("gallery", "scraps", "favorites").forEach { section ->
            val page = parser.parseFeed(
                """
                    <html><body>
                      <userpage-nav-header><a href="/user/creator/">Creator</a></userpage-nav-header>
                      <nav class="userpage-nav"><a href="/$section/creator/">$section</a></nav>
                      <main id="userpage"><div>There are no submissions to list</div></main>
                    </body></html>
                """.trimIndent(),
                "${base}$section/creator/",
            )
            assertThat(page.items).isEmpty()
            assertThat(page.nextUrl).isNull()
        }
    }

    @Test
    fun emptyGalleryDetectionDoesNotDiscardUnreadableCards() {
        val html = """
            <section class="gallery"><figure id="sid-1"><img src="/preview.png"></figure></section>
            <div class="notice">There are no comments</div>
        """.trimIndent()
        assertThrows(IllegalStateException::class.java) {
            parser.parseFeed(html, "${base}gallery/creator/")
        }
    }

    @Test
    fun explicitEmptyGalleryMessageIsRecognizedWithoutCards() {
        val page = parser.parseFeed(
            """<main class="gallery-empty">This gallery has no submissions yet.</main>""",
            "${base}gallery/creator/",
        )
        assertThat(page.items).isEmpty()
    }

    @Test
    fun `detects login and malformed pages`() {
        assertThat(parser.isLoginPage("<form action=\"/login/\"><input name=\"loginname\"></form>")).isTrue()
        assertThrows(IllegalStateException::class.java) {
            parser.parseFeed("<html><body>No cards</body></html>", "https://www.furaffinity.net/")
        }
    }

    @Test
    fun `sanitizes scripts and inline handlers`() {
        val clean = parser.sanitize(
            "<p onclick=\"steal()\">Safe <a href=\"https://example.test\">link</a></p>" +
                "<script>alert(1)</script><img src=\"https://a.furaffinity.net/a.png\" onerror=\"x()\">",
        )

        assertThat(clean).doesNotContain("script")
        assertThat(clean).doesNotContain("onclick")
        assertThat(clean).doesNotContain("onerror")
        assertThat(clean).contains("https://example.test")
    }

    @Test
    fun parsesLinkedThumbnailsAndQueryPagination() {
        val gallery = parser.parseFeed(
            """
                <section id="gallery-gallery">
                  <a href="https://www.furaffinity.net/full/182/">
                    <img data-src="//t.furaffinity.net/182.jpg" width="180" height="300" alt="Portrait">
                  </a>
                  <a href="/view/183/"><img src="/images/square.jpg" alt="Square"></a>
                </section>
                <a rel="next" href="?cursor=q7">Next</a>
            """.trimIndent(),
            "https://www.furaffinity.net/gallery/example/folder/32/",
        )
        assertThat(gallery.items.map { it.id }).containsExactly("182", "183").inOrder()
        assertThat(gallery.items.first().thumbnailAspectRatio).isEqualTo(0.6f)
        assertThat(gallery.items.first().title).isEqualTo("Portrait")
        assertThat(gallery.nextUrl).isEqualTo("https://www.furaffinity.net/gallery/example/folder/32/?cursor=q7")
        assertThat(parser.parseFeed("<section class='gallery'></section>", "https://www.furaffinity.net/gallery/example/")
            .items).isEmpty()
    }

    @Test
    fun parsesSubmissionMetadataFoldersAndRelatedMedia() {
        val detail = parser.parseSubmission(
            """
                <header class="submission-header">
                  <h1 class="submission-title">Study notes</h1>
                  <a href="/user/illustrator/">Illustrator</a><time datetime="2026-11-18"></time>
                </header>
                <div class="submission-content">
                  <video><source src="//d.furaffinity.net/art/example/video.mp4"></video>
                </div>
                <div class="submission-sidebar">
                  <dl><dt>Category</dt><dd>Artwork</dd><dt>Resolution</dt><dd>840 × 1200</dd>
                    <dt>Rating</dt><dd>Mature</dd><dt>Views</dt><dd>810</dd></dl>
                  <a href="/gallery/illustrator/folder/32/Studies">Studies</a>
                </div>
                <div class="tags-row"><a href="/search/?q=study">study</a></div>
                <div class="mini-gallery"><a href="/view/189/"><img src="//t.furaffinity.net/189.jpg"></a></div>
            """.trimIndent(),
            "188",
            "https://www.furaffinity.net/view/188/",
        )
        assertThat(detail.authorUrl).isEqualTo("https://www.furaffinity.net/user/illustrator/")
        assertThat(detail.postedAt).isEqualTo("2026-11-18")
        assertThat(detail.views).isEqualTo("810")
        assertThat(detail.kind).isEqualTo(SubmissionKind.VIDEO)
        assertThat(detail.rating).isEqualTo(ContentRating.MATURE)
        assertThat(detail.metadata.map { it.label }).containsExactly("Category", "Resolution")
        assertThat(detail.keywords).containsExactly("study")
        assertThat(detail.folders.single().url).endsWith("/gallery/illustrator/folder/32/Studies")
        assertThat(detail.related.single().id).isEqualTo("189")
        assertThat(detail.commentAction).isEmpty()
    }

    @Test
    fun recognizesAlternateProfileAndRejectsUnrelatedDocument() {
        val url = "https://www.furaffinity.net/user/illustrator/"
        val profile = parser.parseUser(
            """
                <header id="user-profile-header"><h1>Illustrator</h1></header>
                <div id="userpage-profile"><p>Profile</p></div>
                <div id="commission-status">Open</div>
                <ul id="user-stats"><li><b>Views:</b> 20</li></ul>
                <div id="user-contacts"><a href="https://example.org/">Portfolio</a></div>
            """.trimIndent(),
            "illustrator",
            url,
        )
        assertThat(profile.views).isEqualTo("20")
        assertThat(profile.commissionStatus).isEqualTo("Open")
        assertThat(profile.contacts.single().label).isEqualTo("Portfolio")
        assertThrows(IllegalStateException::class.java) {
            parser.parseUser("<main>Missing</main>", "illustrator", url)
        }
        assertThat(parser.parseCurrentUsername("<div data-username='illustrator'>Other account</div>")).isNull()
    }

    @Test
    fun parsesClassicUserStatsAndFiltersSystemFields() {
        val profile = parser.parseUser(
            """
              <userpage-nav-header>
                <a class="c-usernameBlock__displayName" href="/user/artist/">Artist</a>
                <span class="user-title">Illustrator | <span class="popup_date" title="Jan 1, 2024">joined</span> | <a href="/user/id:123/">Unique ID</a></span>
              </userpage-nav-header>
              <div class="userpage-profile"><p>About me</p></div>
              <section class="userpage-left-column">
                <div class="table">
                  <div class="cell"><span class="highlight">Views:</span> 120<br>
                    <span class="highlight">Submissions:</span> 15<br>
                    <span class="highlight">Favs:</span> 42</div>
                  <div class="cell">
                    <span class="highlight"><span class="hideonmobile">Comments</span>
                      <span class="hideondesktop">Cmts</span> Earned:</span> 8<br>
                    <span class="highlight"><span class="hideonmobile">Comments</span>
                      <span class="hideondesktop">Cmts</span> Made:</span> 11<br>
                    <span class="highlight">Journals:</span> 3
                  </div>
                </div>
              </section>
              <div id="userpage-contact-item">
                <div class="table-row"><div>Website</div>https://example.com</div>
                <div class="table-row"><div>Registered</div>hidden</div>
                <div class="table-row"><div>Unique ID</div>123</div>
              </div>
              <a href="/watchlist/to/artist/">Watchers 2</a>
              <a href="/watchlist/by/artist/">Watching 4</a>
              <meta property="og:url" content="https://www.furaffinity.net/user/artist/">
            """.trimIndent(),
            "artist",
            "https://www.furaffinity.net/user/artist/",
        )
        assertThat(profile.views).isEqualTo("120")
        assertThat(profile.submissions).isEqualTo("15")
        assertThat(profile.favorites).isEqualTo("42")
        assertThat(profile.commentsReceived).isEqualTo("8")
        assertThat(profile.commentsPosted).isEqualTo("11")
        assertThat(profile.journals).isEqualTo("3")
        assertThat(profile.personalDetails.map { it.label }).containsExactly("Website")
        assertThat(profile.title).isEqualTo("Illustrator")
    }

    @Test
    fun parsesFollowingAndFollowerListsAndPreservesPagination() {
        val users = parser.parseWatchList(
            """
              <section class="watch-list">
                <div class="watch-list-items">
                  <a href="/user/artist/"><img src="//a.furaffinity.net/artist.gif">Artist Display</a>
                </div>
                <div class="floatright"><form method="get" action="/watchlist/by/me/">
                  <input name="page" value="2">
                </form></div>
              </section>
            """.trimIndent(),
            "https://www.furaffinity.net/watchlist/by/me/",
        )
        assertThat(users.items.single().username).isEqualTo("artist")
        assertThat(users.items.single().displayName).isEqualTo("Artist Display")
        assertThat(users.items.single().avatarUrl).isEqualTo("https://a.furaffinity.net/artist.gif")
        assertThat(users.nextUrl).isEqualTo("https://www.furaffinity.net/watchlist/by/me/?page=2")

        val empty = parser.parseWatchList(
            """<main>No users to show</main><section class="watch-list"></section>""",
            "https://www.furaffinity.net/watchlist/to/me/",
        )
        assertThat(empty.items).isEmpty()
        assertThat(empty.nextUrl).isNull()
    }

    @Test
    fun readsBrowseFormAndKeepsGenderWhenPaging() {
        val form = requireNotNull(parser.parseBrowseFilterForm(
            """
              <form method="get">
                <select name="cat"><option value="1">All</option><option value="2">Artwork (Digital)</option></select>
                <select name="atype"><option value="1">All</option><option value="4">Anime</option></select>
                <select name="species"><option value="1">Unspecified / Any</option><option value="14">Wolf</option></select>
                <select name="gender"><option value="">Any</option><option value="male">Male</option></select>
                <select name="perpage"><option value="48" selected>48</option></select>
                <input type="submit" name="go" value="Apply">
              </form>
            """.trimIndent(),
            "${base}browse/",
        ))
        assertThat(form.controls.getValue(FilterField.SPECIES).second.single().label).isEqualTo("Wolf")
        assertThat(form.defaults.associate { it.name to it.value }).containsAtLeast(
            "cat", "1", "gender", "", "perpage", "48", "go", "Apply",
        )
        val page = parser.parseFeed(
            """
              <section class="gallery"><figure id="sid-1"><a href="/view/1/"><img src="//t.furaffinity.net/1.jpg"></a></figure></section>
              <form method="get"><input name="cat" value="2"><input name="page" value="2"><button type="submit">Next</button></form>
            """.trimIndent(),
            "${base}browse/?cat=2&gender=male&page=1",
        )
        assertThat(page.nextUrl).contains("gender=male")
        assertThat(page.nextUrl).contains("page=2")
        assertThat(page.nextUrl).doesNotContain("page=1")
    }

    @Test
    fun paginationFormUsesNextButtonNameAndValue() {
        val page = parser.parseFeed(
            """
              <section class="gallery">
                <figure id="sid-1"><a href="/view/1/"><img src="//t.furaffinity.net/1.jpg"></a></figure>
              </section>
              <form class="c-paginationForm" method="GET" action="/search/">
                <input type="hidden" name="q" value="tes">
                <select name="page"><option value="1" selected>1</option><option value="2">2</option></select>
                <button type="submit" name="page" value="2">Next</button>
              </form>
            """.trimIndent(),
            "${base}search/?q=tes&order-by=date&order-direction=desc",
        )
        assertThat(page.nextUrl).contains("q=tes")
        assertThat(page.nextUrl).contains("page=2")
        assertThat(page.nextUrl).doesNotContain("page=1")
    }

    @Test
    fun parsesLazyAccountAvatarAndIndexedGalleryTags() {
        val account = parser.parseAccount(
            """<a id="my-username" href="/user/creator/"><img data-src="//a.furaffinity.net/creator.gif"></a>""",
            base,
        )
        assertThat(account?.username).isEqualTo("creator")
        assertThat(account?.avatarUrl).isEqualTo("https://a.furaffinity.net/creator.gif")
        val feed = parser.parseFeed(
            """
            <section class="gallery"><figure id="sid-1" data-tags="solo_female landscape" data-species="wolf">
              <a href="/view/1/"><img src="//t.furaffinity.net/1.jpg"></a>
            </figure></section>
            """.trimIndent(),
            base,
        )
        assertThat(feed.items.single().tags).containsExactly("solo_female", "landscape")
        assertThat(feed.items.single().species).isEqualTo("wolf")
    }

    @Test
    fun keepsOfficialChoiceValuesAndGroups() {
        val html = """
            <form action="/search/" method="get">
              <input name="q">
              <select name="species">
                <option value="1">All Species</option>
                <optgroup label="Felines"><option value="42">Housecat</option></optgroup>
                <optgroup label="Unavailable" disabled><option value="43">Hidden</option></optgroup>
              </select>
              <label><input type="checkbox" name="gender[]" value="2">Female</label>
            </form>
        """.trimIndent()
        val catalog = parser.parseFilterCatalog(html, base)
        val species = catalog.getValue(FilterField.SPECIES).choices.single()
        assertThat(species.label).isEqualTo("Housecat")
        assertThat(species.value).isEqualTo("42")
        assertThat(species.group).isEqualTo("Felines")
        val form = requireNotNull(parser.parseSearchFilterForm(html, base))
        assertThat(form.action).isEqualTo("${base}search/")
        assertThat(form.controls.getValue(FilterField.SPECIES).first).isEqualTo("species")
        assertThat(form.controls.getValue(FilterField.GENDER).second.single().label).isEqualTo("Female")
    }

    @Test
    fun recentWorksExcludeFavoritesAndOtherArtists() {
        val html = """
            <section class="gallery" id="gallery-latest-favorites">
              <figure id="sid-7"><a href="/view/7/"><img src="//t.furaffinity.net/7.jpg"></a></figure>
            </section>
            <section class="gallery" id="gallery-latest-submissions">
              <figure id="sid-8"><a href="/view/8/"><img src="//t.furaffinity.net/8.jpg"></a></figure>
              <figure id="sid-9"><a href="/view/9/"><img src="//t.furaffinity.net/9.jpg"></a>
              <figcaption><a href="/user/someone-else/">Someone else</a></figcaption></figure>
              <div class="favorites">
                <figure id="sid-10"><a href="/view/10/"><img src="//t.furaffinity.net/10.jpg"></a></figure>
              </div>
            </section>
        """.trimIndent()
        val preview = parser.parseProfilePreview(html, "${base}user/creator/")
        assertThat(preview.items.map { it.id }).containsExactly("8")
    }

    @Test
    fun readsAvatarFromCurrentProfileHeaderInsteadOfAccountNav() {
        val html = """
            <img class="loggedin_user_avatar" src="//a.furaffinity.net/me.gif">
            <userpage-nav-header>
              <userpage-nav-avatar><img src="//a.furaffinity.net/artist/A B.gif"></userpage-nav-avatar>
              <a class="c-usernameBlock__displayName" href="/user/artist/">Artist Name</a>
              <userpage-nav-user-details>
                <span class="user-title">Artist | <span class="popup_date" data-time="1704067200" title="Jan 1, 2024">2 years ago</span></span>
              </userpage-nav-user-details>
            </userpage-nav-header>
        """.trimIndent()
        val user = parser.parseUser(html, "artist", "${base}user/artist/")
        assertThat(user.avatarUrl).isEqualTo("https://a.furaffinity.net/artist/A%20B.gif")
        assertThat(user.displayName).isEqualTo("Artist Name")
        assertThat(user.username).isEqualTo("artist")
        assertThat(user.joinedAtEpochSeconds).isEqualTo(1704067200L)
        assertThat(user.joinDate).isEqualTo("Jan 1, 2024")
        assertThat(user.title).isEqualTo("Artist")
    }

    @Test
    fun favoriteActionPreservesServerFieldsAndIgnoresDifferentSubmission() {
        val html = """
            <h1 class="submission-title">Artwork</h1>
            <div class="submission-page-stats">
              <div><div>18</div></div><div><div>2</div></div><div><div>1,234</div></div>
            </div>
            <div id="submission-options">
              <a href="/fav/5/?key=wrong">Favorite</a>
              <a href="https://example.test/fav/6/?key=wrong">Favorite</a>
              <form action="/unfav/6/?key=provided" method="post">
                <input name="token" type="hidden" value="mock">
              </form>
            </div>
        """.trimIndent()
        val detail = parser.parseSubmission(html, "6", "${base}view/6/")
        assertThat(detail.favoriteCount).isEqualTo("1,234")
        assertThat(detail.isFavorite).isTrue()
        assertThat(detail.favoriteUrl).isEmpty()
        val form = requireNotNull(detail.favoriteForm)
        assertThat(form.action).isEqualTo("${base}unfav/6/?key=provided")
        assertThat(form.fields.single().value).isEqualTo("mock")
    }

    private companion object {
        const val FEED_HTML = """
            <html><body>
            <section class="gallery">
              <figure id="sid-60099018" class="r-general t-image u-iresuds">
                <a href="/view/60099018/"><img src="//t.furaffinity.net/60099018.jpg"></a>
                <figcaption>
                  <p><a href="/view/60099018/" title="Commission 13">Commission 13</a></p>
                  <p>by <a href="/user/iresuds/">iresuds</a></p>
                </figcaption>
              </figure>
              <figure id="sid-60099019" class="r-mature t-text u-writer">
                <a href="/view/60099019/"><img src="//t.furaffinity.net/60099019.jpg"></a>
                <figcaption>
                  <p><a href="/view/60099019/" title="Story">Story</a></p>
                  <p>by <a href="/user/writer/">writer</a></p>
                </figcaption>
              </figure>
            </section>
            <form method="get">
              <input type="hidden" name="page" value="2">
              <button type="submit">Next</button>
            </form>
            </body></html>
        """

        const val SUBMISSION_HTML = """
            <html><body>
            <div class="submission-description-artist">
              <img class="submission-user-icon avatar" src="//a.furaffinity.net/annetpeas.gif">
              <a href="/user/annetpeas/">AnnetPeas</a>
              <span class="popup_date" title="October 10, 2022"></span>
            </div>
            <div class="submission-title"><h2>The hookah</h2></div>
            <img id="submissionImg"
                 data-fullview-src="//d.furaffinity.net/art/annetpeas/1665402309/the-hookah.png"
                 data-preview-src="//t.furaffinity.net/49338772@600.jpg">
            <div class="submission-page-stats">
              <div title="Views"><div>810</div><div class="highlight">Views</div></div>
              <div title="Comments"><div>1</div><div class="highlight">Comments</div></div>
              <div title="Favorites"><div>65</div><div class="highlight">Favorites</div></div>
            </div>
            <a href="/fav/49338772/?key=abc">+Fav</a>
            <a href="//d.furaffinity.net/art/annetpeas/1665402309/the-hookah.png">Download</a>
            <div class="c-contentRating--general">General</div>
            <div class="submission-description-text user-submitted-links">
              A safe description with <a href="https://example.test">a link</a>.
            </div>
            <form id="add_comment_form" action="/view/49338772/" method="post">
              <input type="hidden" name="f" value="0">
              <input type="hidden" name="action" value="reply">
            </form>
            <div id="comments-submission">
              <article class="comment" data-comment-id="123">
                <a href="/user/commenter/">Commenter</a>
                <span class="comment-date">today</span>
                <div class="comment-user-text">Nice work</div>
              </article>
            </div>
            </body></html>
        """

        const val USER_HTML = """
            <html><body>
            <div class="userpage-header">
              <h1>Example User</h1>
              <div class="user-title">Digital Artist</div>
              <img class="avatar" src="//a.furaffinity.net/example.gif">
            </div>
            <a href="/unwatch/example_user/">Unwatch</a>
            <div class="userpage-profile"><div class="user-submitted-links">Profile text</div></div>
            </body></html>
        """
    }
}
