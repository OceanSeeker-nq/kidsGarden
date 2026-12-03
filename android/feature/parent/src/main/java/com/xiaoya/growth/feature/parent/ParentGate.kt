package com.xiaoya.growth.feature.parent

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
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
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import kotlin.random.Random

private val CN = listOf("壹", "贰", "叁", "肆", "伍", "陆", "柒", "捌", "玖")

/**
 * 家长门（2.4 冻结）：大写数字乘法，无密码。手机+平板通用，按宽度断点自适应。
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

    BoxWithConstraints(Modifier.fillMaxSize().background(Color(0xE6FFFBF0)), contentAlignment = Alignment.Center) {
        // 单屏弹窗：按可用高度整体缩放，任何屏幕都不出现纵向滚动。
        val s = (maxHeight.value / 640f).coerceIn(0.5f, 1.15f)
        val keySize = (66 * s).dp.coerceIn(38.dp, 76.dp)
        Surface(shape = RoundedCornerShape(28.dp), color = Color.White, shadowElevation = 6.dp) {
            Column(
                Modifier
                    .padding((24 * s).dp)
                    .fillMaxWidth(0.62f),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy((10 * s).dp),
            ) {
                Text("家长验证", fontSize = (22 * s).sp, fontWeight = FontWeight.Bold, color = Color(0xFF33691E))
                Text("请算出下面这道题", fontSize = (13 * s).sp, color = Color(0xFF8D8D8D))
                Text("${CN[a - 1]} × ${CN[b - 1]} = ?", fontSize = (34 * s).sp, fontWeight = FontWeight.Bold, color = Color(0xFF33691E))
                Surface(shape = RoundedCornerShape(16.dp), color = Color(0xFFF1F8E9)) {
                    Box(Modifier.fillMaxWidth().padding((10 * s).dp), contentAlignment = Alignment.Center) {
                        Text(if (input.isEmpty()) "＿" else input, fontSize = (28 * s).sp, color = Color(0xFF33691E))
                    }
                }
                if (cooldown > 0) {
                    Text("答错较多，请 $cooldown 秒后再试", color = Color(0xFFE57373), fontSize = (13 * s).sp)
                }
                Keypad(keySize = keySize, enabled = cooldown == 0, onDigit = { if (input.length < 3) input += it }, onDelete = { input = input.dropLast(1) }, onSubmit = { submit() })
                TextButton(onClick = onCancel) { Text("返回儿童模式", color = Color(0xFF8D8D8D), fontSize = (13 * s).sp) }
            }
        }
    }
}

@Composable
private fun Keypad(keySize: Dp, enabled: Boolean, onDigit: (Int) -> Unit, onDelete: () -> Unit, onSubmit: () -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        listOf(listOf(1, 2, 3), listOf(4, 5, 6), listOf(7, 8, 9)).forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                row.forEach { d ->
                    Key(keySize, "$d", enabled) { onDigit(d) }
                }
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Key(keySize, "删", enabled) { onDelete() }
            Key(keySize, "0", enabled) { onDigit(0) }
            Key(keySize, "确认", enabled) { onSubmit() }
        }
    }
}

/**
 * 单个按键。不用 Material Button：它自带 24dp 横向 contentPadding 与 40dp 最小高度，
 * 在横屏小手机上按键被压到 40dp 时会把文字整个挤没（父验证"没有数字"就是这个原因）。
 */
@Composable
private fun Key(keySize: Dp, label: String, enabled: Boolean, onClick: () -> Unit) {
    val bg = if (enabled) Color(0xFFF1F8E9) else Color(0xFFF0F0F0)
    val fg = if (enabled) Color(0xFF33691E) else Color(0xFFBDBDBD)
    Surface(
        onClick = { if (enabled) onClick() },
        enabled = enabled,
        shape = RoundedCornerShape(16.dp),
        color = bg,
        modifier = Modifier.size(keySize),
    ) {
        Box(contentAlignment = Alignment.Center) {
            Text(
                label,
                fontSize = if (label.length > 1) (13).sp else (20).sp,
                fontWeight = FontWeight.Bold,
                color = fg,
                maxLines = 1,
            )
        }
    }
}