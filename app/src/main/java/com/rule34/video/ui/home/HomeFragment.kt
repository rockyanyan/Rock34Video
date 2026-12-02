package com.rule34.video.ui.home

import android.content.Intent
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.fragment.app.Fragment
import androidx.lifecycle.lifecycleScope
import androidx.recyclerview.widget.LinearLayoutManager
import com.google.android.material.chip.Chip
import com.rule34.video.R
import com.rule34.video.data.Repository
import com.rule34.video.data.model.HomeData
import com.rule34.video.databinding.FragmentHomeBinding
import com.rule34.video.ui.adapter.RoundAdapter
import com.rule34.video.ui.adapter.RoundItem
import com.rule34.video.ui.adapter.VideoAdapter
import com.rule34.video.ui.common.VideoListActivity
import com.rule34.video.ui.common.VideoListFragment
import com.rule34.video.ui.video.VideoDetailActivity
import kotlinx.coroutines.launch

/**
 * 首页：热门标签 + Top 分类 + Top 作者 + 最新视频（对齐 Han1meViewer 首页信息层级）。
 */
class HomeFragment : Fragment() {

    private var _binding: FragmentHomeBinding? = null
    private val binding get() = _binding!!

    private lateinit var categoryAdapter: RoundAdapter
    private lateinit var modelAdapter: RoundAdapter
    private lateinit var videoAdapter: VideoAdapter
    private var data: HomeData? = null

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?,
    ): View {
        _binding = FragmentHomeBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        categoryAdapter = RoundAdapter { item ->
            startActivity(
                VideoListActivity.intent(
                    requireContext(), item.name, VideoListFragment.KIND_CATEGORY, item.url
                )
            )
        }
        modelAdapter = RoundAdapter { item ->
            startActivity(
                VideoListActivity.intent(
                    requireContext(), item.name, VideoListFragment.KIND_MODEL, item.url
                )
            )
        }
        videoAdapter = VideoAdapter(onClick = { card ->
            startActivity(VideoDetailActivity.intent(requireContext(), card.url))
        })

        binding.rvCategories.layoutManager =
            LinearLayoutManager(requireContext(), LinearLayoutManager.HORIZONTAL, false)
        binding.rvCategories.adapter = categoryAdapter
        binding.rvModels.layoutManager =
            LinearLayoutManager(requireContext(), LinearLayoutManager.HORIZONTAL, false)
        binding.rvModels.adapter = modelAdapter
        binding.rvVideos.layoutManager = LinearLayoutManager(requireContext())
        binding.rvVideos.adapter = videoAdapter
        binding.rvVideos.isNestedScrollingEnabled = false

        binding.btnMore.setOnClickListener {
            startActivity(
                VideoListActivity.intent(
                    requireContext(), getString(R.string.nav_latest), "latest", ""
                )
            )
        }
        binding.refresh.setOnRefreshListener { load() }

        load()
    }

    private fun load() {
        viewLifecycleOwner.lifecycleScope.launch {
            runCatching { Repository.home() }
                .onSuccess { home ->
                    data = home
                    bind(home)
                    binding.tvEmpty.visibility = View.GONE
                }
                .onFailure {
                    binding.tvEmpty.visibility = View.VISIBLE
                    binding.tvEmpty.text = getString(R.string.error_network)
                }
            binding.refresh.isRefreshing = false
            binding.progress.visibility = View.GONE
        }
    }

    private fun bind(home: HomeData) {
        binding.chipTrending.removeAllViews()
        home.trending.take(12).forEach { tag ->
            val chip = Chip(requireContext()).apply {
                text = tag.name
                isCheckable = false
                setOnClickListener {
                    startActivity(
                        VideoListActivity.intent(
                            requireContext(), tag.name, VideoListFragment.KIND_TAG, tag.url
                        )
                    )
                }
            }
            binding.chipTrending.addView(chip)
        }

        categoryAdapter.submitList(home.categories.map {
            RoundItem(name = it.name, url = it.url, image = it.cover)
        })
        modelAdapter.submitList(home.models.map {
            RoundItem(name = it.name, url = it.url, image = it.avatar, count = it.count)
        })
        videoAdapter.submitList(home.newest)
        binding.tvTotal.text = getString(R.string.total_videos, home.totalVideos)
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}
