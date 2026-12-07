package com.nickwoluff.fawoo

import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.nickwoluff.fawoo.data.model.AppError
import com.nickwoluff.fawoo.data.model.ContentRating
import com.nickwoluff.fawoo.data.model.Paged
import com.nickwoluff.fawoo.data.model.SubmissionCard
import com.nickwoluff.fawoo.data.model.SubmissionKind
import com.nickwoluff.fawoo.data.model.FeedUiState
import com.nickwoluff.fawoo.data.model.LoadState
import com.nickwoluff.fawoo.ui.screens.HomeScreen
import com.nickwoluff.fawoo.ui.theme.FawTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class HomeScreenTest {
    @get:Rule
    val compose = createComposeRule()

    @Test
    fun retryForcesReloadAfterInitialRequest() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val loadRequests = mutableListOf<Boolean>()
        compose.setContent {
            FawTheme {
                HomeScreen(
                    state = FeedUiState(LoadState.Failed(AppError.Offline)),
                    onLoadMore = {},
                    onLoad = { loadRequests.add(it) },
                    onOpenMenu = {},
                    onLogin = {},
                    onVerify = {},
                    onOpenWeb = {},
                    onSubmission = {},
                )
            }
        }

        compose.onNodeWithText(context.getString(R.string.action_retry)).performClick()
        compose.runOnIdle { assertEquals(listOf(false, true), loadRequests) }
    }
    @Test
    fun homeShowsEqualWidthImagesAtDifferentHeightsAndOpensArtwork() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val portrait = SubmissionCard(
            id = "1",
            title = "Portrait sample",
            author = "",
            rating = ContentRating.GENERAL,
            kind = SubmissionKind.IMAGE,
            thumbnailUrl = "file:///android_asset/unavailable-portrait.jpg",
            pageUrl = "https://www.furaffinity.net/view/1/",
            thumbnailAspectRatio = 0.6f,
        )
        val landscape = portrait.copy(
            id = "2",
            title = "Landscape sample",
            thumbnailUrl = "file:///android_asset/unavailable-landscape.jpg",
            thumbnailAspectRatio = 1.6f,
        )
        var opened: String? = null
        compose.setContent {
            FawTheme {
                HomeScreen(
                    state = FeedUiState(LoadState.Ready(Paged(listOf(portrait, landscape)))),
                    onLoadMore = {},
                    onLoad = {},
                    onOpenMenu = {},
                    onLogin = {},
                    onVerify = {},
                    onOpenWeb = {},
                    onSubmission = { opened = it.id },
                )
            }
        }

        val tall = compose.onNode(hasContentDescription(portrait.title) and hasClickAction())
        val short = compose.onNodeWithContentDescription(landscape.title)
        assertEquals(tall.fetchSemanticsNode().boundsInRoot.width, short.fetchSemanticsNode().boundsInRoot.width, 1f)
        assertTrue(tall.fetchSemanticsNode().boundsInRoot.height > short.fetchSemanticsNode().boundsInRoot.height)
        compose.onNodeWithText(portrait.title).assertDoesNotExist()
        compose.onNodeWithText(context.getString(R.string.login_required_title)).assertDoesNotExist()
        tall.performClick()
        compose.runOnIdle { assertEquals(portrait.id, opened) }
    }

}
