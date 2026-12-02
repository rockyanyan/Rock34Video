package com.rule34.video.ui.common

import android.content.Context
import android.content.res.ColorStateList
import androidx.core.content.ContextCompat
import com.google.android.material.chip.Chip
import com.rule34.video.R

/**
 * 代码里 new 出来的 Chip 不会走 XML style，默认套用浅色主题配色，
 * 在暗色背景上文字几乎看不见。所有动态创建的 Chip 都要过一遍这里。
 */
object ChipStyle {

    fun apply(context: Context, chip: Chip) {
        chip.setTextColor(
            ContextCompat.getColorStateList(context, R.color.chip_text)
                ?: ColorStateList.valueOf(ContextCompat.getColor(context, R.color.text_secondary))
        )
        chip.chipBackgroundColor = ColorStateList(
            arrayOf(intArrayOf(android.R.attr.state_checked), intArrayOf()),
            intArrayOf(
                ContextCompat.getColor(context, R.color.brand),
                ContextCompat.getColor(context, R.color.card),
            )
        )
        chip.chipStrokeColor = ColorStateList.valueOf(ContextCompat.getColor(context, R.color.divider))
        chip.chipStrokeWidth = context.resources.displayMetrics.density
        chip.isChipIconVisible = false
        chip.setTextSize(android.util.TypedValue.COMPLEX_UNIT_SP, 12f)
    }

    fun simple(context: Context, text: String, onClick: () -> Unit): Chip =
        Chip(context).apply {
            this.text = text
            isCheckable = false
            isClickable = true
            setOnClickListener { onClick() }
            apply(context, this)
        }
}
