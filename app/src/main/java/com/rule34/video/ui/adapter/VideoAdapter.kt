package com.rule34.video.ui.adapter

import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import coil.load
import com.rule34.video.R
import com.rule34.video.data.Settings
import com.rule34.video.data.model.VideoCard
import com.rule34.video.databinding.ItemVideoBinding

/** 竖向视频列表适配器。 */
class VideoAdapter(
    private val onClick: (VideoCard) -> Unit,
    private val onLongClick: ((VideoCard) -> Unit)? = null,
) : ListAdapter<VideoCard, VideoAdapter.VH>(DIFF) {

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): VH {
        val binding = ItemVideoBinding.inflate(LayoutInflater.from(parent.context), parent, false)
        return VH(binding)
    }

    override fun onBindViewHolder(holder: VH, position: Int) = holder.bind(getItem(position))

    inner class VH(private val b: ItemVideoBinding) : RecyclerView.ViewHolder(b.root) {
        fun bind(item: VideoCard) {
            b.tvTitle.text = item.title
            b.tvDuration.text = item.duration
            b.tvViews.text = item.views.ifEmpty { "-" }
            b.tvRating.text = item.rating.ifEmpty { "-" }
            b.tvAdded.text = item.added
            b.ivHd.visibility = if (item.isHd) android.view.View.VISIBLE else android.view.View.GONE
            b.ivCover.load(Settings.absolute(item.cover)) {
                crossfade(true)
                placeholder(R.drawable.bg_card)
                error(R.drawable.ic_broken_image)
            }
            b.root.setOnClickListener { onClick(item) }
            b.root.setOnLongClickListener {
                onLongClick?.invoke(item)
                onLongClick != null
            }
        }
    }

    companion object {
        private val DIFF = object : DiffUtil.ItemCallback<VideoCard>() {
            override fun areItemsTheSame(a: VideoCard, b: VideoCard) = a.id == b.id
            override fun areContentsTheSame(a: VideoCard, b: VideoCard) = a == b
        }
    }
}
