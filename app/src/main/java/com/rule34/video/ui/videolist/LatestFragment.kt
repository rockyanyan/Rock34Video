package com.rule34.video.ui.videolist

import android.os.Bundle
import android.view.View
import com.rule34.video.data.Repository
import com.rule34.video.data.model.PagedVideos
import com.rule34.video.databinding.FragmentVideoListBinding
import com.rule34.video.ui.common.BaseVideoListFragment

/** 最新视频列表（带排序）。 */
class LatestFragment : BaseVideoListFragment() {

    override suspend fun load(page: Int, sortBy: String): PagedVideos =
        Repository.latest(page, sortBy)

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        SortChips.bind(binding.chipSort) { sort ->
            sortBy = sort
            refresh()
        }
    }

    override fun onDestroyView() {
        // 注意：必须在 super.onDestroyView() 之前访问 binding，
        // 基类在 super 里会把 _binding 置空，之后访问会 NPE。
        binding.chipSort.removeAllViews()
        super.onDestroyView()
    }
}
