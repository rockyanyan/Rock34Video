package com.rule34.video.data.net

import com.rule34.video.data.Settings
import okhttp3.Dns
import okhttp3.Interceptor
import okhttp3.OkHttpClient
import okhttp3.Response
import java.io.IOException
import java.net.InetAddress
import java.net.UnknownHostException
import java.util.concurrent.TimeUnit

/**
 * 网络层。
 *
 * rule34video.com 在部分网络下会被污染解析到错误 IP，因此这里用自定义 [Dns] 把站点
 * 主机名固定解析到 [Settings.hostIp]；TLS 的 SNI 仍然使用真实域名，证书校验正常通过。
 * 另外该站点对 keep-alive 连接不友好（会挂起），所以统一使用 Connection: close。
 */
object Http {

    private const val UA =
        "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 " +
            "(KHTML, like Gecko) Chrome/131.0.0.0 Safari/537.36"

    private val siteDns = object : Dns {
        override fun lookup(hostname: String): List<InetAddress> {
            val pinned = Settings.hostIp
            val siteHost = Settings.host
            if (pinned.isNotEmpty() && hostname.equals(siteHost, ignoreCase = true)) {
                runCatching { return listOf(InetAddress.getByName(pinned)) }
            }
            return Dns.SYSTEM.lookup(hostname)
        }
    }

    /**
     * 该站点的边缘节点会随机掐断连接（表现为 SSLHandshakeException: connection closed、
     * 读超时等），实测同一 URL 重试即可成功。这里对幂等的 GET 请求做 3 次退避重试。
     */
    private class RetryInterceptor(private val maxRetry: Int = 3) : Interceptor {
        override fun intercept(chain: Interceptor.Chain): Response {
            val request = chain.request()
            var lastError: IOException? = null
            for (attempt in 0..maxRetry) {
                try {
                    val response = chain.proceed(request)
                    // 5xx / 429 也值得重试，但要先把 body 关掉释放连接
                    if (attempt < maxRetry && shouldRetryCode(response.code)) {
                        response.close()
                        Thread.sleep(300L * (attempt + 1))
                        continue
                    }
                    return response
                } catch (e: IOException) {
                    lastError = e
                    if (attempt >= maxRetry) break
                    Thread.sleep(300L * (attempt + 1))
                }
            }
            throw lastError ?: IOException("request failed")
        }

        private fun shouldRetryCode(code: Int) = code >= 500 || code == 429 || code == 408
    }

    val client: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .dns(siteDns)
            .addInterceptor(RetryInterceptor())
            .connectTimeout(15, TimeUnit.SECONDS)
            .readTimeout(20, TimeUnit.SECONDS)
            .writeTimeout(20, TimeUnit.SECONDS)
            .callTimeout(60, TimeUnit.SECONDS)
            .retryOnConnectionFailure(true)
            .followRedirects(true)
            .followSslRedirects(true)
            .build()
    }

    /** 页面请求（HTML）。 */
    fun htmlHeaders(referer: String? = null): Map<String, String> {
        val map = mutableMapOf(
            "User-Agent" to UA,
            "Accept" to "text/html,application/xhtml+xml,application/xml;q=0.9,*/*;q=0.8",
            "Accept-Language" to "en-US,en;q=0.9",
            "Connection" to "close",
        )
        if (!referer.isNullOrEmpty()) map["Referer"] = referer
        return map
    }

    /** 媒体请求（视频流 / 图片）。 */
    fun mediaHeaders(referer: String? = null): Map<String, String> {
        val map = mutableMapOf(
            "User-Agent" to UA,
            "Accept" to "*/*",
            "Accept-Language" to "en-US,en;q=0.9",
            "Connection" to "close",
        )
        if (!referer.isNullOrEmpty()) map["Referer"] = referer
        return map
    }

    const val USER_AGENT = UA
}
