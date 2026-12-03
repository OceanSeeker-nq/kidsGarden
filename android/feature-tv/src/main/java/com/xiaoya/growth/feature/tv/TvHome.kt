package com.xiaoya.growth.feature.tv

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import java.io.File

private val Ink = Color(0xFF0F2419)
private val Card = Color(0xFF173D2A)
private val Mint = Color(0xFFB9F6CA)
private val Sprout = Color(0xFF7CB342)

/**
 * TV 儿童端首页（leanback 深色），按设计稿实现，**单屏无纵向滚动**：
 * 顶部品牌 + 导航 + 孩子；标题行 今日学习 + 完成进度；
 * 中部固定卡位横排（插画卡，遥控器左右移动、焦点放大发光）；底部操作提示条。
 * 卡位与配色由平台固定，卡面内容全部来自资源包。
 */
@Composable
fun TvHome(
    tasks: List<TvTask>,
    onTaskClick: (TvTask) -> Unit,
    onParentEntry: () -> Unit,
    allDone: Boolean = false,
    tomorrowCount: Int = 0,
    childName: String = "小朋友",
) {
    val done = tasks.count { it.status == "COMPLETED" }
    val total = tasks.size
    val groups = remember(tasks) {
        TvStyles.order.mapNotNull { type ->
            val items = tasks.filter { (it.activityType ?: "vocabulary_card") == type }
            if (items.isEmpty()) null
            else TvStyles.of(type).copy(tasks = items, coverPath = items.firstNotNullOfOrNull { it.coverPath })
        }
    }

    BoxWithConstraints(Modifier.fillMaxSize().background(Ink)) {
        val s = (maxHeight.value / 540f).coerceIn(0.7f, 1.5f)
        val pad = (48 * s).dp
        val gap = (22 * s).dp

        Column(Modifier.fillMaxSize().padding(horizontal = pad, vertical = (26 * s).dp)) {
            // 顶部：品牌 + 导航 + 孩子
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text("🌱", fontSize = (30 * s).sp)
                Spacer(Modifier.width((8 * s).dp))
                Text("小芽成长", fontSize = (26 * s).sp, fontWeight = FontWeight.Bold, color = Mint)
                Spacer(Modifier.width((40 * s).dp))
                Text("Today", fontSize = (22 * s).sp, fontWeight = FontWeight.Bold, color = Color.White)
                Spacer(Modifier.width((24 * s).dp))
                Text("发现", fontSize = (20 * s).sp, color = Color(0xFF7E9C8B))
                Spacer(Modifier.weight(1f))
                Text(childName, fontSize = (20 * s).sp, fontWeight = FontWeight.Bold, color = Color(0xFFE8F5E9))
                Spacer(Modifier.width((10 * s).dp))
                Surface(shape = CircleShape, color = Card, modifier = Modifier.size((40 * s).dp)) {
                    Box(contentAlignment = Alignment.Center) { Text("🌱", fontSize = (20 * s).sp) }
                }
            }

            Spacer(Modifier.height((14 * s).dp))

            // 标题行
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text("今日学习", fontSize = (44 * s).sp, fontWeight = FontWeight.Black, color = Color.White)
                Spacer(Modifier.weight(1f))
                Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy((6 * s).dp)) {
                    Text(
                        when {
                            total == 0 -> "今天还没有任务"
                            allDone && tomorrowCount > 0 -> "🎉 全部完成 · 明天还有 $tomorrowCount 个"
                            allDone -> "🎉 今天的任务都完成啦"
                            else -> "已完成 $done/$total"
                        },
                        fontSize = (20 * s).sp,
                        fontWeight = FontWeight.Bold,
                        color = if (allDone) Mint else Color(0xFFE8F5E9),
                    )
                    LinearProgressIndicator(
                        progress = { if (total > 0) done.toFloat() / total else 0f },
                        modifier = Modifier.width((260 * s).dp).height((8 * s).dp).clip(RoundedCornerShape(4.dp)),
                        color = Sprout,
                        trackColor = Color(0xFF2A5B44),
                    )
                }
            }

            Spacer(Modifier.height((16 * s).dp))

            // 卡位横排
            Box(Modifier.fillMaxWidth().weight(1f)) {
                if (groups.isEmpty()) {
                    Surface(shape = RoundedCornerShape(24.dp), color = Card, modifier = Modifier.fillMaxWidth()) {
                        Text(
                            "还没有学习内容，请家长进入家长模式导入资源包。",
                            fontSize = (20 * s).sp, color = Color(0xFF9CBBA9), modifier = Modifier.padding((28 * s).dp),
                        )
                    }
                } else {
                    BoxWithConstraints(Modifier.fillMaxSize()) {
                        val visible = groups.size.coerceAtMost(4)
                        val byWidth = (maxWidth - gap * (visible - 1)) / visible
                        val byHeight = maxHeight * 0.95f
                        val cardWidth = if (byWidth < byHeight) byWidth else byHeight
                        LazyRow(
                            Modifier.fillMaxSize(),
                            horizontalArrangement = Arrangement.spacedBy(gap),
                        ) {
                            items(groups, key = { it.type }) { g ->
                                TvGroupCard(
                                    group = g,
                                    s = s,
                                    modifier = Modifier.width(cardWidth).fillMaxHeight(),
                                    onClick = { (g.next ?: g.tasks.firstOrNull())?.let(onTaskClick) },
                                )
                            }
                        }
                    }
                }
            }

            Spacer(Modifier.height((14 * s).dp))

            // 底部操作提示
            Surface(shape = RoundedCornerShape(24.dp), color = Color(0xFF14301F)) {
                Row(
                    Modifier.padding(horizontal = (24 * s).dp, vertical = (10 * s).dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy((18 * s).dp),
                ) {
                    Text("← →  选择", fontSize = (16 * s).sp, color = Color(0xFFCFE8D8))
                    Text("◎  OK 进入", fontSize = (16 * s).sp, color = Color(0xFFCFE8D8))
                    Button(
                        onClick = onParentEntry,
                        shape = RoundedCornerShape(16.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = Sprout, contentColor = Color.White),
                    ) { Text("家长模式", fontSize = (16 * s).sp) }
                }
            }
        }
    }
}

