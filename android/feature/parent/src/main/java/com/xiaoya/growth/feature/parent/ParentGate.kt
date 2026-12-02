package com.xiaoya.growth.feature.parent

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import kotlin.random.Random

private val CN = listOf("壹", "贰", "叁", "肆", "伍", "陆", "柒", "捌", "玖")

/**
 * 家长门（2.4 冻结）：大写数字乘法，无密码。
 * 随机两个壹~玖因数，答对进入家长模式；答错换题，连错 3 次冷却 30 秒。
 */
@Composable
fun ParentGate(onPass: () -> Unit, onCancel: () -> Unit) {
    var a by remember { mutableIntStateOf(Random.nextInt(1, 10)) }
    var b by remember { mutableIntStateOf(Random.nextInt(1, 10)) }
    var input by remember { mutableStateOf("") }
    var wrong by remember { mutableIntStateOf(0) }
    var cooldown by remember { mutableIntStateOf(0) }

    LaunchedEffect(cooldown) {
        if (cooldown > 0) {
            delay(1000)
            cooldown -= 1
            if (cooldown == 0) wrong = 0
        }
    }

    fun submit() {
        if (cooldown > 0) return
        if (input.toIntOrNull() == a * b) {
            onPass()
        } else {
            wrong += 1
            input = ""
            a = Random.nextInt(1, 10)
            b = Random.nextInt(1, 10)
            if (wrong >= 3) cooldown = 30
        }
    }

    Box(Modifier.fillMaxSize().background(Color(0xFFF9EC)), contentAlignment = Alignment.Center) {
        Surface(shape = RoundedCornerShape(28.dp), color = Color.White, shadowElevation = 6.dp) {
            Column(
                Modifier.padding(32.dp).fillMaxWidth(0.6f),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                Text("家长验证", fontSize = 24.sp, fontWeight = FontWeight.Bold, color = Color(0xFF33691E))
                Text("请算出下面这道题", fontSize = 14.sp, color = Color(0xFF8D8D8D))
                Text("${CN[a - 1]} × ${CN[b - 1]} = ?", fontSize = 40.sp, fontWeight = FontWeight.Bold, color = Color(0xFF33691E))
                Surface(shape = RoundedCornerShape(16.dp), color = Color(0xFFF1F8E9)) {
                    Box(Modifier.fillMaxWidth().padding(16.dp), contentAlignment = Alignment.Center) {
                        Text(if (input.isEmpty()) "＿" else input, fontSize = 32.sp, color = Color(0xFF33691E))
                    }
                }
                if (cooldown > 0) {
                    Text("答错较多，请 $cooldown 秒后再试", color = Color(0xFFE57373), fontSize = 14.sp)
                }
                Keypad(enabled = cooldown == 0, onDigit = { if (input.length < 3) input += it }, onDelete = { input = input.dropLast(1) }, onSubmit = { submit() })
                TextButton(onClick = onCancel) { Text("返回儿童模式", color = Color(0xFF8D8D8D)) }
            }
        }
    }
}

@Composable
private fun Keypad(enabled: Boolean, onDigit: (Int) -> Unit, onDelete: () -> Unit, onSubmit: () -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        listOf(listOf(1, 2, 3), listOf(4, 5, 6), listOf(7, 8, 9)).forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                row.forEach { d ->
                    Button(onClick = { onDigit(d) }, enabled = enabled, modifier = Modifier.size(72.dp), shape = RoundedCornerShape(16.dp)) {
                        Text("$d", fontSize = 24.sp)
                    }
                }
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(onClick = onDelete, enabled = enabled, modifier = Modifier.size(72.dp), shape = RoundedCornerShape(16.dp)) { Text("删", fontSize = 18.sp) }
            Button(onClick = { onDigit(0) }, enabled = enabled, modifier = Modifier.size(72.dp), shape = RoundedCornerShape(16.dp)) { Text("0", fontSize = 24.sp) }
            Button(onClick = onSubmit, enabled = enabled, modifier = Modifier.size(72.dp), shape = RoundedCornerShape(16.dp)) { Text("确认", fontSize = 16.sp) }
        }
    }
}