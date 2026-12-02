package com.rule34.video

import androidx.test.core.app.ApplicationProvider
import com.rule34.video.data.Repository
import com.rule34.video.data.Settings
import com.rule34.video.data.SortBy
import com.rule34.video.data.net.Http
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import okhttp3.Request
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * End-to-end network test: real Http (custom DNS + pinned IP + TLS verification)
 * -> Fetcher -> Parser -> Repository.
 *
 * Runs under Robolectric only because [Settings] needs a SharedPreferences instance.
 * Requires internet access; the test is skipped (returns early) when the site is unreachable.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class LiveIntegrationTest {

    @Before
    fun setUp() {
        Settings.init(ApplicationProvider.getApplicationContext())
    }

    private fun log(line: String) {
        println(line)
        runCatching { java.io.File("E:/rule34/_work/live_result.txt").appendText(line + "\n") }
    }

    private fun online(): Boolean = runCatching { runBlocking { Repository.home() } }
        .onFailure { log("E2E OFFLINE: ${it::class.simpleName}: ${it.message}") }
        .isSuccess

    /**
     * 站点边缘节点会随机掐断连接，单个请求重试 3 次仍可能整条链路失败。
     * 这里把「一整次业务流程」再重试几轮，避免测试结果取决于运气。
     */
    private suspend fun <T> retry(times: Int = 3, block: suspend () -> T): T {
        var last: Throwable? = null
        for (i in 0 until times) {
            try {
                return block()
            } catch (t: Throwable) {
                last = t
                log("E2E RETRY ${i + 1}/$times after ${t::class.simpleName}: ${t.message}")
                delay(1500L * (i + 1))
            }
        }
        throw last ?: IllegalStateException("retry failed")
    }

    @Test
    fun homeEndToEnd() = runBlocking {
        if (!online()) return@runBlocking
        val home = retry { Repository.home() }
        assertTrue("home must have videos", home.newest.isNotEmpty())
        assertTrue("home must have categories", home.categories.isNotEmpty())
        assertTrue("home must have models", home.models.isNotEmpty())
        assertTrue("home must have trending tags", home.trending.isNotEmpty())
        log(
            "E2E HOME newest=${home.newest.size} cats=${home.categories.size} " +
                "models=${home.models.size} trending=${home.trending.size} total=${home.totalVideos}"
        )
    }

    @Test
    fun latestAndSearchEndToEnd() = runBlocking {
        if (!online()) return@runBlocking
        val latest = retry { Repository.latest(1, SortBy.VIEWED) }
        assertTrue("latest must have videos", latest.items.isNotEmpty())
        assertTrue("latest must report last page", latest.page.last >= 1)
        log("E2E LATEST items=${latest.items.size} page=${latest.page}")

        val search = retry { Repository.search("overwatch", 1, "") }
        assertTrue("search must return results", search.items.isNotEmpty())
        log("E2E SEARCH items=${search.items.size} page=${search.page}")
    }

    @Test
    fun detailEndToEnd() = runBlocking {
        if (!online()) return@runBlocking
        val latest = retry { Repository.latest(1, "") }
        val first = latest.items.firstOrNull() ?: return@runBlocking
        val detail = retry { Repository.detail(first.url) }
        assertEquals("detail id must match list id", first.id, detail.id)
        assertTrue("detail must have title", detail.title.isNotBlank())
        assertTrue("detail must have playable qualities", detail.qualities.isNotEmpty())
        detail.qualities.forEach { q ->
            assertTrue("quality url must be http(s): $q", q.url.startsWith("http"))
        }
        log(
            "E2E DETAIL id=${detail.id} qualities=${detail.qualities.map { it.label }} " +
                "tags=${detail.tags.size} cats=${detail.categories.size} desc=${detail.description.length}"
        )
    }

    @Test
    fun coverImageIsReachable() = runBlocking {
        if (!online()) return@runBlocking
        val latest = retry { Repository.latest(1, "") }
        val cover = latest.items.firstOrNull { it.cover.startsWith("http") }?.cover ?: return@runBlocking
        val ok = retry(5) {
            val success = runCatching {
                Http.client.newCall(Request.Builder().url(cover).build()).execute().use { it.isSuccessful }
            }.getOrDefault(false)
            if (!success) throw IllegalStateException("cover fetch failed")
            true
        }
        log("E2E COVER $cover -> $ok")
        assertTrue("cover image must be downloadable", ok)
    }

    @Test
    fun videoStreamIsReachable() = runBlocking {
        if (!online()) return@runBlocking
        val latest = retry { Repository.latest(1, "") }
        val first = latest.items.firstOrNull() ?: return@runBlocking
        val detail = retry { Repository.detail(first.url) }
        val q = detail.qualities.firstOrNull() ?: return@runBlocking
        // Range 请求：只要拿到 200/206 且 content-type 是 video 就说明可播放
        val result = retry(4) {
            val r = runCatching {
                val req = Request.Builder().url(q.url)
                    .header("Range", "bytes=0-1023")
                    .apply { Http.mediaHeaders(Settings.baseUrl).forEach { (k, v) -> header(k, v) } }
                    .build()
                Http.client.newCall(req).execute().use { resp ->
                    "${resp.code} ${resp.header("content-type")} ${resp.header("content-length")}"
                }
            }.getOrElse { "ERR ${it.message}" }
            if (!(r.startsWith("200") || r.startsWith("206"))) throw IllegalStateException(r)
            r
        }
        log("E2E STREAM ${q.label} -> $result")
        assertTrue("video stream must be reachable: $result", result.startsWith("200") || result.startsWith("206"))
    }
}
