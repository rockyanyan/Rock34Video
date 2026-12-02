package com.rule34.video.ui.tag

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.view.inputmethod.EditorInfo
import androidx.fragment.app.Fragment
import androidx.lifecycle.lifecycleScope
import com.google.android.material.chip.Chip
import com.rule34.video.R
import com.rule34.video.data.Repository
import com.rule34.video.databinding.FragmentTagBinding
import com.rule34.video.ui.common.VideoListActivity
import com.rule34.video.ui.common.VideoListFragment
import kotlinx.coroutines.launch

/**
 * 标签页。
 *
 * 站点 `/tags/` 的完整列表由前端脚本异步拉取（/tag_wiki.php 目前返回 404），
 * 因此这里展示站内实际可用的热门标签（Trending searches），并支持直接按关键词搜索。
 */
class TagFragment : Fragment() {

    private var _binding: FragmentTagBinding? = null
    private val binding get() = _binding!!

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?,
    ): View {
        _binding = FragmentTagBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        binding.btnSearch.setOnClickListener { search() }
        binding.etSearch.setOnEditorActionListener { _, actionId, _ ->
            if (actionId == EditorInfo.IME_ACTION_SEARCH) {
                search()
                true
            } else {
                false
            }
        }
        loadTags()
    }

    private fun search() {
        val q = binding.etSearch.text.toString().trim()
        if (q.isEmpty()) return
        startActivity(
            VideoListActivity.intent(
                requireContext(), getString(R.string.search_results_for, q),
                VideoListFragment.KIND_SEARCH, q, sortable = true,
            )
        )
    }

    private fun loadTags() {
        binding.progress.visibility = View.VISIBLE
        viewLifecycleOwner.lifecycleScope.launch {
            runCatching { Repository.trendingTags() }
                .onSuccess { tags -> bindTags(tags.map { it.name to it.url }) }
                .onFailure {
                    binding.tvHint.text = getString(R.string.error_network)
                }
            binding.progress.visibility = View.GONE
        }
    }

    private fun bindTags(tags: List<Pair<String, String>>) {
        binding.chipTags.removeAllViews()
        tags.distinctBy { it.second }.forEach { (name, url) ->
            val chip = Chip(requireContext()).apply {
                text = name
                isCheckable = false
                setOnClickListener {
                    startActivity(
                        VideoListActivity.intent(
                            requireContext(), name, VideoListFragment.KIND_TAG, url
                        )
                    )
                }
            }
            binding.chipTags.addView(chip)
        }
        if (tags.isEmpty()) binding.tvHint.text = getString(R.string.empty)
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}
