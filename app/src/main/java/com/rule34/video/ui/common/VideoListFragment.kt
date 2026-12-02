package com.rule34.video.ui.common

import android.os.Bundle
import android.view.View
import com.rule34.video.data.Repository
import com.rule34.video.data.model.PagedVideos
import com.rule34.video.ui.videolist.SortChips

/**
 * 通用视频列表页：搜索 / 分类 / 标签 / 作者 四种来源共用。
 */
class VideoListFragment : BaseVideoListFragment() {

    override suspend fun load(page: Int, sortBy: String): PagedVideos = when (kind) {
        KIND_SEARCH -> Repository.search(key, page, sortBy)
        KIND_CATEGORY -> Repository.categoryVideos(slugOf(key), page, sortBy)
        KIND_TAG -> Repository.tagVideos(slugOf(key), page, sortBy)
        KIND_MODEL -> Repository.modelVideos(slugOf(key), page, sortBy)
        else -> Repository.latest(page, sortBy)
    }
    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        if (sortable) {
            SortChips.bind(binding.chipSort) { sort ->
                sortBy = sort
                refresh()
            }
        } else {
            binding.sortBar.visibility = View.GONE
        }
    }

    private val kind: String get() = requireArguments().getString(ARG_KIND).orEmpty()
    private val key: String get() = requireArguments().getString(ARG_KEY).orEmpty()
    private val sortable: Boolean get() = requireArguments().getBoolean(ARG_SORTABLE, true)

    /** 搜索页由搜索框触发首次加载，其余自动加载。 */
    override val autoLoad: Boolean get() = kind != KIND_SEARCH || key.isNotBlank()

    /** 支持传入完整 URL 或 slug。 */
    private fun slugOf(raw: String): String =
        raw.trimEnd('/').substringAfterLast('/').ifEmpty { raw }

    companion object {
        const val KIND_SEARCH = "search"
        const val KIND_CATEGORY = "category"
        const val KIND_TAG = "tag"
        const val KIND_MODEL = "model"

        private const val ARG_KIND = "kind"
        private const val ARG_KEY = "key"
        private const val ARG_SORTABLE = "sortable"

        fun newInstance(kind: String, key: String, sortable: Boolean = true): VideoListFragment =
            VideoListFragment().apply {
                arguments = Bundle().apply {
                    putString(ARG_KIND, kind)
                    putString(ARG_KEY, key)
                    putBoolean(ARG_SORTABLE, sortable)
                }
            }
    }
}
