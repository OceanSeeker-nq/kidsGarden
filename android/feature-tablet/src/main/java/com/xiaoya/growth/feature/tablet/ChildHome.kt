package com.xiaoya.growth.feature.tablet

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

private val Cream = Color(0xFFFFF9EC)
private val Sprout = Color(0xFF7CB342)
private val DeepGreen = Color(0xFF33691E)

/**
 * 儿童端首页（手机+平板通用）。Today 块完全由任务数据驱动，不绑定学科。
 * 600dp 宽度断点区分紧凑/展开；可滚动保证小屏不溢出。
 */
@Composable
fun ChildHome(
    tasks: List<TodayTask>,
    onTaskClick: (TodayTask) -> Unit,
    onParentEntry: () -> Unit,
    onRetry: (TodayTask) -> Unit = {},
    allDone: Boolean = false,
    tomorrowCount: Int = 0,
) {
    BoxWithConstraints(Modifier.fillMaxSize().background(Cream)) {
        val compact = maxWidth < 600.dp
        val pad = if (compact) 20.dp else 32.dp
        Column(
            Modifier.fillMaxSize().padding(pad).verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(if (compact) 16.dp else 24.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Text("🌱", fontSize = if (compact) 28.sp else 36.sp)
                Column {
                    Text("小芽成长", fontSize = if (compact) 22.sp else 28.sp, fontWeight = FontWeight.Bold, color = DeepGreen)
                    Text("今天也要加油呀", fontSize = if (compact) 12.sp else 14.sp, color = Color(0xFF8D8D8D))
                }
            }

            Text("今日任务", fontSize = if (compact) 18.sp else 20.sp, fontWeight = FontWeight.Bold, color = DeepGreen)
            if (allDone) {
                Surface(
                    shape = RoundedCornerShape(24.dp),
                    color = Color(0xFFF1F8E9),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        Modifier.padding(if (compact) 18.dp else 24.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Text("🎉 今天的任务都完成啦", fontSize = if (compact) 17.sp else 19.sp, fontWeight = FontWeight.Bold, color = DeepGreen)
                        Text(
                            if (tomorrowCount > 0) "明天还有 $tomorrowCount 个新任务，早点睡觉哦" else "明天会有新的学习内容",
                            fontSize = if (compact) 13.sp else 14.sp,
                            color = Color(0xFF6D6D6D),
                        )
                    }
                }
            }
            if (tasks.isEmpty()) {
                Surface(shape = RoundedCornerShape(24.dp), color = Color.White, shadowElevation = 3.dp, modifier = Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(if (compact) 20.dp else 28.dp)) {
                        Text(
                            "还没有学习内容哦～请家长导入资源包后开始学习。",
                            fontSize = if (compact) 14.sp else 16.sp,
                            color = Color(0xFF6D6D6D),
                        )
                    }
                }
            } else {
                tasks.forEach { t ->
                    Surface(
                        onClick = { if (!t.locked) onTaskClick(t) },
                        shape = RoundedCornerShape(24.dp),
                        color = if (t.locked) Color(0xFFF7F7F7) else Color.White,
                        shadowElevation = if (t.locked) 0.dp else 3.dp,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Row(
                            Modifier.padding(if (compact) 18.dp else 24.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Text(
                                    t.title,
                                    fontSize = if (compact) 16.sp else 18.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = if (t.locked) Color(0xFF9E9E9E) else DeepGreen,
                                )
                                Text(
                                    if (t.locked) "🔒 先完成前面的任务就解锁啦" else progressLabel(t),
                                    fontSize = if (compact) 12.sp else 13.sp,
                                    color = Color(0xFF8D8D8D),
                                )
                                if (!t.locked && t.totalRequiredCount > 0) {
                                    LinearProgressIndicator(
                                        progress = { t.progressValue.toFloat() },
                                        modifier = Modifier.fillMaxWidth(0.7f).padding(top = 2.dp),
                                        color = Sprout,
                                        trackColor = Color(0xFFE8F5E9),
                                    )
                                }
                            }
                            Column(horizontalAlignment = Alignment.End) {
                                Text(
                                    when {
                                        t.locked -> "🔒"
                                        t.status == "COMPLETED" -> "✅"
                                        else -> "▶"
                                    },
                                    fontSize = if (compact) 20.sp else 24.sp,
                                )
                                if (t.retryable) {
                                    TextButton(onClick = { onRetry(t) }) {
                                        Text(
                                            "再练一次",
                                            fontSize = if (compact) 12.sp else 13.sp,
                                            color = Sprout,
                                            fontWeight = FontWeight.Bold,
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            Button(
                onClick = onParentEntry,
                shape = RoundedCornerShape(20.dp),
                colors = ButtonDefaults.buttonColors(containerColor = Sprout),
                modifier = if (compact) Modifier.fillMaxWidth() else Modifier,
            ) { Text("家长入口", fontSize = 16.sp) }
        }
    }
}

private fun statusLabel(status: String): String = when (status) {
    "COMPLETED" -> "已完成"
    "AVAILABLE" -> "待学习"
    "IN_PROGRESS" -> "学习中"
    else -> status
}

private fun progressLabel(t: TodayTask): String =
    if (t.totalRequiredCount > 0) "${statusLabel(t.status)} · ${t.completedRequiredCount}/${t.totalRequiredCount}"
    else statusLabel(t.status)