package com.rule34.video.ui.videolist

import android.content.Context
import android.widget.LinearLayout
import com.google.android.material.chip.Chip
import com.rule34.video.R
import com.rule34.video.data.SortBy
import com.rule34.video.ui.common.ChipStyle

/** 排序 Chip 组构建工具。 */
object SortChips {

    fun label(context: Context, value: String): String = context.getString(
        when (value) {
            SortBy.VIEWED -> R.string.sort_video_viewed
            SortBy.RATING -> R.string.sort_rating
            SortBy.DURATION -> R.string.sort_duration
            SortBy.RANDOM -> R.string.sort_pseudo_rand
            else -> R.string.sort_post_date
        }
    )

    fun bind(container: LinearLayout, onSort: (String) -> Unit) {
        container.removeAllViews()
        val ctx = container.context
        SortBy.all.forEachIndexed { index, sort ->
            val chip = Chip(ctx).apply {
                text = label(ctx, sort)
                isCheckable = true
                isChecked = index == 0
                setOnClickListener { onSort(sort) }
            }
            ChipStyle.apply(ctx, chip)
            container.addView(chip)
        }
    }
}
