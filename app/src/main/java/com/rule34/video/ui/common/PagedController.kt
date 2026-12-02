package com.rule34.video.ui.common

import android.view.View
import android.widget.TextView
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.lifecycleScope
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import androidx.swiperefreshlayout.widget.SwipeRefreshLayout
import com.rule34.video.R
import com.rule34.video.data.model.PagedVideos
import com.rule34.video.data.model.VideoCard
import com.rule34.video.ui.adapter.VideoAdapter
import kotlinx.coroutines.launch

/**
 * 分页列表控制器：把「下拉刷新 + 滚动加载 + 空态/加载态」这套逻辑集中起来，
 * 供各种列表页面复用（首页列表、搜索结果、分类/标签/作者详情、收藏、历史）。
 */
class PagedController(
    private val owner: LifecycleOwner,
    private val rv: RecyclerView,
    private val refresh: SwipeRefreshLayout?,
    private val progress: View?,
    private val empty: View?,
    private val emptyText: TextView?,
    private val load: suspend (page: Int) -> PagedVideos,
    private val onBind: (List<VideoCard>) -> Unit = {},
) {

    private var page = 1
    private var lastPage = 1
    private var loading = false
    private val all = mutableListOf<VideoCard>()
    private var adapter: VideoAdapter? = null

    val items: List<VideoCard> get() = all

    fun attach(listAdapter: VideoAdapter) {
        adapter = listAdapter
        rv.layoutManager = LinearLayoutManager(rv.context)
        rv.adapter = listAdapter
        refresh?.setOnRefreshListener { reload() }
        rv.addOnScrollListener(object : RecyclerView.OnScrollListener() {
            override fun onScrolled(r: RecyclerView, dx: Int, dy: Int) {
                if (dy <= 0 || loading) return
                val lm = r.layoutManager as? LinearLayoutManager ?: return
                if (lm.findLastVisibleItemPosition() >= listAdapter.itemCount - 3) loadMore()
            }
        })
    }

    fun reload() {
        if (loading) return
        loading = true
        showLoading(true)
        owner.lifecycleScope.launch {
            runCatching { load(1) }
                .onSuccess { result ->
                    all.clear()
                    all.addAll(result.items)
                    adapter?.submitList(all.toList())
                    lastPage = result.page.last
                    page = 1
                    showEmpty(all.isEmpty())
                }
                .onFailure { showError() }
            refresh?.isRefreshing = false
            showLoading(false)
            loading = false
        }
    }

    private fun loadMore() {
        if (loading || page >= lastPage) return
        loading = true
        val next = page + 1
        owner.lifecycleScope.launch {
            runCatching { load(next) }
                .onSuccess { result ->
                    page = next
                    lastPage = result.page.last
                    all.addAll(result.items.filter { new -> all.none { it.id == new.id } })
                    adapter?.submitList(all.toList())
                }
            loading = false
        }
    }

    private fun showLoading(show: Boolean) {
        progress?.visibility = if (show) View.VISIBLE else View.GONE
    }

    private fun showEmpty(isEmpty: Boolean) {
        empty?.visibility = if (isEmpty) View.VISIBLE else View.GONE
        emptyText?.setText(R.string.empty)
    }

    private fun showError() {
        empty?.visibility = View.VISIBLE
        emptyText?.setText(R.string.error_network)
        refresh?.isRefreshing = false
    }
}
