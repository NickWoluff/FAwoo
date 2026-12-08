package com.nickwoluff.fawoo.data.network

import com.nickwoluff.fawoo.BuildConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.IOException
import javax.inject.Inject
import javax.inject.Singleton

private const val REPOSITORY = "NickWoluff/FAwoo"
internal const val PROJECT_URL = "https://github.com/$REPOSITORY"

sealed interface UpdateResult {
    data object UpToDate : UpdateResult
    data object Unavailable : UpdateResult
    data class Available(val version: String, val releaseUrl: String, val releaseNotes: String = "") : UpdateResult
}

@Singleton
class GitHubUpdates internal constructor(
    private val client: OkHttpClient,
    private val endpoint: String,
) {
    @Inject
    constructor(proxySelector: SystemProxySelector) : this(
        OkHttpClient.Builder().proxySelector(proxySelector).build(),
        "https://api.github.com/repos/$REPOSITORY/releases/latest",
    )

    suspend fun check(currentVersion: String = BuildConfig.VERSION_NAME): UpdateResult =
        withContext(Dispatchers.IO) {
            val request = Request.Builder().url(endpoint)
                .header("Accept", "application/vnd.github+json")
                .header("User-Agent", "FAwoo/${BuildConfig.VERSION_NAME}")
                .build()
            client.newCall(request).execute().use { response ->
                if (response.code == 404) return@withContext UpdateResult.Unavailable
                if (!response.isSuccessful) throw IOException("GitHub HTTP ${response.code}")
                val release = json.decodeFromString<Release>(response.body?.string().orEmpty())
                val latest = versionParts(release.tag)
                val current = versionParts(currentVersion)
                val differingPart = latest.zip(current).firstOrNull { (remote, local) -> remote != local }
                if (differingPart != null && differingPart.first > differingPart.second) {
                    UpdateResult.Available(
                        release.tag.removePrefix("v"),
                        "$PROJECT_URL/releases/tag/${release.tag}",
                        release.body.orEmpty(),
                    )
                } else {
                    UpdateResult.UpToDate
                }
            }
        }

    private fun versionParts(version: String): List<Int> {
        val match = versionTag.matchEntire(version)
            ?: throw IllegalArgumentException("Unsupported version tag")
        return match.groupValues.drop(1).map(String::toInt)
    }

    @Serializable
    private data class Release(@SerialName("tag_name") val tag: String, val body: String? = null)

    private companion object {
        val versionTag = Regex("""v?(\d+)\.(\d+)\.(\d+)""")
        val json = Json { ignoreUnknownKeys = true }
    }
}
