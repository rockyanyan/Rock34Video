package com.rule34.video.ui.list

import android.os.Bundle
import android.view.View
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.google.android.material.snackbar.Snackbar
import com.rule34.video.R
import com.rule34.video.data.model.PagedVideos
import com.rule34.video.data.model.PageInfo
import com.rule34.video.data.model.VideoCard
import com.rule34.video.data.store.FavoriteStore
import com.rule34.video.data.store.HistoryStore
import com.rule34.video.ui.common.BaseVideoListFragment

/**
 * 我的列表：观看历史 / 收藏。
 *
 * 两者都是本地数据（站点收藏需要登录），因此不走分页，一次给全量。
 */
class MyListFragment : BaseVideoListFragment() {

    override suspend fun load(page: Int, sortBy: String): PagedVideos {
        val items = if (type == TYPE_FAVORITE) FavoriteStore.all() else HistoryStore.all()
        return PagedVideos(items, PageInfo(current = 1, last = 1))
    }

    override fun emptyText(): String =
        if (type == TYPE_FAVORITE) getString(R.string.fav_empty) else getString(R.string.history_empty)

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        binding.sortBar.visibility = View.GONE
    }

    override fun onCardLongClick(card: VideoCard) {
        val isFavorite = type == TYPE_FAVORITE
        val itemLabel = getString(R.string.action_remove)
        MaterialAlertDialogBuilder(requireContext())
            .setTitle(card.title)
            .setItems(arrayOf(itemLabel)) { _, _ ->
                if (isFavorite) FavoriteStore.remove(card.id) else HistoryStore.remove(card.id)
                refresh()
                Snackbar.make(binding.root, R.string.action_remove, Snackbar.LENGTH_SHORT).show()
            }
            .setNegativeButton(android.R.string.cancel, null)
            .show()
    }

    private val type: Int get() = requireArguments().getInt(ARG_TYPE, TYPE_HISTORY)

    companion object {
        const val TYPE_HISTORY = 0
        const val TYPE_FAVORITE = 1
        private const val ARG_TYPE = "type"

        fun newInstance(type: Int): MyListFragment = MyListFragment().apply {
            arguments = Bundle().apply { putInt(ARG_TYPE, type) }
        }
    }
}