@Composable
private fun TvGroupCard(group: TvGroup, s: Float, modifier: Modifier = Modifier, onClick: () -> Unit) {
    var focused by remember { mutableStateOf(false) }
    val scale by animateFloatAsState(if (focused) 1.05f else 1f, label = "focusScale")

    Surface(
        onClick = { if (!group.locked) onClick() },
        shape = RoundedCornerShape((22 * s).dp),
        color = Card,
        modifier = modifier
            .graphicsLayer { scaleX = scale; scaleY = scale }
            .onFocusChanged { focused = it.isFocused }
            .border(
                width = if (focused) (4 * s).dp else 1.dp,
                color = if (focused) Mint else Color(0xFF2A5B44),
                shape = RoundedCornerShape((22 * s).dp),
            ),
    ) {
        Box(Modifier.fillMaxSize()) {
            val cover = group.coverPath
            if (cover != null) {
                AsyncImage(
                    model = File(cover),
                    contentDescription = group.label,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                )
            } else {
                Box(Modifier.fillMaxSize().background(Card), contentAlignment = Alignment.Center) {
                    Text(group.emoji, fontSize = (60 * s).sp)
                }
            }

            // 底部渐变 + 文案
            Box(
                Modifier.fillMaxWidth().fillMaxHeight(0.5f).align(Alignment.BottomCenter)
                    .background(Brush.verticalGradient(listOf(Color.Transparent, Color(0xCC0B1F14))))
            )
            Column(
                Modifier.align(Alignment.BottomStart).padding((18 * s).dp),
                verticalArrangement = Arrangement.spacedBy((4 * s).dp),
            ) {
                Text(
                    group.label,
                    fontSize = (24 * s).sp,
                    fontWeight = FontWeight.Bold,
                    color = if (group.locked) Color(0xFF9CBBA9) else Color.White,
                    maxLines = 1,
                )
                Text(
                    if (group.locked) "🔒 先完成前面的任务" else group.desc,
                    fontSize = (14 * s).sp,
                    color = Color(0xFFCFE8D8),
                    maxLines = 1,
                )
            }

            // 左上角状态胶囊
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = if (group.allDone) Color(0xFF66BB6A) else Color(0xF2FFFFFF),
                modifier = Modifier.align(Alignment.TopStart).padding((14 * s).dp),
            ) {
                Text(
                    if (group.allDone) "✓" else "${group.total} 个任务",
                    fontSize = (14 * s).sp,
                    fontWeight = FontWeight.Bold,
                    color = if (group.allDone) Color.White else Color(0xFF33691E),
                    modifier = Modifier.padding(horizontal = (12 * s).dp, vertical = (5 * s).dp),
                )
            }

            // 右下角播放钮
            Surface(
                shape = CircleShape,
                color = if (focused) Mint else Color(0xB3000000),
                modifier = Modifier.align(Alignment.BottomEnd).padding((16 * s).dp).size((38 * s).dp),
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Text(
                        if (group.locked) "🔒" else "▶",
                        fontSize = (16 * s).sp,
                        color = if (focused) Color(0xFF0F2419) else Color.White,
                    )
                }
            }
        }
    }
}

/** TV 家长门：复用统一的大写数字乘法门（遥控器可聚焦按键操作）。 */
@Composable
fun TvParentGate(onPass: () -> Unit, onCancel: () -> Unit) {
    com.xiaoya.growth.feature.parent.ParentGate(onPass = onPass, onCancel = onCancel)
}

/** TV 家长模式占位（实际使用 TvParentHome）。 */
@Composable
fun TvParentPlaceholder(onExit: () -> Unit) {
    Box(Modifier.fillMaxSize().background(Ink), contentAlignment = Alignment.Center) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(20.dp),
        ) {
            Text("家长模式", fontSize = 36.sp, fontWeight = FontWeight.Bold, color = Mint)
            Button(
                onClick = onExit,
                shape = RoundedCornerShape(18.dp),
                colors = ButtonDefaults.buttonColors(containerColor = Sprout, contentColor = Color.White),
            ) { Text("退出家长模式", fontSize = 20.sp) }
        }
    }
}