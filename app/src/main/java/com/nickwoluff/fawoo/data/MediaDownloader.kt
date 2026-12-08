package com.nickwoluff.fawoo.data

import android.content.ContentValues
import android.content.Context
import android.net.Uri
import android.os.Environment
import android.os.SystemClock
import android.provider.MediaStore
import com.nickwoluff.fawoo.data.network.FaHttpClient
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.IOException
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext

@Singleton
class MediaDownloader @Inject constructor(
    @ApplicationContext private val context: Context,
    private val http: FaHttpClient,
) {
    suspend fun download(
        url: String,
        displayName: String? = null,
        onProgress: (bytes: Long, total: Long?) -> Unit,
    ): Result<Uri> = withContext(Dispatchers.IO) {
        runCatching {
            require(url.startsWith("https://"))
            val fileName = sanitize(displayName ?: url.substringAfterLast('/').substringBefore('?'))
                .ifBlank { "fawoo-${System.currentTimeMillis()}.jpg" }
            val contentType = when (fileName.substringAfterLast('.', "").lowercase()) {
                "png" -> "image/png"
                "gif" -> "image/gif"
                "webp" -> "image/webp"
                "mp3" -> "audio/mpeg"
                "wav" -> "audio/wav"
                "mp4" -> "video/mp4"
                else -> "image/jpeg"
            }
            val values = ContentValues().apply {
                put(MediaStore.Downloads.DISPLAY_NAME, fileName)
                put(MediaStore.Downloads.MIME_TYPE, contentType)
                put(MediaStore.Downloads.RELATIVE_PATH, "${Environment.DIRECTORY_DOWNLOADS}/FAwoo")
                put(MediaStore.Downloads.IS_PENDING, 1)
            }
            val resolver = context.contentResolver
            val uri = resolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values)
                ?: throw IOException("Could not create download")
            try {
                http.request(url).use { response ->
                    if (!response.isSuccessful) throw IOException("HTTP ${response.code}")
                    val body = response.body ?: throw IOException("Empty body")
                    val total = body.contentLength().takeIf { it > 0 }
                    onProgress(0, total)
                    resolver.openOutputStream(uri)?.use { output ->
                        val input = body.byteStream()
                        val buffer = ByteArray(DEFAULT_BUFFER_SIZE)
                        var written = 0L
                        var lastUpdate = SystemClock.elapsedRealtime()
                        while (true) {
                            coroutineContext.ensureActive()
                            val count = input.read(buffer)
                            if (count == -1) break
                            output.write(buffer, 0, count)
                            written += count
                            val now = SystemClock.elapsedRealtime()
                            if (now - lastUpdate >= 100) {
                                onProgress(written, total)
                                lastUpdate = now
                            }
                        }
                        onProgress(written, total)
                    } ?: throw IOException("Could not open destination")
                }
                values.clear()
                values.put(MediaStore.Downloads.IS_PENDING, 0)
                resolver.update(uri, values, null, null)
                uri
            } catch (error: Exception) {
                resolver.delete(uri, null, null)
                throw error
            }
        }.onFailure { if (it is CancellationException) throw it }
    }

    private fun sanitize(value: String): String =
        value.replace(Regex("""[\\/:*?"<>|]"""), "_").take(180)
}
