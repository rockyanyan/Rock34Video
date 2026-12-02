package com.rule34.video.ui.common

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.fragment.app.Fragment
import androidx.lifecycle.lifecycleScope
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.rule34.video.R
import com.rule34.video.data.Repository
import com.rule34.video.data.model.PagedVideos
import com.rule34.video.databinding.FragmentVideoListBinding
import com.rule34.video.ui.adapter.VideoAdapter
import com.rule34.video.ui.video.VideoDetailActivity
import kotlinx.coroutines.launch

/**
 * 通用视频列表 Fragment：支持下拉刷新 + 滚动加载更多 + 排序。
 * 子类只需实现 [load]。
 */
abstract class BaseVideoListFragment : Fragment() {

    private var _binding: FragmentVideoListBinding? = null
    protected val binding get() = _binding!!

    protected lateinit var adapter: VideoAdapter
    private var page = 1
    private var lastPage = 1
    private var loading = false
    private val all = mutableListOf<com.rule34.video.data.model.VideoCard>()

    /** 当前排序方式。 */
    protected var sortBy: String = ""

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?,
    ): View {
        _binding = FragmentVideoListBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        adapter = VideoAdapter(
            onClick = { card ->
                startActivity(VideoDetailActivity.intent(requireContext(), card.url))
            },
            onLongClick = { card -> onCardLongClick(card) },
        )
        binding.rvVideos.layoutManager = LinearLayoutManager(requireContext())
        binding.rvVideos.adapter = adapter
        binding.refresh.setOnRefreshListener { refresh() }
        binding.rvVideos.addOnScrollListener(object : RecyclerView.OnScrollListener() {
            override fun onScrolled(rv: RecyclerView, dx: Int, dy: Int) {
                if (dy <= 0 || loading) return
                val lm = rv.layoutManager as? LinearLayoutManager ?: return
                if (lm.findLastVisibleItemPosition() >= adapter.itemCount - 3) loadMore()
            }
        })
        if (autoLoad) refresh()
    }

    /** 是否在视图创建时立刻加载。 */
    protected open val autoLoad: Boolean get() = true

    /** 长按卡片，默认不处理。 */
    protected open fun onCardLongClick(card: com.rule34.video.data.model.VideoCard) {}

    /** 子类实现：返回指定页的数据。 */
    protected abstract suspend fun load(page: Int, sortBy: String): PagedVideos

    /** 空状态文案。 */
    protected open fun emptyText(): String = getString(R.string.empty)

    fun refresh() {
        if (loading) return
        page = 1
        loading = true
        showLoading(true)
        viewLifecycleOwner.lifecycleScope.launch {
            runCatching { load(1, sortBy) }
                .onSuccess { result ->
                    all.clear()
                    all.addAll(result.items)
                    adapter.submitList(all.toList())
                    lastPage = result.page.last
                    page = 1
                    binding.layoutEmpty.visibility =
                        if (all.isEmpty()) View.VISIBLE else View.GONE
                    binding.tvEmpty.text = emptyText()
                    binding.refresh.isRefreshing = false
                }
                .onFailure {
                    binding.layoutEmpty.visibility = View.VISIBLE
                    binding.tvEmpty.text = getString(R.string.error_network)
                    binding.refresh.isRefreshing = false
                }
            showLoading(false)
            loading = false
        }
    }

    private fun loadMore() {
        if (loading || page >= lastPage) return
        loading = true
        val next = page + 1
        viewLifecycleOwner.lifecycleScope.launch {
            runCatching { load(next, sortBy) }
                .onSuccess { result ->
                    page = next
                    lastPage = result.page.last
                    val start = all.size
                    all.addAll(result.items.filter { new -> all.none { it.id == new.id } })
                    adapter.submitList(all.toList())
                    if (all.size > start) adapter.notifyItemRangeInserted(start, all.size - start)
                }
            loading = false
        }
    }

    private fun showLoading(show: Boolean) {
        binding.progress.visibility = if (show) View.VISIBLE else View.GONE
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}
