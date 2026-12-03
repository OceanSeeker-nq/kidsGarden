package com.xiaoya.growth.feature.parent

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import kotlin.random.Random

private val CN = listOf("壹", "贰", "叁", "肆", "伍", "陆", "柒", "捌", "玖")
private val GateGreen = Color(0xFF5FA84A)
private val GateIndigo = Color(0xFF6C63FF)

/**
 * 家长门（按设计稿）：顶部靛蓝横幅（数字 1/2/3 + 抱锁的小人） + 白色卡体：
 * 标题「家长确认」、大写数字乘法 + 输入框、0-9 五列键盘、底部「取消 / 确认」。
 *
 * 整个弹窗按「宽度」换算尺寸（modalW 为基准），横幅、输入框、键帽的比例与设计稿一致；
 * 宽度同时受屏幕高度约束，横屏小手机也不会撑破屏幕（绝不出现纵向滚动）。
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

    BoxWithConstraints(
        Modifier.fillMaxSize().background(Color(0x99000000)),
        contentAlignment = Alignment.Center,
    ) {
        // 设计稿弹窗宽:高 ≈ 1.13。宽度夹在「屏宽一半」与「屏高 1.06」之间；
        // 高度固定为屏高 94%，键帽再按剩余高度二次收敛，任何屏幕都不溢出、不漏字。
        val modalW = (maxWidth * 0.5f).coerceAtMost(maxHeight * 1.06f).coerceAtLeast(280.dp)
        val modalH = maxHeight * 0.94f
        val gap = modalW * 0.016f
        val padH = modalW * 0.055f

        Surface(
            shape = RoundedCornerShape(modalW * 0.036f),
            color = Color.White,
            shadowElevation = 14.dp,
        ) {
            Column(Modifier.width(modalW).height(modalH)) {
                GateBanner(width = modalW, height = modalW * 0.23f)

                Box(Modifier.fillMaxWidth().weight(1f)) {
                BoxWithConstraints(Modifier.fillMaxSize()) {
                val widthKey = (modalW - padH * 2 - gap * 4) / 5
                val heightKey = (maxHeight - modalW * 0.36f) / 2
                val key = (if (widthKey < heightKey) widthKey else heightKey).coerceAtLeast(24.dp)
                Column(
                    Modifier.fillMaxSize().padding(horizontal = padH, vertical = modalW * 0.02f),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(modalW * 0.016f, Alignment.CenterVertically),
                ) {
                    Text(
                        "家长确认",
                        fontSize = (modalW.value * 0.058f).sp,
                        fontWeight = FontWeight.Bold,
                        color = Color(0xFF2B2B2B),
                    )

                    Row(
                        Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center,
                    ) {
                        Text(
                            "${CN[a - 1]} X ${CN[b - 1]} =",
                            fontSize = (modalW.value * 0.068f).sp,
                            fontWeight = FontWeight.Bold,
                            color = Color(0xFF1F1F1F),
                        )
                        Spacer(Modifier.width(gap * 2))
                        Box(
                            Modifier.width(modalW * 0.22f).height(modalW * 0.11f)
                                .clip(RoundedCornerShape(modalW * 0.022f))
                                .background(Color(0xFFF4F4F4)),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                input,
                                fontSize = (modalW.value * 0.058f).sp,
                                fontWeight = FontWeight.Bold,
                                color = Color(0xFF1F1F1F),
                            )
                        }
                    }

                    if (cooldown > 0) {
                        Text(
                            "答错较多，请 $cooldown 秒后再试",
                            fontSize = (modalW.value * 0.032f).sp,
                            color = Color(0xFFE57373),
                        )
                    }

                    // 0-9，五列两行（设计稿布局）
                    Row(horizontalArrangement = Arrangement.spacedBy(gap)) {
                        (0..4).forEach { d ->
                            Key(key, "$d", cooldown == 0) { if (input.length < 3) input += d }
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(gap)) {
                        (5..9).forEach { d ->
                            Key(key, "$d", cooldown == 0) { if (input.length < 3) input += d }
                        }
                    }

                    Row(
                        Modifier.fillMaxWidth().padding(top = modalW * 0.012f),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(gap * 2),
                    ) {
                        TextButton(onClick = { input = input.dropLast(1) }, modifier = Modifier.weight(1f)) {
                            Text("删除", color = Color(0xFF8D8D8D), fontSize = (modalW.value * 0.036f).sp)
                        }
                        TextButton(onClick = onCancel, modifier = Modifier.weight(1f)) {
                            Text("取消", color = Color(0xFF8D8D8D), fontSize = (modalW.value * 0.036f).sp)
                        }
                        Surface(
                            onClick = { submit() },
                            enabled = cooldown == 0,
                            shape = CircleShape,
                            color = GateGreen,
                            modifier = Modifier.weight(1.4f).height(modalW * 0.105f),
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Text(
                                    "确认",
                                    fontSize = (modalW.value * 0.04f).sp,
                                    fontWeight = FontWeight.Bold,
                                    color = Color.White,
                                )
                            }
                        }
                    }
                }
                }
                }
            }
        }
    }
}

/** 横幅：靛蓝渐变 + 半透明数字 1/2/3 + 抱锁小人（用 emoji 代替插画）。 */
@Composable
private fun GateBanner(width: Dp, height: Dp) {
    Box(
        Modifier.fillMaxWidth().height(height)
            .clip(RoundedCornerShape(topStart = width * 0.036f, topEnd = width * 0.036f))
            .background(
                Brush.linearGradient(listOf(Color(0xFF6C63FF), Color(0xFF8F86FF)))
            )
    ) {
        val numSize = (width.value * 0.11f).sp
        Text(
            "1", color = Color.White.copy(alpha = 0.22f), fontSize = numSize,
            fontWeight = FontWeight.Black,
            modifier = Modifier.align(Alignment.CenterStart).offset(x = width * 0.07f).rotate(-12f),
        )
        Text(
            "2", color = Color.White.copy(alpha = 0.22f), fontSize = numSize,
            fontWeight = FontWeight.Black,
            modifier = Modifier.align(Alignment.Center).offset(x = -width * 0.06f).rotate(8f),
        )
        Text(
            "3", color = Color.White.copy(alpha = 0.22f), fontSize = numSize,
            fontWeight = FontWeight.Black,
            modifier = Modifier.align(Alignment.Center).offset(x = width * 0.08f).rotate(-6f),
        )
        Row(
            Modifier.align(Alignment.CenterEnd).padding(end = width * 0.06f),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text("🔒", fontSize = (width.value * 0.06f).sp, color = Color.White)
            Text("🧡", fontSize = (width.value * 0.115f).sp)
        }
    }
}

@Composable
private fun Key(keySize: Dp, label: String, enabled: Boolean, onClick: () -> Unit) {
    Surface(
        onClick = onClick,
        enabled = enabled,
        shape = RoundedCornerShape(keySize * 0.22f),
        color = if (enabled) Color(0xFFF5F5F5) else Color(0xFFEFEFEF),
        modifier = Modifier.size(keySize),
    ) {
        Box(contentAlignment = Alignment.Center) {
            Text(
                label,
                fontSize = (keySize.value * 0.42f).sp,
                fontWeight = FontWeight.Medium,
                color = if (enabled) Color(0xFF2B2B2B) else Color(0xFFBDBDBD),
                maxLines = 1,
            )
        }
    }
}
