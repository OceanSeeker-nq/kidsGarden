package com.xiaoya.growth.activitycomponents

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.rememberScrollState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.Dp

/**
 * 活动页「选项横排」容器（测验、听音选图共用）。
 *
 * 尺寸按可用宽高自动算：最多同时露出 4 个，能放下就整体居中；选项多或屏幕窄就横向滚动，
 * 不会把卡片挤成一条缝。卡宽上限 = 可用高度 × [maxCardWidthRatio]
 * —— 测验卡允许比高度略宽（1.2），听音选图用正方形（1.0）。
 *
 * [item] 拿到的是算好的卡宽，卡片自己决定用 `width` 还是 `size`。
 */
@Composable
fun OptionStrip(
    count: Int,
    gap: Dp,
    maxCardWidthRatio: Float,
    modifier: Modifier = Modifier,
    item: @Composable (index: Int, cardWidth: Dp) -> Unit,
) {
    BoxWithConstraints(modifier) {
        val n = count.coerceAtLeast(1)
        val visible = n.coerceAtMost(4)
        val byWidth = (maxWidth - gap * (visible - 1)) / visible
        val cardW = minOf(byWidth, maxHeight * maxCardWidthRatio)
        val fits = cardW * n + gap * (n - 1) <= maxWidth
        Row(
            Modifier.fillMaxSize().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(
                gap,
                if (fits) Alignment.CenterHorizontally else Alignment.Start,
            ),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            repeat(n) { i -> item(i, cardW) }
        }
    }
}
