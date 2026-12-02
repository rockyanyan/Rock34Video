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
import com.rule34.video.data.model.ModelItem
import com.rule34.video.databinding.ItemModelRowBinding

/** 作者列表适配器（列表行）。 */
class ModelAdapter(
    private val onClick: (ModelItem) -> Unit,
) : ListAdapter<ModelItem, ModelAdapter.VH>(DIFF) {

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): VH {
        val b = ItemModelRowBinding.inflate(LayoutInflater.from(parent.context), parent, false)
        return VH(b)
    }

    override fun onBindViewHolder(holder: VH, position: Int) = holder.bind(getItem(position))

    inner class VH(private val b: ItemModelRowBinding) : RecyclerView.ViewHolder(b.root) {
        fun bind(item: ModelItem) {
            b.tvName.text = item.name
            b.tvCount.text = item.count
            b.tvCount.visibility = if (item.count.isEmpty()) View.GONE else View.VISIBLE
            b.ivCover.load(Settings.absolute(item.avatar)) {
                crossfade(true)
                placeholder(R.drawable.bg_circle)
                error(R.drawable.ic_person)
            }
            b.root.setOnClickListener { onClick(item) }
        }
    }

    companion object {
        private val DIFF = object : DiffUtil.ItemCallback<ModelItem>() {
            override fun areItemsTheSame(a: ModelItem, b: ModelItem) = a.url == b.url
            override fun areContentsTheSame(a: ModelItem, b: ModelItem) = a == b
        }
    }
}
