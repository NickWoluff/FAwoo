package com.nickwoluff.fawoo

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Surface
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.nickwoluff.fawoo.data.model.ContentRating
import com.nickwoluff.fawoo.data.model.Paged
import com.nickwoluff.fawoo.data.model.SubmissionCard
import com.nickwoluff.fawoo.data.model.SubmissionKind
import com.nickwoluff.fawoo.ui.components.SubmissionGrid
import com.nickwoluff.fawoo.ui.components.SubmissionGridCard
import com.nickwoluff.fawoo.ui.theme.FawTheme
import java.io.File
import java.io.FileOutputStream
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class SubmissionCardVisualTest {
    @get:Rule
    val compose = createComposeRule()

    @Test
    fun captureSubmissionCardReference() {
        compose.setContent {
            FawTheme {
                Surface(Modifier.fillMaxSize()) {
                    Box(Modifier.padding(16.dp)) {
                        SubmissionGridCard(
                            submission = SubmissionCard(
                                id = "123456",
                                title = "A quiet evening by the river",
                                author = "ExampleArtist",
                                rating = ContentRating.GENERAL,
                                kind = SubmissionKind.IMAGE,
                                thumbnailUrl = "",
                                pageUrl = "https://www.furaffinity.net/view/123456/",
                            ),
                            onClick = {},
                        )
                    }
                }
            }
        }
        compose.waitForIdle()

        val bitmap = compose.onRoot().captureToImage().asAndroidBitmap()
        val outputDirectory = requireNotNull(
            InstrumentationRegistry.getInstrumentation()
                .targetContext
                .getExternalFilesDir("visual"),
        ).apply { mkdirs() }
        FileOutputStream(File(outputDirectory, "submission-card.png")).use {
            bitmap.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, it)
        }
    }

    @Test
    fun captureSubmissionGridReference() {
        compose.setContent {
            FawTheme {
                Surface(Modifier.fillMaxSize()) {
                    SubmissionGrid(
                        page = Paged(
                            listOf(
                                sample("1001", "A quiet evening by the river", "ExampleArtist", ContentRating.GENERAL),
                                sample("1002", "Character reference sheet", "Foxglove", ContentRating.MATURE),
                                sample("1003", "Small stories from the coast", "HarborWriter", ContentRating.GENERAL),
                                sample("1004", "Night walk", "BlueLantern", ContentRating.ADULT),
                            ),
                        ),
                        onSubmissionClick = {},
                    )
                }
            }
        }
        compose.waitForIdle()

        val bitmap = compose.onRoot().captureToImage().asAndroidBitmap()
        val outputDirectory = requireNotNull(
            InstrumentationRegistry.getInstrumentation()
                .targetContext
                .getExternalFilesDir("visual"),
        ).apply { mkdirs() }
        FileOutputStream(File(outputDirectory, "submission-grid.png")).use {
            bitmap.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, it)
        }
    }

    private fun sample(
        id: String,
        title: String,
        author: String,
        rating: ContentRating,
    ) = SubmissionCard(
        id = id,
        title = title,
        author = author,
        rating = rating,
        kind = SubmissionKind.IMAGE,
        thumbnailUrl = "",
        pageUrl = "https://www.furaffinity.net/view/$id/",
    )
}
