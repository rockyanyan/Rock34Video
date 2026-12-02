package com.rule34.video.data.parser

import com.rule34.video.data.model.CategoryItem
import com.rule34.video.data.model.HomeData
import com.rule34.video.data.model.LinkItem
import com.rule34.video.data.model.ModelItem
import com.rule34.video.data.model.PageInfo
import com.rule34.video.data.model.PagedCategories
import com.rule34.video.data.model.PagedModels
import com.rule34.video.data.model.PagedVideos
import com.rule34.video.data.model.VideoCard
import com.rule34.video.data.model.VideoDetail
import com.rule34.video.data.model.VideoQuality
import org.jsoup.Jsoup
import org.jsoup.nodes.Document
import org.jsoup.nodes.Element

/**
 * 站点解析层。所有选择器都来自对真实页面的实测（2026-12 站点改版后的结构）。
 */
object Parser {

    /** 解析用的基准地址，仅用于把相对链接补全成绝对地址。 */
    private const val BASE = "https://rule34video.com"

    private fun doc(html: String): Document = Jsoup.parse(html, BASE)

    // ---------------------------------------------------------------- 列表

    /** 从列表页解析视频卡片。 */
    fun parseVideoCards(html: String): List<VideoCard> {
        val d = doc(html)
        val nodes = d.select("div.item.thumb[data-video-card-id]")
        if (nodes.isEmpty()) return emptyList()
        return nodes.mapNotNull { el -> runCatching { card(el) }.getOrNull() }
    }

    private fun card(el: Element): VideoCard? {
        val link = el.selectFirst("a.th") ?: return null
        val href = link.attr("href")
        val id = el.attr("data-video-card-id").toLongOrNull()
            ?: Regex("/video/(\\d+)/").find(href)?.groupValues?.get(1)?.toLongOrNull()
            ?: return null
        val img = el.selectFirst("div.img img.thumb")
        val cover = img?.let {
            it.attr("data-rd-src").ifEmpty { it.attr("src") }
        }.orEmpty()
        val title = link.attr("title").ifEmpty {
            el.selectFirst("div.thumb_title")?.text().orEmpty()
        }
        return VideoCard(
            id = id,
            url = href,
            title = title,
            cover = cover,
            preview = el.selectFirst("div.img")?.attr("data-preview").orEmpty(),
            duration = el.selectFirst("div.time")?.text().orEmpty(),
            views = el.selectFirst("div.video-views-count")?.text().orEmpty(),
            rating = el.selectFirst("div.video-card-meta__rating")?.text().orEmpty(),
            added = el.selectFirst("div.video-card-meta__date")?.text().orEmpty(),
            comments = el.selectFirst("div.video-card-meta__comments")?.text().orEmpty(),
            isHd = el.selectFirst("div.quality") != null,
        )
    }

    /** 解析分页信息。current 从 1 开始。 */
    fun parsePageInfo(html: String, current: Int): PageInfo {
        val d = doc(html)
        val pages = d.select("[data-page]")
            .mapNotNull { it.attr("data-page").toIntOrNull() }
        val last = pages.maxOrNull() ?: current
        return PageInfo(current = current, last = maxOf(last, current))
    }

    fun parseVideoList(html: String, page: Int): PagedVideos =
        PagedVideos(parseVideoCards(html), parsePageInfo(html, page))

    // ---------------------------------------------------------------- 分类

    fun parseCategories(html: String, page: Int): PagedCategories {
        val d = doc(html)
        val items = d.select("div#list_categories_categories_list_items div.thumb.item")
            .mapNotNull { el ->
                val a = el.selectFirst("a.th") ?: return@mapNotNull null
                val name = el.selectFirst("div.thumb_title")?.text()
                    ?: a.attr("href").trimEnd('/').substringAfterLast('/')
                val img = el.selectFirst("div.wrap_image img")
                CategoryItem(
                    name = name,
                    url = a.attr("href"),
                    cover = img?.let { it.attr("data-rd-src").ifEmpty { it.attr("src") } }.orEmpty(),
                )
            }
        return PagedCategories(items, parsePageInfo(html, page))
    }

