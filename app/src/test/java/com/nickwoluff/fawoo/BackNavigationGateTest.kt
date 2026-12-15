package com.nickwoluff.fawoo

import com.google.common.truth.Truth.assertThat
import com.nickwoluff.fawoo.ui.navigation.BackNavigationGate
import org.junit.Test

class BackNavigationGateTest {
    @Test
    fun rapidBackCallsPopOnlyOnceUntilNavigationSettles() {
        val gate = BackNavigationGate(debounceMillis = 500)
        var pops = 0

        fun back(at: Long): Boolean = gate.navigateBack(
            nowMillis = at,
            canGoBack = true,
            navigateBack = {
                pops++
                true
            },
        )

        assertThat(back(1_000)).isTrue()
        assertThat(back(1_050)).isFalse()
        assertThat(back(1_499)).isFalse()
        assertThat(pops).isEqualTo(1)
        assertThat(back(1_500)).isTrue()
        assertThat(pops).isEqualTo(2)
    }

    @Test
    fun rootNeverPopsAndFailedNavigationDoesNotBlockNextAttempt() {
        val gate = BackNavigationGate(debounceMillis = 500)
        var navigateCalls = 0

        assertThat(gate.navigateBack(1_000, canGoBack = false) {
            navigateCalls++
            true
        }).isFalse()
        assertThat(navigateCalls).isEqualTo(0)

        assertThat(gate.navigateBack(1_100, canGoBack = true) {
            navigateCalls++
            false
        }).isFalse()
        assertThat(gate.navigateBack(1_150, canGoBack = true) {
            navigateCalls++
            true
        }).isTrue()
        assertThat(navigateCalls).isEqualTo(2)
    }
}
