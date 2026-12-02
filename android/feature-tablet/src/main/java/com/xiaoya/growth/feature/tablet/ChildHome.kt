package com.xiaoya.growth.feature.tablet

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.xiaoya.growth.feature.parent.ParentGate

private val Cream = Color(0xFFFFF9EC)
private val Sprout = Color(0xFF7CB342)
private val DeepGreen = Color(0xFF33691E)

/** 儿童端首页外壳（P1 起步）：奶油底 + 嫩芽绿。Today 数据驱动块将在接入 data 后填充。 */
@Composable
fun ChildHome() {
    var showGate by remember { mutableStateOf(false) }
    var parentMode by remember { mutableStateOf(false) }

    if (parentMode) {
        ParentPlaceholder(onExit = { parentMode = false })
        return
    }

    Box(Modifier.fillMaxSize().background(Cream)) {
        Column(
            Modifier.fillMaxSize().padding(32.dp),
            verticalArrangement = Arrangement.spacedBy(24.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Text("🌱", fontSize = 36.sp)
                Column {
                    Text("小芽成长", fontSize = 28.sp, fontWeight = FontWeight.Bold, color = DeepGreen)
                    Text("今天也要加油呀", fontSize = 14.sp, color = Color(0xFF8D8D8D))
                }
            }
            Surface(shape = RoundedCornerShape(24.dp), color = Color.White, shadowElevation = 3.dp, modifier = Modifier.fillMaxWidth()) {
                Column(Modifier.padding(28.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text("今日任务", fontSize = 20.sp, fontWeight = FontWeight.Bold, color = DeepGreen)
                    Text("还没有学习内容哦～请家长导入资源包后开始学习。", fontSize = 16.sp, color = Color(0xFF6D6D6D))
                }
            }
            Button(
                onClick = { showGate = true },
                shape = RoundedCornerShape(20.dp),
                colors = ButtonDefaults.buttonColors(containerColor = Sprout),
            ) { Text("家长入口", fontSize = 16.sp) }
        }
    }

    if (showGate) {
        ParentGate(onPass = { showGate = false; parentMode = true }, onCancel = { showGate = false })
    }
}

@Composable
private fun ParentPlaceholder(onExit: () -> Unit) {
    Box(Modifier.fillMaxSize().background(Color(0xFFFAFAFA)), contentAlignment = Alignment.Center) {
        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(16.dp)) {
            Text("家长模式", fontSize = 26.sp, fontWeight = FontWeight.Bold, color = DeepGreen)
            Text("资源管理 · 孩子管理 · 数据备份（即将上线）", fontSize = 15.sp, color = Color(0xFF8D8D8D))
            Button(onClick = onExit) { Text("退出家长模式") }
        }
    }
}