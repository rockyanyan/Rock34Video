package com.rule34.video.data

import com.rule34.video.data.model.HomeData
import com.rule34.video.data.model.PagedCategories
import com.rule34.video.data.model.PagedModels
import com.rule34.video.data.model.PagedVideos
import com.rule34.video.data.model.VideoCard
import com.rule34.video.data.model.VideoDetail
import com.rule34.video.data.net.Fetcher
import com.rule34.video.data.parser.Parser
import java.net.URLEncoder

/**
 * 站点数据仓库：负责拼接 URL、抓取页面并交给 [Parser] 解析。
 */
object Repository {

    private fun enc(s: String): String = URLEncoder.encode(s, "UTF-8")

    suspend fun home(): HomeData = Parser.parseHome(Fetcher.get("/"))

    /** 最新视频列表；sortBy 见 [SortBy]。 */
    suspend fun latest(page: Int, sortBy: String = SortBy.POST_DATE): PagedVideos {
        val path = buildString {
            append("/latest-updates/")
            if (page > 1) append("$page/")
            append("?sort_by=").append(sortBy)
        }
        return Parser.parseVideoList(Fetcher.get(path), page)
    }

    /** 搜索。 */
    suspend fun search(query: String, page: Int, sortBy: String = ""): PagedVideos {
        val path = buildString {
            append("/search/").append(enc(query.trim()).replace("+", "%20")).append("/")
            if (page > 1) append("$page/")
            if (sortBy.isNotEmpty()) append("?sort_by=").append(sortBy)
        }
        return Parser.parseVideoList(Fetcher.get(path), page)
    }

    /** 分类列表页。 */
    suspend fun categories(page: Int): PagedCategories =
        Parser.parseCategories(Fetcher.get("/categories/" + if (page > 1) "$page/" else ""), page)

    /** 分类详情（该分类下的视频）。 */
    suspend fun categoryVideos(slug: String, page: Int, sortBy: String = ""): PagedVideos {
        val path = buildString {
            append("/categories/").append(slug).append("/")
            if (page > 1) append("$page/")
            if (sortBy.isNotEmpty()) append("?sort_by=").append(sortBy)
        }
        return Parser.parseVideoList(Fetcher.get(path), page)
    }

    /** 标签详情（该标签下的视频）。 */
    suspend fun tagVideos(slug: String, page: Int, sortBy: String = ""): PagedVideos {
        val path = buildString {
            append("/tags/").append(slug).append("/")
            if (page > 1) append("$page/")
            if (sortBy.isNotEmpty()) append("?sort_by=").append(sortBy)
        }
        return Parser.parseVideoList(Fetcher.get(path), page)
    }

    /** 作者列表页。 */
    suspend fun models(page: Int): PagedModels =
        Parser.parseModels(Fetcher.get("/models/" + if (page > 1) "$page/" else ""), page)

    /** 作者详情（该作者下的视频）。 */
    suspend fun modelVideos(slug: String, page: Int, sortBy: String = ""): PagedVideos {
        val path = buildString {
            append("/models/").append(slug).append("/")
            if (page > 1) append("$page/")
            if (sortBy.isNotEmpty()) append("?sort_by=").append(sortBy)
        }
        return Parser.parseVideoList(Fetcher.get(path), page)
    }

    /** 热门标签（用于标签页顶部的推荐）。 */
    suspend fun trendingTags(): List<com.rule34.video.data.model.LinkItem> =
        Parser.parseHome(Fetcher.get("/tags/")).trending

    /** 视频详情。 */
    suspend fun detail(url: String): VideoDetail = Parser.parseDetail(Fetcher.get(url))

    /** 相关视频。 */
    suspend fun related(url: String): List<VideoCard> =
        Parser.parseRelated(Fetcher.get(url))

    /** 直接抓取任意路径（调试用）。 */
    suspend fun raw(path: String): String = Fetcher.get(path)
}

/** 站点支持的排序方式。 */
object SortBy {
    const val POST_DATE = "post_date"
    const val VIEWED = "video_viewed"
    const val RATING = "rating"
    const val DURATION = "duration"
    const val RANDOM = "pseudo_rand"

    val all = listOf(POST_DATE, VIEWED, RATING, DURATION, RANDOM)

    fun label(value: String): String = when (value) {
        VIEWED -> "Most viewed"
        RATING -> "Top rated"
        DURATION -> "Longest"
        RANDOM -> "Random"
        else -> "Newest"
    }
}
