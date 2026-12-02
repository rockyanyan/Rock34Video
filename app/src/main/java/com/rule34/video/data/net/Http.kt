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

    /**
     * 站点域名解析：固定 IP 优先，但**保留系统 DNS 结果作为兜底**。
     *
     * 之前只返回单个固定 IP，一旦该边缘节点在当前网络下变慢/被封，就没有任何退路，
     * 所有请求（搜索尤其明显）都会失败。OkHttp 会在连接失败时依次尝试 lookup 返回的
     * 每一个地址，所以把固定 IP 放在最前、系统解析的地址跟在后面，既能保持绕开 DNS
     * 污染的初衷，又能在固定 IP 失效时自动切换。
     */
    private val siteDns = object : Dns {
        override fun lookup(hostname: String): List<InetAddress> {
            if (!hostname.equals(Settings.host, ignoreCase = true)) {
                return Dns.SYSTEM.lookup(hostname)
            }
            val result = mutableListOf<InetAddress>()
            val pinned = Settings.hostIp
            if (pinned.isNotEmpty()) {
                runCatching { InetAddress.getByName(pinned) }
                    .onSuccess { result.add(it) }
            }
            runCatching {
                Dns.SYSTEM.lookup(hostname).forEach { addr ->
                    if (!result.contains(addr)) result.add(addr)
                }
            }
            return if (result.isEmpty()) Dns.SYSTEM.lookup(hostname) else result
        }
    }

    /**
     * 该站点的边缘节点会随机掐断连接（表现为 SSLHandshakeException: connection closed、
     * 读超时等），实测同一 URL 重试即可成功。这里对幂等的 GET 请求做最多 2 次退避重试，
     * 与 [Fetcher] 的兜底重试合计控制在很小的次数内，避免多层叠加导致卡几分钟才报错。
     */
    private class RetryInterceptor(private val maxRetry: Int = 2) : Interceptor {
        override fun intercept(chain: Interceptor.Chain): Response {
            val request = chain.request()
            var lastError: IOException? = null
            for (attempt in 0..maxRetry) {
                try {
                    val response = chain.proceed(request)
                    // 5xx / 429 也值得重试，但要先把 body 关掉释放连接
                    if (attempt < maxRetry && shouldRetryCode(response.code)) {
                        response.close()
                        Thread.sleep(200L * (attempt + 1))
                        continue
                    }
                    return response
                } catch (e: IOException) {
                    lastError = e
                    if (attempt >= maxRetry) break
                    Thread.sleep(200L * (attempt + 1))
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
            .connectTimeout(10, TimeUnit.SECONDS)
            .readTimeout(12, TimeUnit.SECONDS)
            .writeTimeout(15, TimeUnit.SECONDS)
            .callTimeout(30, TimeUnit.SECONDS)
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
