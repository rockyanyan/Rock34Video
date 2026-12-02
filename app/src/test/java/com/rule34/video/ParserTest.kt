package com.rule34.video

import com.rule34.video.data.parser.Parser
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * 解析层离线验证：用真实抓取下来的页面样本跑一遍 Parser，
 * 确保选择器与站点当前结构一致（不依赖网络）。
 */
class ParserTest {

    private fun sample(name: String): String {
        val f = File("E:/rule34/_work/samples/$name")
        assertTrue("missing sample: ${f.absolutePath}", f.exists())
        return f.readText()
    }

    @Test
    fun home() {
        val home = Parser.parseHome(sample("real_home.html"))
        println("HOME trending=${home.trending.size} categories=${home.categories.size} models=${home.models.size} newest=${home.newest.size} total=${home.totalVideos}")
        println("  trending sample: " + home.trending.take(3).map { it.name + " -> " + it.url })
        println("  cat sample: " + home.categories.take(3).map { it.name + " | " + it.cover })
        println("  model sample: " + home.models.take(3).map { it.name + " | " + it.count })
        println("  newest sample: " + home.newest.take(2).map { it.title + " | " + it.duration + " | " + it.views + " | " + it.added + " | " + it.cover })
        assertTrue(home.newest.isNotEmpty())
        assertTrue(home.trending.isNotEmpty())
    }

    @Test
    fun videoList() {
        val list = Parser.parseVideoList(sample("real_latest.html"), 1)
        println("LATEST items=${list.items.size} page=${list.page}")
        list.items.take(2).forEach {
            println("  ${it.id} ${it.title} dur=${it.duration} views=${it.views} rating=${it.rating} added=${it.added} hd=${it.isHd}")
            println("    cover=${it.cover}")
        }
        assertTrue(list.items.isNotEmpty())
    }

    @Test
    fun categories() {
        val c = Parser.parseCategories(sample("real_categories.html"), 1)
        println("CATEGORIES items=${c.items.size} page=${c.page}")
        c.items.take(3).forEach { println("  ${it.name} ${it.url} ${it.cover}") }
        assertTrue(c.items.isNotEmpty())
    }

    @Test
    fun models() {
        val m = Parser.parseModels(sample("real_models.html"), 1)
        println("MODELS items=${m.items.size} page=${m.page}")
        m.items.take(3).forEach { println("  ${it.name} ${it.url} ${it.avatar} ${it.count}") }
        assertTrue(m.items.isNotEmpty())
    }

    @Test
    fun detail() {
        val d = Parser.parseDetail(sample("real_video.html"))
        println("DETAIL id=${d.id} title=${d.title}")
        println("  added=${d.added} views=${d.views} duration=${d.duration} rating=${d.rating} likes=${d.likes}")
        println("  cover=${d.cover}")
        println("  desc=${d.description.take(80)}")
        println("  qualities=${d.qualities.map { it.label + "=" + it.url.takeLast(40) }}")
        println("  categories=${d.categories.map { it.name }}")
        println("  tags=${d.tags.map { it.name }}")
        println("  characters=${d.characters.map { it.name }}")
        println("  artists=${d.artists.map { it.name }}")
        println("  uploader=${d.uploader}")
        assertTrue(d.title.isNotEmpty())
        assertTrue(d.qualities.isNotEmpty())
    }

    @Test
    fun related() {
        val r = Parser.parseRelated(sample("real_video.html"))
        println("RELATED items=${r.size}")
        r.take(2).forEach { println("  ${it.id} ${it.title}") }
        assertTrue(r.isNotEmpty())
    }
}
