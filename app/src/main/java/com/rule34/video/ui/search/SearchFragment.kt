package com.rule34.video.ui.search

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.view.inputmethod.EditorInfo
import android.view.inputmethod.InputMethodManager
import androidx.core.content.getSystemService
import androidx.fragment.app.Fragment
import androidx.lifecycle.lifecycleScope
import androidx.recyclerview.widget.LinearLayoutManager
import com.rule34.video.R
import com.rule34.video.data.Repository
import com.rule34.video.databinding.FragmentSearchBinding
import com.rule34.video.ui.adapter.VideoAdapter
import com.rule34.video.ui.video.VideoDetailActivity
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

/** 搜索页：输入关键词后分页加载结果。 */
class SearchFragment : Fragment() {

    private var _binding: FragmentSearchBinding? = null
    private val binding get() = _binding!!

    private lateinit var adapter: VideoAdapter
    private var job: Job? = null
    private var page = 1
    private var lastPage = 1
    private var loading = false
    private var query = ""
    private val all = mutableListOf<com.rule34.video.data.model.VideoCard>()

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?,
    ): View {
        _binding = FragmentSearchBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        adapter = VideoAdapter(onClick = { card ->
            startActivity(VideoDetailActivity.intent(requireContext(), card.url))
        })
        binding.rvVideos.layoutManager = LinearLayoutManager(requireContext())
        binding.rvVideos.adapter = adapter
        binding.rvVideos.addOnScrollListener(object : androidx.recyclerview.widget.RecyclerView.OnScrollListener() {
            override fun onScrolled(rv: androidx.recyclerview.widget.RecyclerView, dx: Int, dy: Int) {
                if (dy <= 0 || loading) return
                val lm = rv.layoutManager as? LinearLayoutManager ?: return
                if (lm.findLastVisibleItemPosition() >= adapter.itemCount - 3) loadMore()
            }
        })
        binding.refresh.setOnRefreshListener { search(query) }
        binding.btnSearch.setOnClickListener { submit() }
        binding.btnRetry.setOnClickListener { search(query) }
        binding.etSearch.setOnEditorActionListener { _, actionId, _ ->
            if (actionId == EditorInfo.IME_ACTION_SEARCH) {
                submit()
                true
            } else {
                false
            }
        }
        binding.layoutEmpty.visibility = View.VISIBLE
    }

    private fun submit() {
        val q = binding.etSearch.text?.toString()?.trim().orEmpty()
        if (q.isEmpty()) return
        binding.etSearch.clearFocus()
        requireContext().getSystemService<InputMethodManager>()
            ?.hideSoftInputFromWindow(binding.etSearch.windowToken, 0)
        search(q)
    }

    private fun search(q: String) {
        if (q.isEmpty()) return
        query = q
        job?.cancel()
        loading = true
        binding.progress.visibility = View.VISIBLE
        binding.layoutEmpty.visibility = View.GONE
        binding.btnRetry.visibility = View.GONE
        job = viewLifecycleOwner.lifecycleScope.launch {
            runCatching { Repository.search(q, 1, "") }
                .onSuccess { result ->
                    all.clear()
                    all.addAll(result.items)
                    adapter.submitList(all.toList())
                    page = 1
                    lastPage = result.page.last
                    binding.layoutEmpty.visibility = if (all.isEmpty()) View.VISIBLE else View.GONE
                    binding.tvEmpty.text = getString(R.string.empty)
                    binding.btnRetry.visibility = View.GONE
                }
                .onFailure { e ->
                    binding.layoutEmpty.visibility = View.VISIBLE
                    val detail = e.message?.takeIf { it.isNotBlank() } ?: e::class.simpleName.orEmpty()
                    binding.tvEmpty.text = getString(R.string.error_network_detail, detail)
                    binding.btnRetry.visibility = View.VISIBLE
                }
            binding.refresh.isRefreshing = false
            binding.progress.visibility = View.GONE
            loading = false
        }
    }

    private fun loadMore() {
        if (loading || page >= lastPage || query.isEmpty()) return
        loading = true
        val next = page + 1
        viewLifecycleOwner.lifecycleScope.launch {
            runCatching { Repository.search(query, next, "") }
                .onSuccess { result ->
                    page = next
                    lastPage = result.page.last
                    all.addAll(result.items.filter { n -> all.none { it.id == n.id } })
                    adapter.submitList(all.toList())
                }
            loading = false
        }
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}
