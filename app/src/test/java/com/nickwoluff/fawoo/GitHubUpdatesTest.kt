package com.nickwoluff.fawoo

import com.google.common.truth.Truth.assertThat
import com.nickwoluff.fawoo.data.network.GitHubUpdates
import com.nickwoluff.fawoo.data.network.UpdateResult
import kotlinx.coroutines.test.runTest
import okhttp3.OkHttpClient
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.Test

class GitHubUpdatesTest {
    @Test
    fun comparesVersionPartsNumerically() = runTest {
        MockWebServer().use { server ->
            server.enqueue(MockResponse().setBody("""{"tag_name":"v1.10.0"}"""))
            server.enqueue(MockResponse().setBody("""{"tag_name":"v1.0.0"}"""))
            val updates = GitHubUpdates(OkHttpClient(), server.url("/releases/latest").toString())

            assertThat(updates.check("1.9.0")).isEqualTo(
                UpdateResult.Available("1.10.0", "https://github.com/NickWoluff/FAwoo/releases/tag/v1.10.0"),
            )
            assertThat(updates.check("1.0.0")).isEqualTo(UpdateResult.UpToDate)
            assertThat(server.takeRequest().getHeader("Cookie")).isNull()
        }
    }

    @Test
    fun missingPublicReleaseIsDistinctFromBeingUpToDate() = runTest {
        MockWebServer().use { server ->
            server.enqueue(MockResponse().setResponseCode(404))
            val updates = GitHubUpdates(OkHttpClient(), server.url("/releases/latest").toString())

            assertThat(updates.check("1.0.0")).isEqualTo(UpdateResult.Unavailable)
        }
    }
}
