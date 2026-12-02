package com.rule34.video.ui.adapter

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import coil.load
import com.rule34.video.R
import com.rule34.video.data.Settings
import com.rule34.video.data.model.VideoCard
import com.rule34.video.databinding.ItemVideoSmallBinding

/** 横向小卡片（首页/相关视频用）。 */
class SmallVideoAdapter(
    private val onClick: (VideoCard) -> Unit,
) : ListAdapter<VideoCard, SmallVideoAdapter.VH>(DIFF) {

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): VH {
        val b = ItemVideoSmallBinding.inflate(LayoutInflater.from(parent.context), parent, false)
        return VH(b)
    }

    override fun onBindViewHolder(holder: VH, position: Int) = holder.bind(getItem(position))

    inner class VH(private val b: ItemVideoSmallBinding) : RecyclerView.ViewHolder(b.root) {
        fun bind(item: VideoCard) {
            b.tvTitle.text = item.title
            b.tvDuration.text = item.duration
            b.tvDuration.visibility = if (item.duration.isEmpty()) View.GONE else View.VISIBLE
            b.ivCover.load(Settings.absolute(item.cover)) {
                crossfade(true)
                placeholder(R.drawable.bg_card)
                error(R.drawable.ic_broken_image)
            }
            b.root.setOnClickListener { onClick(item) }
        }
    }

    companion object {
        private val DIFF = object : DiffUtil.ItemCallback<VideoCard>() {
            override fun areItemsTheSame(a: VideoCard, b: VideoCard) = a.id == b.id
            override fun areContentsTheSame(a: VideoCard, b: VideoCard) = a == b
        }
    }
}
