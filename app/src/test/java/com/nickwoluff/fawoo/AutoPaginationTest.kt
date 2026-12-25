package com.nickwoluff.fawoo

import com.google.common.truth.Truth.assertThat
import com.nickwoluff.fawoo.ui.components.LoadMoreOverscrollState
import com.nickwoluff.fawoo.ui.components.hasPassedLoadMoreThreshold
import com.nickwoluff.fawoo.ui.components.resistedOverscrollDelta
import com.nickwoluff.fawoo.ui.components.shouldTriggerLoadMore
import org.junit.Test

class AutoPaginationTest {
    @Test
    fun overscrollUsesHalfTravelElasticResistance() {
        assertThat(resistedOverscrollDelta(-160f)).isWithin(0.001f).of(80f)
        assertThat(resistedOverscrollDelta(-40f)).isWithin(0.001f).of(20f)
        assertThat(resistedOverscrollDelta(20f)).isEqualTo(0f)
    }

    @Test
    fun triggerRequiresCrossingThreshold() {
        assertThat(hasPassedLoadMoreThreshold(79f, 80f)).isFalse()
        assertThat(hasPassedLoadMoreThreshold(80f, 80f)).isTrue()
        assertThat(hasPassedLoadMoreThreshold(96f, 80f)).isTrue()
    }

    @Test
    fun onlyDirectUserDragEnablesLoadingIndicator() {
        val state = LoadMoreOverscrollState(thresholdPx = 240f, maxOverscrollPx = 360f)
        state.dragByVisual(96f, fromUserInput = false)
        assertThat(state.userDriven).isFalse()

        state.dragByVisual(48f, fromUserInput = true)
        assertThat(state.userDriven).isTrue()
    }

    @Test
    fun inertiaCollisionBouncesOnceWithoutEnablingLoadingIndicator() {
        val state = LoadMoreOverscrollState(thresholdPx = 240f, maxOverscrollPx = 360f)
        state.prepareForFling()

        assertThat(state.tryStartFlingBounce(12f)).isTrue()
        assertThat(state.offsetPx).isWithin(0.001f).of(12f)
        assertThat(state.userDriven).isFalse()
        assertThat(state.bounceSignal).isEqualTo(1)

        repeat(10) {
            assertThat(state.tryStartFlingBounce(12f)).isFalse()
        }
        assertThat(state.offsetPx).isWithin(0.001f).of(12f)
        assertThat(state.userDriven).isFalse()
        assertThat(state.bounceSignal).isEqualTo(1)
    }

    @Test
    fun finiteEndNeverTriggersLoadingEvenAfterCrossingThreshold() {
        assertThat(
            shouldTriggerLoadMore(
                userDriven = true,
                loadMoreEnabled = false,
                loadKey = null,
                offsetPx = 96f,
                thresholdPx = 80f,
            ),
        ).isFalse()
        assertThat(
            shouldTriggerLoadMore(
                userDriven = true,
                loadMoreEnabled = true,
                loadKey = "https://www.furaffinity.net/browse/page/2",
                offsetPx = 80f,
                thresholdPx = 80f,
            ),
        ).isTrue()
    }
}