    // ---------------------------------------------------------------- 作者

    fun parseModels(html: String, page: Int): PagedModels {
        val d = doc(html)
        val items = d.select("div#list_models_models_list_items div.item")
            .mapNotNull { el ->
                val a = el.selectFirst("a.wrap_item") ?: return@mapNotNull null
                val name = el.selectFirst("div.name")?.text()
                    ?: a.attr("href").trimEnd('/').substringAfterLast('/')
                val img = el.selectFirst("div.image img")
                ModelItem(
                    name = name,
                    url = a.attr("href"),
                    avatar = img?.let { it.attr("data-rd-src").ifEmpty { it.attr("src") } }.orEmpty(),
                    count = el.selectFirst("div.count span")?.text().orEmpty(),
                )
            }
        return PagedModels(items, parsePageInfo(html, page))
    }

    // ---------------------------------------------------------------- 首页

    fun parseHome(html: String): HomeData {
        val d = doc(html)

        val trending = d.select("div.search-cloud a.button").map { a ->
            LinkItem(name = a.text(), url = a.attr("href"))
        }

        // 侧边栏 "Top Categories" 与 "Top Artists" 结构一致，用标题定位各自的 box
        val boxes = d.select("div.box")
        var categories = emptyList<CategoryItem>()
        var models = emptyList<ModelItem>()
        for (box in boxes) {
            val title = box.selectFirst("h2.title")?.text().orEmpty()
            when {
                title.contains("Categories", ignoreCase = true) -> {
                    categories = box.select("div.aside_wrap a.item").mapNotNull { a ->
                        val href = a.attr("href")
                        if (!href.contains("/categories/")) return@mapNotNull null
                        val img = a.selectFirst("div.image img")
                        CategoryItem(
                            name = a.selectFirst("div.name")?.ownText()?.ifBlank {
                                a.selectFirst("div.name")?.text().orEmpty()
                            }.orEmpty(),
                            url = href,
                            cover = img?.attr("src").orEmpty(),
                        )
                    }
                }
                title.contains("Artists", ignoreCase = true) -> {
                    models = box.select("div.aside_wrap a.item").mapNotNull { a ->
                        val href = a.attr("href")
                        if (!href.contains("/models/")) return@mapNotNull null
                        val img = a.selectFirst("div.image img")
                        ModelItem(
                            name = a.selectFirst("div.name")?.ownText()?.ifBlank {
                                a.selectFirst("div.name")?.text().orEmpty()
                            }.orEmpty(),
                            url = href,
                            avatar = img?.attr("src").orEmpty(),
                            count = a.selectFirst("div.count span")?.text().orEmpty(),
                        )
                    }
                }
            }
        }

        val total = d.selectFirst("h2.title span.total_results")?.text()
            ?.trim('(', ')') ?: ""
        val newest = parseVideoCards(html)
        return HomeData(trending, categories, models, newest, total)
    }

    // ---------------------------------------------------------------- 详情

