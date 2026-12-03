package com.xiaoya.growth.feature.tv

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

private val Ink = Color(0xFF0F2419)
private val Card = Color(0xFF173D2A)
private val Mint = Color(0xFFB9F6CA)
private val Sprout = Color(0xFF7CB342)

/**
 * TV 儿童端首页（leanback 深色）。遥控器 D-pad 在任务卡片间横向移动，
 * 焦点卡片放大 + 薄荷绿描边发光。Today 块由任务数据驱动，不绑定任何内容类型。
 */
@Composable
fun TvHome(
    tasks: List<TvTask>,
    onTaskClick: (TvTask) -> Unit,
    onParentEntry: () -> Unit,
    allDone: Boolean = false,
    tomorrowCount: Int = 0,
) {
    Box(Modifier.fillMaxSize().background(Ink)) {
        Column(
            Modifier.fillMaxSize().padding(horizontal = 56.dp, vertical = 40.dp),
            verticalArrangement = Arrangement.spacedBy(28.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                Text("🌱", fontSize = 40.sp)
                Column {
                    Text("小芽成长", fontSize = 34.sp, fontWeight = FontWeight.Bold, color = Mint)
                    Text("用遥控器选择今天的学习任务", fontSize = 18.sp, color = Color(0xFF7E9C8B))
                }
            }

            Text("今日任务", fontSize = 26.sp, fontWeight = FontWeight.Bold, color = Color(0xFFE8F5E9))

            if (allDone) {
                Surface(shape = RoundedCornerShape(20.dp), color = Card, modifier = Modifier.fillMaxWidth()) {
                    Text(
                        if (tomorrowCount > 0) "🎉 今天的任务都完成啦，明天还有 $tomorrowCount 个新任务"
                        else "🎉 今天的任务都完成啦",
                        fontSize = 20.sp, color = Mint, modifier = Modifier.padding(horizontal = 28.dp, vertical = 18.dp),
                    )
                }
            }

            if (tasks.isEmpty()) {
                Surface(shape = RoundedCornerShape(24.dp), color = Card, modifier = Modifier.fillMaxWidth()) {
                    Text(
                        "还没有学习内容，请家长在家长模式导入资源包。",
                        fontSize = 22.sp, color = Color(0xFF9CBBA9),
                        modifier = Modifier.padding(32.dp),
                    )
                }
            } else {
                Row(
                    Modifier.fillMaxWidth().fillMaxHeight(0.62f),
                    horizontalArrangement = Arrangement.spacedBy(24.dp),
                ) {
                    tasks.take(5).forEach { t ->
                        TvTaskCard(t, Modifier.weight(1f)) { onTaskClick(t) }
                    }
                }
            }

            Button(
                onClick = onParentEntry,
                shape = RoundedCornerShape(18.dp),
                colors = ButtonDefaults.buttonColors(containerColor = Sprout, contentColor = Color.White),
            ) { Text("家长入口", fontSize = 20.sp) }
        }
    }
}

@Composable
private fun TvTaskCard(task: TvTask, modifier: Modifier = Modifier, onClick: () -> Unit) {
    var focused by remember { mutableStateOf(false) }
    val scale by animateFloatAsState(if (focused) 1.06f else 1f, label = "focusScale")

    Surface(
        onClick = { if (!task.locked) onClick() },
        shape = RoundedCornerShape(24.dp),
        color = if (focused) Color(0xFF1F4E37) else Card,
        modifier = modifier
            .fillMaxHeight()
            .graphicsLayer { scaleX = scale; scaleY = scale }
            .onFocusChanged { focused = it.isFocused }
            .border(
                width = if (focused) 4.dp else 1.dp,
                color = if (focused) Mint else Color(0xFF2A5B44),
                shape = RoundedCornerShape(24.dp),
            ),
    ) {
        Column(
            Modifier.fillMaxSize().padding(28.dp),
            verticalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                task.title,
                fontSize = 26.sp,
                fontWeight = FontWeight.Bold,
                color = if (task.locked) Color(0xFF7E9C8B) else Color(0xFFF1F8E9),
            )
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    if (task.locked) "🔒 先完成前面的任务" else progressLabel(task),
                    fontSize = 18.sp,
                    color = Color(0xFF9CBBA9),
                )
                Text(
                    when {
                        task.locked -> "🔒"
                        focused -> "按 OK 开始 ▶"
                        else -> "▶"
                    },
                    fontSize = 20.sp,
                    color = if (focused && !task.locked) Mint else Sprout,
                )
            }
        }
    }
}

private fun statusLabel(status: String): String = when (status) {
    "COMPLETED" -> "已完成"
    "AVAILABLE" -> "待学习"
    "IN_PROGRESS" -> "学习中"
    else -> status
}

private fun progressLabel(t: TvTask): String =
    if (t.totalRequiredCount > 0) "${statusLabel(t.status)} · ${t.completedRequiredCount}/${t.totalRequiredCount}"
    else statusLabel(t.status)

/** TV 家长门：复用统一的大写数字乘法门（遥控器可聚焦按键操作）。 */
@Composable
fun TvParentGate(onPass: () -> Unit, onCancel: () -> Unit) {
    com.xiaoya.growth.feature.parent.ParentGate(onPass = onPass, onCancel = onCancel)
}

/** TV 家长模式（轻量）：资源管理/孩子管理/备份入口，遥控器可返回。 */
@Composable
fun TvParentPlaceholder(onExit: () -> Unit) {
    Box(Modifier.fillMaxSize().background(Ink), contentAlignment = Alignment.Center) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(20.dp),
        ) {
            Text("家长模式", fontSize = 36.sp, fontWeight = FontWeight.Bold, color = Mint)
            Text("资源管理 · 孩子管理 · 数据备份（即将上线）", fontSize = 20.sp, color = Color(0xFF9CBBA9))
            Button(
                onClick = onExit,
                shape = RoundedCornerShape(18.dp),
                colors = ButtonDefaults.buttonColors(containerColor = Sprout, contentColor = Color.White),
            ) { Text("退出家长模式", fontSize = 20.sp) }
        }
    }
}