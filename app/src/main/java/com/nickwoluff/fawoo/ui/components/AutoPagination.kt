package com.nickwoluff.fawoo.ui.components

import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.foundation.gestures.ScrollableState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.ContainedLoadingIndicator
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.LoadingIndicatorDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.unit.dp
import androidx.compose.ui.util.lerp
import com.nickwoluff.fawoo.data.model.AppError
import kotlinx.coroutines.delay
import kotlin.math.min

private val LoadMoreThreshold = 30.dp
private val LoadMoreMaxOverscroll = 72.dp
private val FlingBottomBounce = 10.dp
private const val LOAD_MORE_RESISTANCE = 0.45f

internal fun resistedOverscrollDelta(availablePx: Float): Float =
    if (availablePx < 0f) -availablePx * LOAD_MORE_RESISTANCE else 0f

internal fun hasPassedLoadMoreThreshold(offsetPx: Float, thresholdPx: Float): Boolean =
    thresholdPx > 0f && offsetPx >= thresholdPx

internal fun shouldTriggerLoadMore(
    userDriven: Boolean,
    loadMoreEnabled: Boolean,
    loadKey: String?,
    offsetPx: Float,
    thresholdPx: Float,
): Boolean = userDriven &&
    loadMoreEnabled &&
    loadKey != null &&
    hasPassedLoadMoreThreshold(offsetPx, thresholdPx)

@Stable
internal class LoadMoreOverscrollState(
    val thresholdPx: Float,
    val maxOverscrollPx: Float,
) {
    private val settleAnimation = Animatable(0f)
    var offsetPx by mutableFloatStateOf(0f)
        private set
    val progress: Float
        get() = if (thresholdPx > 0f) (offsetPx / thresholdPx).coerceIn(0f, 1f) else 0f

    var triggered by mutableStateOf(false)
        private set
    var triggeredKey by mutableStateOf<String?>(null)
        private set
    var sawLoading by mutableStateOf(false)
        private set
    var userDriven by mutableStateOf(false)
        private set
    var bounceSignal by mutableIntStateOf(0)
        private set
    private var flingBounceHandled = false

    fun dragByVisual(deltaPx: Float, fromUserInput: Boolean) {
        if (triggered) return
        if (fromUserInput) userDriven = true
        offsetPx = (offsetPx + deltaPx).coerceIn(0f, maxOverscrollPx)
    }

    fun prepareForFling() {
        if (!triggered) flingBounceHandled = false
    }

    fun tryStartFlingBounce(bouncePx: Float): Boolean {
        if (triggered || userDriven || flingBounceHandled) return false
        flingBounceHandled = true
        offsetPx = bouncePx.coerceIn(0f, maxOverscrollPx)
        bounceSignal++
        return true
    }

    fun consumeDownward(availablePx: Float): Float {
        if (availablePx <= 0f || offsetPx <= 0f) return 0f
        val fingerDistanceToZero = offsetPx / LOAD_MORE_RESISTANCE
        val consumedFinger = min(availablePx, fingerDistanceToZero)
        userDriven = true
        dragByVisual(-consumedFinger * LOAD_MORE_RESISTANCE, fromUserInput = true)
        return consumedFinger
    }

    fun trigger(key: String) {
        if (offsetPx < thresholdPx) offsetPx = thresholdPx
        triggeredKey = key
        triggered = true
        sawLoading = false
    }

    fun markLoading() {
        if (triggered) sawLoading = true
    }

    suspend fun springBack(animationSpec: FiniteAnimationSpec<Float>) {
        settleAnimation.snapTo(offsetPx)
        try {
            settleAnimation.animateTo(0f, animationSpec) {
                offsetPx = value
            }
        } finally {
            offsetPx = 0f
            reset()
        }
    }

    private fun reset() {
        triggered = false
        triggeredKey = null
        sawLoading = false
        userDriven = false
    }
}

@Composable
internal fun rememberLoadMoreOverscrollState(): LoadMoreOverscrollState {
    val density = LocalDensity.current
    return remember(density) {
        LoadMoreOverscrollState(
            thresholdPx = with(density) { LoadMoreThreshold.toPx() },
            maxOverscrollPx = with(density) { LoadMoreMaxOverscroll.toPx() },
        )
    }
}