    fun parseDetail(html: String): VideoDetail {
        val d = doc(html)
        val id = Regex("/video/(\\d+)/").find(
            d.selectFirst("div.video_tools")?.attr("data-video-url").orEmpty()
        )?.groupValues?.get(1)?.toLongOrNull()
            ?: d.selectFirst("div.video_tools")?.attr("data-video-id")?.toLongOrNull()
            ?: 0L

        val title = d.selectFirst("h1.title_video")?.text()
            ?: d.selectFirst("div.video_tools")?.attr("data-video-title").orEmpty()

        val flash = d.select("script").firstOrNull { it.data().contains("var flashvars") }?.data()
            ?: ""

        fun flash(key: String): String {
            val m = Regex("$key:\\s*'((?:[^'\\\\]|\\\\.)*)'").find(flash) ?: return ""
            return m.groupValues[1].replace("\\'", "'").replace("\\/", "/")
        }

        val qualities = buildList {
            val u1 = flash("video_url")
            if (u1.isNotEmpty()) add(VideoQuality(flash("video_url_text").ifEmpty { "360p" }, u1, false))
            val u2 = flash("video_alt_url")
            if (u2.isNotEmpty()) add(VideoQuality(flash("video_alt_url_text").ifEmpty { "480p" }, u2, false))
            val u3 = flash("video_alt_url2")
            if (u3.isNotEmpty()) {
                add(VideoQuality(flash("video_alt_url2_text").ifEmpty { "720p" }, u3, flash("video_alt_url2_hd") == "1"))
            }
        }.sortedByDescending { it.height }

        val meta = d.select("div.vp-meta span.item_info > span").map { it.text() }
        val added = meta.getOrNull(0).orEmpty()
        val views = meta.getOrNull(1).orEmpty()
        val duration = meta.getOrNull(2).orEmpty()

        val rating = d.selectFirst("div.vp-voters")?.text()
            ?: d.selectFirst("span.vp-score")?.text().orEmpty()

        val description = d.selectFirst("div.vp-desc")?.text().orEmpty()

        val cover = flash("preview_url").ifEmpty {
            d.selectFirst("meta[property=og:image]")?.attr("content").orEmpty()
        }
        val previewMp4 = d.selectFirst("div.img.wrap_image")?.attr("data-preview").orEmpty()

        // 标签：分组标题 + 组内 a.tag_item
        val tags = mutableListOf<LinkItem>()
        val characters = mutableListOf<LinkItem>()
        for (group in d.select("div.vp-group")) {
            val label = group.selectFirst("div.vp-group__title")?.text().orEmpty()
            val links = group.select("a.tag_item").map {
                LinkItem(name = it.text(), url = it.attr("href"))
            }.filter { it.name.isNotBlank() && !it.name.startsWith("+") }
            when {
                label.contains("Character", true) -> characters += links
                label.contains("Tag", true) -> tags += links
                else -> tags += links
            }
        }
        if (tags.isEmpty()) {
            d.select("a.tag_item[href*=/tags/]").forEach {
                val item = LinkItem(name = it.text(), url = it.attr("href"))
                if (tags.none { t -> t.url == item.url }) tags += item
            }
        }

        val categories = d.select("a.video_meta_pill[href*=/categories/]").mapNotNull { a ->
            val href = a.attr("href")
            val name = a.selectFirst("span")?.text().ifNullOrBlank { a.text() }
            LinkItem(name = name, url = href, image = a.selectFirst("img")?.attr("src").orEmpty())
        }.distinctBy { it.url }

        val artists = d.select("a.video_meta_pill[href*=/models/]").map { a ->
            LinkItem(
                name = a.selectFirst("span")?.text().ifNullOrBlank { a.text() },
                url = a.attr("href"),
                image = a.selectFirst("img")?.attr("src").orEmpty(),
            )
        }.distinctBy { it.url }

        val uploader = d.selectFirst("div.vp-credits a.btn_link")?.let { a ->
            LinkItem(
                name = a.ownText().ifBlank { a.text() },
                url = a.attr("href"),
                image = a.selectFirst("img")?.attr("src").orEmpty(),
            )
        }

        val url = d.selectFirst("div.video_tools")?.attr("data-video-url").orEmpty()

        return VideoDetail(
            id = id,
            url = url,
            title = title,
            description = description,
            cover = cover,
            previewMp4 = previewMp4,
            duration = duration,
            views = views,
            rating = rating,
            added = added,
            likes = d.selectFirst("a.rate-like")?.attr("aria-label").orEmpty(),
            categories = categories,
            tags = tags,
            characters = characters,
            artists = artists,
            uploader = uploader,
            qualities = qualities,
        )
    }

    /** 相关视频。 */
    fun parseRelated(html: String): List<VideoCard> {
        val d = doc(html)
        val container = d.selectFirst("div#custom_list_videos_related_videos_items") ?: return emptyList()
        return container.select("div.item.thumb[data-video-card-id]")
            .mapNotNull { runCatching { card(it) }.getOrNull() }
    }

    private fun String?.ifNullOrBlank(fallback: () -> String): String =
        if (this.isNullOrBlank()) fallback() else this
}
