package com.nickwoluff.fawoo

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.nickwoluff.fawoo.data.parser.FaParser
import com.nickwoluff.fawoo.data.model.DirectoryPage
import com.nickwoluff.fawoo.data.model.FeedUiState
import com.nickwoluff.fawoo.data.model.InboxTab
import com.nickwoluff.fawoo.data.model.InboxUiState
import com.nickwoluff.fawoo.data.model.LoadState
import com.nickwoluff.fawoo.data.model.Paged
import com.nickwoluff.fawoo.data.model.ProfileTab
import com.nickwoluff.fawoo.data.model.ProfileUiState
import com.nickwoluff.fawoo.data.model.SessionState
import com.nickwoluff.fawoo.ui.screens.ProfileScreen
import com.nickwoluff.fawoo.ui.screens.InboxScreen
import androidx.test.platform.app.InstrumentationRegistry
import com.nickwoluff.fawoo.data.model.FilterChoice
import com.nickwoluff.fawoo.data.model.FilterField
import com.nickwoluff.fawoo.data.model.FilterMenu
import com.nickwoluff.fawoo.data.preferences.FeedOptions
import com.nickwoluff.fawoo.ui.components.AccountNames
import com.nickwoluff.fawoo.ui.components.FeedOptionsContent
import com.nickwoluff.fawoo.ui.components.OptionsDrawer
import com.nickwoluff.fawoo.ui.theme.FawTheme
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import kotlin.math.abs

@RunWith(AndroidJUnit4::class)
class OptionsDrawerTest {
    @get:Rule
    val compose = createComposeRule()

    @Test
    fun inboxOnlyRequestsNotesAfterOpeningTheirTab() {
        val requests = mutableListOf<InboxTab>()
        compose.setContent {
            var tab by remember { mutableStateOf(InboxTab.NOTIFICATIONS) }
            FawTheme {
                InboxScreen(
                    state = InboxUiState(LoadState.Ready(emptyList()), LoadState.Ready(emptyList())),
                    session = SessionState.LoggedIn("artist"),
                    selectedTab = tab,
                    onSelectTab = { tab = it },
                    onLoad = { target, _ -> requests.add(target) },
                    onOpenMenu = {}, onOptions = {}, onLogin = {}, onVerify = {}, onOpenWeb = {},
                )
            }
        }
        compose.runOnIdle { assertTrue(requests == listOf(InboxTab.NOTIFICATIONS)) }
        val notes = InstrumentationRegistry.getInstrumentation().targetContext.getString(R.string.notes_tab)
        compose.onNodeWithText(notes).performClick()
        compose.runOnIdle { assertTrue(requests == listOf(InboxTab.NOTIFICATIONS, InboxTab.NOTES)) }
    }

    @Test
    fun ratingsToggleIndependentlyAndLongSpeciesMenuScrolls() {
        val resources = InstrumentationRegistry.getInstrumentation().targetContext.resources
        val adult = resources.getString(R.string.rating_adult)
        val mature = resources.getString(R.string.rating_mature)
        val species = (1..48).map { FilterChoice(it.toString(), "Species $it") }
        compose.setContent {
            var value by remember { mutableStateOf(FeedOptions()) }
            var titles by remember { mutableStateOf(false) }
            FawTheme {
                OptionsDrawer(visible = true, onDismiss = {}) {
                    FeedOptionsContent(value, { value = it }, titles, { titles = it },
                        mapOf(FilterField.SPECIES to FilterMenu(species)))
                }
            }
        }
        val rating = compose.onNodeWithText(resources.getString(R.string.filter_rating), useUnmergedTree = true)
            .assertIsDisplayed().fetchSemanticsNode().boundsInRoot
        val choices = listOf(R.string.rating_general, R.string.rating_mature, R.string.rating_adult).map { label ->
            compose.onNodeWithText(resources.getString(label)).assertIsDisplayed().fetchSemanticsNode().boundsInRoot
        }
        choices.forEach { bounds ->
            assertTrue(bounds.left >= rating.right)
            assertTrue(abs(bounds.center.y - rating.center.y) < 2f)
        }
        choices.zipWithNext().forEach { (left, right) -> assertTrue(left.right <= right.left) }
        compose.onNodeWithText(adult).assertIsSelected().performClick().assertIsNotSelected()
        compose.onNodeWithText(mature).assertIsSelected()
        compose.onNodeWithText(resources.getString(R.string.submission_species)).performScrollTo().performClick()
        val last = compose.onNodeWithText("Species 48")
        last.performScrollTo().assertIsDisplayed().performClick()
        compose.onNodeWithText("Species 48").assertIsDisplayed()
    }

