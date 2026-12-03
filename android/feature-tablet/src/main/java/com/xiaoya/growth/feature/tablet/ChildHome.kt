package com.xiaoya.growth.feature.tablet

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.xiaoya.growth.feature.parent.ParentGate

private val Cream = Color(0xFFFFF9EC)
private val Sprout = Color(0xFF7CB342)
private val DeepGreen = Color(0xFF33691E)

/**
 * 儿童端首页（手机+平板通用）。Today 块完全由任务数据驱动，不绑定学科。
 * 600dp 宽度断点区分紧凑/展开；可滚动保证小屏不溢出。
 */
@Composable
fun ChildHome(
    tasks: List<TodayTask> = emptyList(),
    onTaskClick: (TodayTask) -> Unit = {},
) {
    var showGate by remember { mutableStateOf(false) }
    var parentMode by remember { mutableStateOf(false) }

    if (parentMode) {
        ParentPlaceholder(onExit = { parentMode = false })
        return
    }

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
            if (tasks.isEmpty()) {
                Surface(shape = RoundedCornerShape(24.dp), color = Color.White, shadowElevation = 3.dp, modifier = Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(if (compact) 20.dp else 28.dp)) {
                        Text("还没有学习内容哦～请家长导入资源包后开始学习。", fontSize = if (compact) 14.sp else 16.sp, color = Color(0xFF6D6D6D))
                    }
                }
            } else {
                tasks.forEach { t ->
                    Surface(
                        onClick = { onTaskClick(t) },
                        shape = RoundedCornerShape(24.dp),
                        color = Color.White,
                        shadowElevation = 3.dp,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Row(
                            Modifier.padding(if (compact) 18.dp else 24.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text(t.title, fontSize = if (compact) 16.sp else 18.sp, fontWeight = FontWeight.Bold, color = DeepGreen)
                                Text(statusLabel(t.status), fontSize = if (compact) 12.sp else 13.sp, color = Color(0xFF8D8D8D))
                            }
                            Text(if (t.status == "COMPLETED") "✅" else "▶", fontSize = if (compact) 20.sp else 24.sp)
                        }
                    }
                }
            }

            Button(
                onClick = { showGate = true },
                shape = RoundedCornerShape(20.dp),
                colors = ButtonDefaults.buttonColors(containerColor = Sprout),
                modifier = if (compact) Modifier.fillMaxWidth() else Modifier,
            ) { Text("家长入口", fontSize = 16.sp) }
        }
    }

    if (showGate) {
        ParentGate(onPass = { showGate = false; parentMode = true }, onCancel = { showGate = false })
    }
}

private fun statusLabel(status: String): String = when (status) {
    "COMPLETED" -> "已完成"
    "AVAILABLE" -> "待学习"
    "IN_PROGRESS" -> "学习中"
    else -> status
}

@Composable
private fun ParentPlaceholder(onExit: () -> Unit) {
    Box(Modifier.fillMaxSize().background(Color(0xFFFAFAFA)), contentAlignment = Alignment.Center) {
        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(16.dp), modifier = Modifier.padding(24.dp)) {
            Text("家长模式", fontSize = 26.sp, fontWeight = FontWeight.Bold, color = DeepGreen)
            Text("资源管理 · 孩子管理 · 数据备份（即将上线）", fontSize = 15.sp, color = Color(0xFF8D8D8D))
            Button(onClick = onExit) { Text("退出家长模式") }
        }
    }
}