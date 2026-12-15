package com.nickwoluff.fawoo.ui.navigation

/**
 * Coalesces rapid back gestures before the navigation state has time to settle.
 * The root page is never popped.
 */
internal class BackNavigationGate(
    private val debounceMillis: Long = DEFAULT_DEBOUNCE_MILLIS,
) {
    private var lastAcceptedAt: Long? = null

    fun navigateBack(
        nowMillis: Long,
        canGoBack: Boolean,
        navigateBack: () -> Boolean,
    ): Boolean {
        if (!canGoBack) return false
        val last = lastAcceptedAt
        if (last != null &&
            nowMillis >= last &&
            nowMillis - last < debounceMillis
        ) {
            return false
        }
        lastAcceptedAt = nowMillis
        val navigated = navigateBack()
        if (!navigated) lastAcceptedAt = null
        return navigated
    }

    companion object {
        internal const val DEFAULT_DEBOUNCE_MILLIS = 500L
    }
}
