package com.rule34.video.data.net

import com.rule34.video.data.Settings
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.Request
import java.io.IOException

/**
 * 极简 HTML 抓取器。
 *
 * 重试策略集中在 [Http.RetryInterceptor]（网络层），这里只做一次调用 + 少量兜底重试，
 * 避免多层重试叠加导致请求卡几分钟才报错。站点边缘节点偶发掐断连接，Interceptor 的
 * 快速重试通常已经足够；这里的兜底只在整条链路彻底失败时再补一次。
 */
object Fetcher {

    private const val MAX_RETRY = 2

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
                        kotlinx.coroutines.delay(300L * (attempt + 1))
                    }
                }
            }
            throw lastError ?: IOException("request failed: $url")
        }
}
