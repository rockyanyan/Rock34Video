package com.rule34.video

import com.rule34.video.data.parser.Parser
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * 用刚刚从线上抓下来的页面样本（samples/live_*.html）跑一遍解析层，
 * 验证 Parser 对站点当前结构（含分页、排序、分类/标签/作者页）都能正确解析。
 */
class ParserLiveTest {

    private fun sample(name: String): String {
        val f = File("E:/rule34/_work/samples/$name")
        assertTrue("missing sample: ${f.absolutePath}", f.exists())
        return f.readText()
    }

    @Test
    fun homeLive() {
        val home = Parser.parseHome(sample("live_home.html"))
        println("LIVE HOME trending=${home.trending.size} categories=${home.categories.size} " +
            "models=${home.models.size} newest=${home.newest.size} total=${home.totalVideos}")
        assertTrue(home.trending.isNotEmpty())
        assertTrue(home.categories.isNotEmpty())
        assertTrue(home.models.isNotEmpty())
        assertTrue(home.newest.isNotEmpty())
    }

    @Test
    fun latestLive() {
        val p1 = Parser.parseVideoList(sample("live_latest.html"), 1)
        println("LIVE LATEST page1 items=${p1.items.size} page=${p1.page}")
        assertTrue(p1.items.isNotEmpty())
        assertTrue(p1.page.last > 1)

        val p2 = Parser.parseVideoList(sample("live_latest_p2.html"), 2)
        println("LIVE LATEST page2 items=${p2.items.size} page=${p2.page}")
        assertTrue(p2.items.isNotEmpty())
        // 第二页内容不应与第一页重复
        val ids1 = p1.items.map { it.id }.toSet()
        val overlap = p2.items.count { it.id in ids1 }
        println("LIVE LATEST overlap between page1/page2 = $overlap")
        assertTrue(overlap < p2.items.size)

        val viewed = Parser.parseVideoList(sample("live_latest_viewed.html"), 1)
        println("LIVE LATEST(sorted by views) items=${viewed.items.size}")
        assertTrue(viewed.items.isNotEmpty())
    }

    @Test
    fun searchLive() {
        val r = Parser.parseVideoList(sample("live_search.html"), 1)
        println("LIVE SEARCH items=${r.items.size} page=${r.page}")
        r.items.take(3).forEach { println("  ${it.id} ${it.title.take(60)}") }
        assertTrue(r.items.isNotEmpty())
    }

    @Test
    fun categoriesAndModelsLive() {
        val c = Parser.parseCategories(sample("live_categories.html"), 1)
        println("LIVE CATEGORIES items=${c.items.size} page=${c.page}")
        assertTrue(c.items.isNotEmpty())

        val m = Parser.parseModels(sample("live_models.html"), 1)
        println("LIVE MODELS items=${m.items.size} page=${m.page}")
        assertTrue(m.items.isNotEmpty())
    }

    @Test
    fun categoryTagModelVideosLive() {
        val cv = Parser.parseVideoList(sample("live_category_videos.html"), 1)
        println("LIVE CATEGORY VIDEOS items=${cv.items.size} page=${cv.page}")
        assertTrue(cv.items.isNotEmpty())

        val tv = Parser.parseVideoList(sample("live_tag_videos.html"), 1)
        println("LIVE TAG VIDEOS items=${tv.items.size} page=${tv.page}")
        assertTrue(tv.items.isNotEmpty())

        val mv = Parser.parseVideoList(sample("live_model_videos.html"), 1)
        println("LIVE MODEL VIDEOS items=${mv.items.size} page=${mv.page}")
        assertTrue(mv.items.isNotEmpty())
    }

    @Test
    fun detailLive() {
        val d = Parser.parseDetail(sample("live_video.html"))
        println("LIVE DETAIL id=${d.id} title=${d.title}")
        println("  added=${d.added} views=${d.views} duration=${d.duration} rating=${d.rating}")
        println("  qualities=${d.qualities.map { it.label + " hd=" + it.isHd }}")
        println("  categories=${d.categories.map { it.name }}")
        println("  tags=${d.tags.size} characters=${d.characters.map { it.name }}")
        println("  artists=${d.artists.map { it.name }} uploader=${d.uploader?.name}")
        assertTrue(d.id > 0)
        assertTrue(d.title.isNotEmpty())
        assertTrue(d.qualities.isNotEmpty())
        assertTrue(d.categories.isNotEmpty())
        assertTrue(d.tags.none { it.name.startsWith("+") })
    }

    @Test
    fun relatedLive() {
        val r = Parser.parseRelated(sample("live_video.html"))
        println("LIVE RELATED items=${r.size}")
        assertTrue(r.isNotEmpty())
    }
}
