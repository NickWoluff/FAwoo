package com.nickwoluff.fawoo

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.hasScrollAction
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeUp
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.nickwoluff.fawoo.data.model.AppError
import com.nickwoluff.fawoo.data.model.ContentRating
import com.nickwoluff.fawoo.data.model.Paged
import com.nickwoluff.fawoo.data.model.SubmissionCard
import com.nickwoluff.fawoo.data.model.SubmissionKind
import com.nickwoluff.fawoo.ui.components.LoadMoreOverscrollEffect
import com.nickwoluff.fawoo.ui.components.LoadMoreOverscrollState
import com.nickwoluff.fawoo.ui.components.SubmissionMasonry
import com.nickwoluff.fawoo.ui.components.rememberLoadMoreOverscrollConnection
import com.nickwoluff.fawoo.ui.components.rememberLoadMoreOverscrollState
import com.nickwoluff.fawoo.ui.theme.FawTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import kotlinx.coroutines.delay
import java.util.concurrent.atomic.AtomicReference

@RunWith(AndroidJUnit4::class)
class AutoPaginationUiTest {
    @get:Rule
    val compose = createComposeRule()

    @Test
    fun continuedSwipeAtMasonryEndRequestsNextPageWithoutMoreButton() {
        val items = (0 until 10).map { index ->
            SubmissionCard(
                id = index.toString(),
                title = "",
                author = "",
                rating = ContentRating.GENERAL,
                kind = SubmissionKind.IMAGE,
                thumbnailUrl = "",
                pageUrl = "https://www.furaffinity.net/view/$index/",
                thumbnailAspectRatio = 1f,
            )
        }
        var loadMoreRequests = 0
        compose.setContent {
            FawTheme {
                Box(Modifier.size(360.dp, 420.dp)) {
                    SubmissionMasonry(
                        page = Paged(items, nextUrl = "https://www.furaffinity.net/?page=2"),
                        onSubmissionClick = {},
                        modifier = Modifier.fillMaxSize(),
                        onLoadMore = { loadMoreRequests++ },
                    )
                }
            }
        }

        repeat(4) {
            compose.onNode(hasScrollAction()).performTouchInput { swipeUp() }
            compose.waitForIdle()
        }
        compose.waitUntil(timeoutMillis = 5_000) { loadMoreRequests == 1 }
        compose.runOnIdle { assertEquals(1, loadMoreRequests) }
    }

    @Test
    fun failedLoadSpringsBackAfterOneSecondAndAllowsAnotherSwipe() {
        val items = (0 until 10).map { index ->
            SubmissionCard(
                id = index.toString(),
                title = "",
                author = "",
                rating = ContentRating.GENERAL,
                kind = SubmissionKind.IMAGE,
                thumbnailUrl = "",
                pageUrl = "https://www.furaffinity.net/view/$index/",
                thumbnailAspectRatio = 1f,
            )
        }
        var loadingMore by mutableStateOf(false)
        var pageError by mutableStateOf<AppError?>(null)
        var loadMoreRequests = 0
        compose.setContent {
            FawTheme {
                if (loadingMore) {
                    LaunchedEffect(Unit) {
                        delay(200)
                        loadingMore = false
                        pageError = AppError.Network("500")
                    }
                }
                Box(Modifier.size(360.dp, 420.dp)) {
                    SubmissionMasonry(
                        page = Paged(items, nextUrl = "https://www.furaffinity.net/?page=2"),
                        onSubmissionClick = {},
                        modifier = Modifier.fillMaxSize(),
                        onLoadMore = {
                            loadMoreRequests++
                            pageError = null
                            loadingMore = true
                        },
                        loadingMore = loadingMore,
                        pageError = pageError,
                    )
                }
            }
        }

        repeat(4) {
            compose.onNode(hasScrollAction()).performTouchInput { swipeUp() }
            compose.waitForIdle()
        }
        compose.waitUntil(timeoutMillis = 5_000) { loadMoreRequests == 1 }
        compose.waitUntil(timeoutMillis = 5_000) { pageError != null }
        compose.mainClock.advanceTimeBy(1_500)
        compose.waitForIdle()
        compose.runOnIdle { assertEquals(1, loadMoreRequests) }

        repeat(4) {
            compose.onNode(hasScrollAction()).performTouchInput { swipeUp() }
            compose.waitForIdle()
        }
        compose.waitUntil(timeoutMillis = 5_000) { loadMoreRequests == 2 }
        compose.runOnIdle { assertEquals(2, loadMoreRequests) }
    }

