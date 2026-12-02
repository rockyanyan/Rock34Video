package com.rule34.video.data.model

/** 列表页中的视频卡片。 */
data class VideoCard(
    val id: Long,
    val url: String,
    val title: String,
    val cover: String,
    val preview: String,
    val duration: String,
    val views: String,
    val rating: String,
    val added: String,
    val comments: String,
    val isHd: Boolean,
)

/** 视频详情。 */
data class VideoDetail(
    val id: Long,
    val url: String,
    val title: String,
    val description: String,
    val cover: String,
    val previewMp4: String,
    val duration: String,
    val views: String,
    val rating: String,
    val added: String,
    val likes: String,
    val categories: List<LinkItem>,
    val tags: List<LinkItem>,
    val characters: List<LinkItem>,
    val artists: List<LinkItem>,
    val uploader: LinkItem?,
    val qualities: List<VideoQuality>,
)

/** 可播放清晰度。 */
data class VideoQuality(
    val label: String,
    val url: String,
    val isHd: Boolean,
) {
    val height: Int
        get() = label.filter { it.isDigit() }.toIntOrNull() ?: 0
}

/** 通用的“名称 + 链接”条目（标签、分类、作者、上传者）。 */
data class LinkItem(
    val name: String,
    val url: String,
    val image: String = "",
    val count: String = "",
)

/** 分类条目（带封面）。 */
data class CategoryItem(
    val name: String,
    val url: String,
    val cover: String,
)

/** 作者 / 模特条目。 */
data class ModelItem(
    val name: String,
    val url: String,
    val avatar: String,
    val count: String,
)

/** 首页聚合数据。 */
data class HomeData(
    val trending: List<LinkItem>,
    val categories: List<CategoryItem>,
    val models: List<ModelItem>,
    val newest: List<VideoCard>,
    val totalVideos: String,
)

/** 分页信息。 */
data class PageInfo(
    val current: Int,
    val last: Int,
) {
    val hasNext: Boolean get() = current < last
}

/** 带分页的列表结果。 */
data class PagedVideos(
    val items: List<VideoCard>,
    val page: PageInfo,
)

/** 带分页的分类列表。 */
data class PagedCategories(
    val items: List<CategoryItem>,
    val page: PageInfo,
)

/** 带分页的作者列表。 */
data class PagedModels(
    val items: List<ModelItem>,
    val page: PageInfo,
)

/** 评论。 */
data class CommentItem(
    val author: String,
    val avatar: String,
    val time: String,
    val content: String,
    val likes: String,
)
