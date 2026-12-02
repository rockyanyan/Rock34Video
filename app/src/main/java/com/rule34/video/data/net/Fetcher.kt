package com.rule34.video.data.net

import com.rule34.video.data.Settings
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.Request
import java.io.IOException

/**
 * 极简 HTML 抓取器。站点对 keep-alive 不友好，失败会重试。
 */
object Fetcher {

    private const val MAX_RETRY = 3

    suspend fun get(pathOrUrl: String, referer: String? = null): String =
        withContext(Dispatchers.IO) {
            val url = Settings.absolute(pathOrUrl)
            var lastError: Exception? = null
            repeat(MAX_RETRY) { attempt ->
                try {
                    val request = Request.Builder()
                        .url(url)
                        .get()
                        .apply { Http.htmlHeaders(referer).forEach { (k, v) -> header(k, v) } }
                        .build()
                    Http.client.newCall(request).execute().use { response ->
                        if (!response.isSuccessful) {
                            throw IOException("HTTP ${response.code} for $url")
                        }
                        val body = response.body?.string() ?: ""
                        if (body.isBlank()) throw IOException("empty body for $url")
                        return@withContext body
                    }
                } catch (e: Exception) {
                    lastError = e
                    if (attempt < MAX_RETRY - 1) {
                        kotlinx.coroutines.delay(400L * (attempt + 1))
                    }
                }
            }
            throw lastError ?: IOException("request failed: $url")
        }
}