    @Test
    fun fastInertiaToBottomUsesSmallImmediateBounceWithoutLoading() {
        val maxObservedOffset = AtomicReference(0f)
        val maxAllowedOffset = AtomicReference(0f)
        var loadMoreRequests = 0
        lateinit var overscrollState: LoadMoreOverscrollState
        compose.setContent {
            FawTheme {
                val density = LocalDensity.current
                maxAllowedOffset.set(with(density) { 12.dp.toPx() })
                val state = rememberLoadMoreOverscrollState()
                overscrollState = state
                val scrollState = rememberScrollState()
                val connection = rememberLoadMoreOverscrollConnection(
                    state = state,
                    scrollState = scrollState,
                    loadMoreEnabled = true,
                    loadKey = "next",
                    onLoadMore = { loadMoreRequests++ },
                )
                LoadMoreOverscrollEffect(
                    state = state,
                    loadingMore = false,
                    pageError = null,
                    loadKey = "next",
                )
                LaunchedEffect(state) {
                    snapshotFlow { state.offsetPx }.collect { offset ->
                        maxObservedOffset.set(maxOf(maxObservedOffset.get(), offset))
                    }
                }
                Box(Modifier.size(360.dp, 420.dp)) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(1_800.dp)
                            .nestedScroll(connection)
                            .verticalScroll(scrollState),
                    ) {
                        Box(Modifier.fillMaxWidth().height(1_800.dp))
                    }
                }
            }
        }

        compose.onNode(hasScrollAction()).performTouchInput {
            swipeUp(
                startY = bottom - 1f,
                endY = top + 1f,
                durationMillis = 40,
            )
        }
        compose.waitUntil(timeoutMillis = 5_000) { overscrollState.offsetPx == 0f }
        compose.waitForIdle()

        compose.runOnIdle {
            assertTrue(maxObservedOffset.get() > 0f)
            assertTrue(maxObservedOffset.get() <= maxAllowedOffset.get() + 0.01f)
            assertFalse(overscrollState.userDriven)
            assertEquals(0, loadMoreRequests)
        }
    }

    @Test
    fun finiteEndKeepsElasticResistanceAndSpringsBackWithoutLoading() {
        val maxObservedOffset = AtomicReference(0f)
        val minDragOffset = AtomicReference(0f)
        val maxAllowedOffset = AtomicReference(0f)
        var loadMoreRequests = 0
        lateinit var overscrollState: LoadMoreOverscrollState
        compose.setContent {
            FawTheme {
                val density = LocalDensity.current
                minDragOffset.set(with(density) { 20.dp.toPx() })
                maxAllowedOffset.set(with(density) { 120.dp.toPx() })
                val state = rememberLoadMoreOverscrollState()
                overscrollState = state
                val scrollState = rememberScrollState()
                val connection = rememberLoadMoreOverscrollConnection(
                    state = state,
                    scrollState = scrollState,
                    loadMoreEnabled = false,
                    loadKey = null,
                    onLoadMore = { loadMoreRequests++ },
                )
                LoadMoreOverscrollEffect(
                    state = state,
                    loadingMore = false,
                    pageError = null,
                    loadKey = null,
                )
                LaunchedEffect(state) {
                    snapshotFlow { state.offsetPx }.collect { offset ->
                        maxObservedOffset.set(maxOf(maxObservedOffset.get(), offset))
                    }
                }
                Box(Modifier.size(360.dp, 420.dp)) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(420.dp)
                            .nestedScroll(connection)
                            .verticalScroll(scrollState),
                    ) {
                        Box(Modifier.fillMaxWidth().height(420.dp))
                    }
                }
            }
        }

        compose.onNode(hasScrollAction()).performTouchInput { swipeUp() }
        compose.waitUntil(timeoutMillis = 5_000) { overscrollState.offsetPx == 0f }
        compose.waitForIdle()

        compose.runOnIdle {
            assertTrue(maxObservedOffset.get() > minDragOffset.get())
            assertTrue(maxObservedOffset.get() <= maxAllowedOffset.get() + 0.01f)
            assertFalse(overscrollState.userDriven)
            assertEquals(0, loadMoreRequests)
        }
    }
}
