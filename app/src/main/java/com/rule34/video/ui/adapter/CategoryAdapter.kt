package com.rule34.video.ui.adapter

import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import coil.load
import com.rule34.video.R
import com.rule34.video.data.Settings
import com.rule34.video.data.model.CategoryItem
import com.rule34.video.databinding.ItemCategoryGridBinding

/** 分类网格适配器。 */
class CategoryAdapter(
    private val onClick: (CategoryItem) -> Unit,
) : ListAdapter<CategoryItem, CategoryAdapter.VH>(DIFF) {

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): VH {
        val b = ItemCategoryGridBinding.inflate(LayoutInflater.from(parent.context), parent, false)
        return VH(b)
    }

    override fun onBindViewHolder(holder: VH, position: Int) = holder.bind(getItem(position))

    inner class VH(private val b: ItemCategoryGridBinding) : RecyclerView.ViewHolder(b.root) {
        fun bind(item: CategoryItem) {
            b.tvName.text = item.name
            b.ivCover.load(Settings.absolute(item.cover)) {
                crossfade(true)
                placeholder(R.drawable.bg_card)
                error(R.drawable.ic_grid)
            }
            b.root.setOnClickListener { onClick(item) }
        }
    }

    companion object {
        private val DIFF = object : DiffUtil.ItemCallback<CategoryItem>() {
            override fun areItemsTheSame(a: CategoryItem, b: CategoryItem) = a.url == b.url
            override fun areContentsTheSame(a: CategoryItem, b: CategoryItem) = a == b
        }
    }
}