@Composable
internal fun rememberLoadMoreOverscrollConnection(
    state: LoadMoreOverscrollState,
    scrollState: ScrollableState,
    loadMoreEnabled: Boolean,
    loadKey: String?,
    onLoadMore: () -> Unit,
): NestedScrollConnection {
    val currentOnLoadMore by rememberUpdatedState(onLoadMore)
    val spatialSpec = MaterialTheme.motionScheme.defaultSpatialSpec<Float>()
    val flingBouncePx = with(LocalDensity.current) { FlingBottomBounce.toPx() }
    return remember(state, scrollState, loadMoreEnabled, loadKey, spatialSpec, flingBouncePx) {
        object : NestedScrollConnection {
            override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
                if (state.triggered) return Offset(0f, available.y)
                if (available.y > 0f && state.offsetPx > 0f) {
                    return Offset(0f, state.consumeDownward(available.y))
                }
                return Offset.Zero
            }

            override fun onPostScroll(
                consumed: Offset,
                available: Offset,
                source: NestedScrollSource,
            ): Offset {
                if (state.triggered) return Offset(0f, available.y)
                if (available.y >= 0f || scrollState.canScrollForward) {
                    return Offset.Zero
                }
                if (source == NestedScrollSource.UserInput) {
                    val delta = resistedOverscrollDelta(available.y)
                        .coerceAtMost(state.maxOverscrollPx - state.offsetPx)
                    state.dragByVisual(delta, fromUserInput = true)
                    return Offset(0f, available.y)
                }
                if (source == NestedScrollSource.SideEffect) {
                    state.tryStartFlingBounce(flingBouncePx)
                }
                return Offset.Zero
            }

            override suspend fun onPreFling(available: Velocity): Velocity {
                if (state.triggered) return available
                if (state.offsetPx <= 0f) {
                    state.prepareForFling()
                    return Velocity.Zero
                }
                val triggerKey = loadKey?.takeIf { key ->
                    shouldTriggerLoadMore(
                        userDriven = state.userDriven,
                        loadMoreEnabled = loadMoreEnabled,
                        loadKey = key,
                        offsetPx = state.offsetPx,
                        thresholdPx = state.thresholdPx,
                    )
                }
                if (triggerKey != null) {
                    state.trigger(triggerKey)
                    currentOnLoadMore()
                } else {
                    state.springBack(spatialSpec)
                }
                return available
            }
        }
    }
}

@Composable
internal fun LoadMoreOverscrollEffect(
    state: LoadMoreOverscrollState,
    loadingMore: Boolean,
    pageError: AppError?,
    loadKey: String?,
) {
    val spatialSpec = MaterialTheme.motionScheme.defaultSpatialSpec<Float>()
    LaunchedEffect(state.triggered, loadingMore, pageError, loadKey) {
        if (!state.triggered) return@LaunchedEffect
        if (loadingMore) {
            state.markLoading()
            return@LaunchedEffect
        }
        val triggeredKey = state.triggeredKey
        when {
            pageError != null && state.sawLoading -> {
                // 保留失败反馈至少一秒，再回弹并允许用户重新手势触发。
                delay(1_000)
                state.springBack(spatialSpec)
            }
            triggeredKey != null && loadKey != triggeredKey -> {
                state.springBack(spatialSpec)
            }
            !loadingMore && !state.sawLoading && pageError != null -> Unit
        }
    }
    LaunchedEffect(loadKey) {
        if (!state.triggered && state.offsetPx > 0f) {
            state.springBack(spatialSpec)
        }
    }
    LaunchedEffect(state.bounceSignal) {
        if (state.bounceSignal > 0 && !state.triggered && !state.userDriven && state.offsetPx > 0f) {
            state.springBack(spatialSpec)
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun BoxScope.LoadMoreOverscrollIndicator(
    state: LoadMoreOverscrollState,
    loadingMore: Boolean,
) {
    val density = LocalDensity.current
    val indicatorHeight = LoadingIndicatorDefaults.ContainerHeight
    val indicatorWidth = LoadingIndicatorDefaults.ContainerWidth
    val bottomPadding = ((LoadMoreThreshold - indicatorHeight) / 2).coerceAtLeast(0.dp)
    val thresholdPx = state.thresholdPx
    val offsetPx = state.offsetPx
    val translationY = (thresholdPx - offsetPx) / 2f
    val showIndicator = state.userDriven || state.triggered || loadingMore
    val alpha = if (showIndicator) {
        (offsetPx / with(density) { 32.dp.toPx() }).coerceIn(0f, 1f)
    } else {
        0f
    }
    val scale = lerp(0.84f, 1f, state.progress)
    val active = state.triggered || loadingMore

    Box(
        modifier = Modifier
            .align(Alignment.BottomCenter)
            .padding(bottom = bottomPadding)
            .graphicsLayer {
                this.translationY = translationY
                this.alpha = alpha
                scaleX = scale
                scaleY = scale
            },
    ) {
        Crossfade(
            targetState = active,
            animationSpec = MaterialTheme.motionScheme.fastEffectsSpec(),
            label = "加载更多指示器",
        ) { loading ->
            Box(
                modifier = Modifier.size(width = indicatorWidth, height = indicatorHeight),
                contentAlignment = Alignment.Center,
            ) {
                if (loading) {
                    ContainedLoadingIndicator()
                } else {
                    ContainedLoadingIndicator(progress = { state.progress })
                }
            }
        }
    }
}

