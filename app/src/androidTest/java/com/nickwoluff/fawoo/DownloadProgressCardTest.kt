package com.nickwoluff.fawoo

import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.nickwoluff.fawoo.ui.DownloadStatus
import com.nickwoluff.fawoo.ui.components.DownloadProgressCard
import com.nickwoluff.fawoo.ui.theme.FawTheme
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class DownloadProgressCardTest {
    @get:Rule
    val compose = createComposeRule()

    @Test
    fun progressAndResultKeepOutgoingContentUntilTransitionFinishes() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val progress = compose.onNodeWithText(context.getString(R.string.download_in_progress))
        val saved = compose.onNodeWithText(context.getString(R.string.download_complete))
        val active = DownloadStatus.InProgress(bytes = 25, total = 100)
        val status = mutableStateOf<DownloadStatus?>(null)
        compose.mainClock.autoAdvance = false
        compose.setContent {
            FawTheme { DownloadProgressCard(status.value) }
        }

        compose.runOnIdle { status.value = active }
        compose.mainClock.advanceTimeBy(1_000)
        progress.assertExists()

        compose.runOnIdle { status.value = DownloadStatus.Finished(saved = true) }
        compose.mainClock.advanceTimeByFrame()
        compose.mainClock.advanceTimeByFrame()
        progress.assertExists()
        saved.assertExists()
        compose.mainClock.advanceTimeBy(1_000)
        progress.assertDoesNotExist()
        saved.assertExists()

        compose.runOnIdle { status.value = active }
        compose.mainClock.advanceTimeByFrame()
        compose.mainClock.advanceTimeByFrame()
        saved.assertExists()
        progress.assertExists()
        compose.mainClock.advanceTimeBy(1_000)
        saved.assertDoesNotExist()

        compose.runOnIdle { status.value = null }
        compose.mainClock.advanceTimeByFrame()
        compose.mainClock.advanceTimeByFrame()
        progress.assertExists()
        compose.mainClock.advanceTimeBy(1_000)
        progress.assertDoesNotExist()
    }
}
