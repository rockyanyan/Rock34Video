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
import com.rule34.video.databinding.ItemRoundBinding

/** 圆形头像条目，用于分类 / 作者横滑。 */
data class RoundItem(
    val name: String,
    val url: String,
    val image: String,
    val count: String = "",
)

class RoundAdapter(
    private val onClick: (RoundItem) -> Unit,
) : ListAdapter<RoundItem, RoundAdapter.VH>(DIFF) {

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): VH {
        val b = ItemRoundBinding.inflate(LayoutInflater.from(parent.context), parent, false)
        return VH(b)
    }

    override fun onBindViewHolder(holder: VH, position: Int) = holder.bind(getItem(position))

    inner class VH(private val b: ItemRoundBinding) : RecyclerView.ViewHolder(b.root) {
        fun bind(item: RoundItem) {
            b.tvName.text = item.name
            b.tvCount.text = item.count
            b.tvCount.visibility = if (item.count.isEmpty()) View.GONE else View.VISIBLE
            b.ivCover.load(Settings.absolute(item.image)) {
                crossfade(true)
                placeholder(R.drawable.bg_circle)
                error(R.drawable.ic_person)
            }
            b.root.setOnClickListener { onClick(item) }
        }
    }

    companion object {
        private val DIFF = object : DiffUtil.ItemCallback<RoundItem>() {
            override fun areItemsTheSame(a: RoundItem, b: RoundItem) = a.url == b.url
            override fun areContentsTheSame(a: RoundItem, b: RoundItem) = a == b
        }
    }
}