    @Test
    fun registrationStaysVisibleWhileEmptyGalleryAndScrapsAreSelected() {
        val resources = InstrumentationRegistry.getInstrumentation().targetContext.resources
        val profile = FaParser().parseUser(
            """
                <userpage-nav-header>
                    <a class="c-usernameBlock__displayName" href="/user/artist/">Artist Name</a>
                    <span class="user-title"><span class="popup_date" title="January 2024">some time ago</span></span>
                </userpage-nav-header>
            """.trimIndent(),
            "artist",
            "https://www.furaffinity.net/user/artist/",
        )
        compose.setContent {
            var selected by remember { mutableStateOf(ProfileTab.ABOUT) }
            FawTheme {
                ProfileScreen(
                    state = ProfileUiState(LoadState.Ready(DirectoryPage(profile, Paged(emptyList())))),
                    feed = FeedUiState(LoadState.Ready(Paged(emptyList()))),
                    session = SessionState.LoggedOut,
                    ownProfile = false,
                    selectedTab = selected,
                    onLoad = {},
                    onTabSelected = { selected = it },
                    onLoadMore = {},
                    onLogin = {},
                    onLogout = {},
                    onVerify = {},
                    onOpenWeb = {},
                    onSubmission = {},
                    onJournal = {},
                    onToggleWatch = {},
                    showTitles = true,
                    onShowTitles = {},
                    onMessage = {},
                )
            }
        }
        val name = compose.onNodeWithText("Artist Name").assertIsDisplayed().fetchSemanticsNode().boundsInRoot
        val watchButton = compose.onNodeWithText(resources.getString(R.string.action_watch))
            .assertIsDisplayed().fetchSemanticsNode().boundsInRoot
        val messageButton = compose.onNodeWithText(resources.getString(R.string.action_message))
            .assertIsDisplayed().fetchSemanticsNode().boundsInRoot
        assertTrue(watchButton.left > name.right && messageButton.left > name.right)
        assertTrue(watchButton.bottom <= messageButton.top)
        assertTrue(abs(watchButton.right - messageButton.right) < 1f)
        val registered = resources.getString(R.string.profile_joined, "January 2024")
        compose.onNodeWithText(registered).assertIsDisplayed()
        listOf(R.string.gallery_tab, R.string.scraps_tab).forEach { tab ->
            compose.onNodeWithText(resources.getString(tab)).performClick()
            compose.onNodeWithText(registered).assertIsDisplayed()
            compose.onNodeWithText(resources.getString(R.string.empty_feed)).assertIsDisplayed()
        }
    }

    @Test
    fun displayNameAndUniqueHandleAppearOnSeparateLines() {
        compose.setContent {
            FawTheme { AccountNames("nickwoluff", "Nick Woluff", centered = true) }
        }
        val display = compose.onNodeWithText("Nick Woluff").assertIsDisplayed().fetchSemanticsNode().boundsInRoot
        val handle = compose.onNodeWithText("@nickwoluff").assertIsDisplayed().fetchSemanticsNode().boundsInRoot
        assertTrue(display.bottom <= handle.top)
    }

    @Test
    fun selectedFilterValueAppearsSmallAndTrailingOnItsRow() {
        compose.setContent {
            FawTheme {
                OptionsDrawer(visible = true, onDismiss = {}) {
                    FeedOptionsContent(
                        value = FeedOptions(species = "Housecat"),
                        onChange = {},
                        showTitles = false,
                        onShowTitles = {},
                        catalog = mapOf(
                            FilterField.SPECIES to FilterMenu(
                                listOf(FilterChoice("17", "Housecat")),
                            ),
                        ),
                    )
                }
            }
        }

        val resources = InstrumentationRegistry.getInstrumentation().targetContext.resources
        val label = compose.onNodeWithText(resources.getString(R.string.submission_species), useUnmergedTree = true).fetchSemanticsNode().boundsInRoot
        val selected = compose.onNodeWithText("Housecat", useUnmergedTree = true).fetchSemanticsNode().boundsInRoot
        assertTrue(abs(label.center.y - selected.center.y) < 1f)
        assertTrue(selected.left > label.right)
    }
}
