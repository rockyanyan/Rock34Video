package com.rule34.video.ui.category

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.fragment.app.Fragment
import androidx.lifecycle.lifecycleScope
import androidx.recyclerview.widget.GridLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.rule34.video.R
import com.rule34.video.data.Repository
import com.rule34.video.data.model.CategoryItem
import com.rule34.video.databinding.FragmentGridListBinding
import com.rule34.video.ui.adapter.CategoryAdapter
import com.rule34.video.ui.common.VideoListActivity
import com.rule34.video.ui.common.VideoListFragment
import kotlinx.coroutines.launch

/** 分类列表页（网格）。 */
class CategoryListFragment : Fragment() {

    private var _binding: FragmentGridListBinding? = null
    private val binding get() = _binding!!

    private lateinit var adapter: CategoryAdapter
    private var page = 1
    private var lastPage = 1
    private var loading = false
    private val all = mutableListOf<CategoryItem>()

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?,
    ): View {
        _binding = FragmentGridListBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        adapter = CategoryAdapter { item ->
            startActivity(
                VideoListActivity.intent(
                    requireContext(), item.name, VideoListFragment.KIND_CATEGORY, item.url
                )
            )
        }
        binding.rvList.layoutManager = GridLayoutManager(requireContext(), 3)
        binding.rvList.adapter = adapter
        binding.rvList.addOnScrollListener(object : RecyclerView.OnScrollListener() {
            override fun onScrolled(rv: RecyclerView, dx: Int, dy: Int) {
                if (dy <= 0 || loading) return
                val lm = rv.layoutManager as? GridLayoutManager ?: return
                if (lm.findLastVisibleItemPosition() >= adapter.itemCount - 6) loadMore()
            }
        })
        binding.refresh.setOnRefreshListener { load(1) }
        load(1)
    }

    private fun load(p: Int) {
        if (loading) return
        loading = true
        if (p == 1) binding.progress.visibility = View.VISIBLE
        viewLifecycleOwner.lifecycleScope.launch {
            runCatching { Repository.categories(p) }
                .onSuccess { result ->
                    if (p == 1) all.clear()
                    all.addAll(result.items)
                    adapter.submitList(all.toList())
                    page = p
                    lastPage = result.page.last
                    binding.layoutEmpty.visibility =
                        if (all.isEmpty()) View.VISIBLE else View.GONE
                }
                .onFailure {
                    binding.layoutEmpty.visibility = View.VISIBLE
                    binding.tvEmpty.text = getString(R.string.error_network)
                }
            binding.refresh.isRefreshing = false
            binding.progress.visibility = View.GONE
            loading = false
        }
    }

    private fun loadMore() {
        if (page >= lastPage) return
        load(page + 1)
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}
