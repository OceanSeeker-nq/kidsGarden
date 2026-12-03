package com.xiaoya.growth.activitycomponents

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/** 活动页公共外壳：顶部返回 + 题号 + 段状进度 + 暂停；底部星星评价。平台固定，内容不可改。 */
object ActivityChrome {
    val Cream = Color(0xFFFFFBF0)
    val Sprout = Color(0xFF8BC34A)
    val DeepGreen = Color(0xFF33691E)
    val Brown = Color(0xFF4E342E)
    val Track = Color(0xFFEDE3CD)

    /** 按可用高度换算的缩放系数：手机横屏 / 平板 / 大屏共用同一套比例。 */
    fun scaleOf(heightDp: Float): Float = (heightDp / 460f).coerceIn(0.6f, 1.35f)
}

@Composable
fun ActivityTopBar(
    index: Int,
    total: Int,
    onExit: () -> Unit,
    onPause: (() -> Unit)? = null,
    s: Float = 1f,
) {
    Row(
        Modifier.fillMaxWidth().padding(vertical = (6 * s).dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Surface(
            onClick = onExit,
            shape = CircleShape,
            color = Color.White,
            shadowElevation = 3.dp,
            modifier = Modifier.size((46 * s).dp),
        ) {
            Box(contentAlignment = Alignment.Center) {
                Text("←", fontSize = (21 * s).sp, color = ActivityChrome.Brown, fontWeight = FontWeight.Bold)
            }
        }

        Spacer(Modifier.width((16 * s).dp))

        Column(
            Modifier.weight(1f),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy((6 * s).dp),
        ) {
            Text(
                "第 ${index + 1} 题 / 共 $total 题",
                fontSize = (19 * s).sp,
                fontWeight = FontWeight.Bold,
                color = ActivityChrome.Brown,
            )
            Row(
                Modifier.fillMaxWidth(0.7f),
                horizontalArrangement = Arrangement.spacedBy((6 * s).dp),
            ) {
                repeat(total.coerceAtLeast(1).coerceAtMost(12)) { i ->
                    Box(
                        Modifier.weight(1f).height((7 * s).dp).clip(RoundedCornerShape(4.dp))
                            .background(if (i <= index) ActivityChrome.Sprout else ActivityChrome.Track)
                    )
                }
            }
        }

        Spacer(Modifier.width((16 * s).dp))

        if (onPause != null) {
            Surface(
                onClick = onPause,
                shape = CircleShape,
                color = Color.White,
                shadowElevation = 3.dp,
                modifier = Modifier.size((46 * s).dp),
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Text("❚❚", fontSize = (15 * s).sp, color = ActivityChrome.Brown, fontWeight = FontWeight.Bold)
                }
            }
        } else {
            Box(Modifier.size((46 * s).dp))
        }
    }
}

/** 底部五颗星：按当前正确率点亮，给孩子即时反馈。 */
@Composable
fun StarRow(stars: Int, modifier: Modifier = Modifier, s: Float = 1f) {
    Row(modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center) {
        repeat(5) { i ->
            Text(
                if (i < stars) "⭐" else "☆",
                fontSize = (24 * s).sp,
                color = if (i < stars) Color(0xFFFFC107) else Color(0xFFD7CBB5),
            )
        }
    }
}