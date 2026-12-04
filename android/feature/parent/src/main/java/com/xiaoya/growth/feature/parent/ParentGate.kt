package com.xiaoya.growth.feature.parent

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import kotlin.random.Random

private val CN = listOf("壹", "贰", "叁", "肆", "伍", "陆", "柒", "捌", "玖")
private val GateIndigo = Color(0xFF6C63FF)
private val KeyFace = Color(0xFFF5F5F5)
private val KeyFaceOff = Color(0xFFEFEFEF)

/**
 * 家长门，按参考图做：靛蓝横幅（斜置 1/2/3 + 锁与心）＋ 白卡体
 * 「家长确认」／大写数字乘法 + 灰输入框／0-4、5-9 五列两行键盘。
 *
 * 尺寸全按弹窗宽度 modalW 换算（参考图里弹窗宽 ≈ 屏宽 24%，键径 0.131W，
 * 横幅 0.231W，左右留白 0.10W），所以块头比之前小一半还不失比例。
 * 没有「删除/取消/确认」按钮：输满位数自动判定，答对放行、答错换题，
 * 连错 3 次冷却 30 秒；点遮罩空白处退出。
 */
@Composable
fun ParentGate(onPass: () -> Unit, onCancel: () -> Unit, hint: String? = null) {
    var a by remember { mutableIntStateOf(Random.nextInt(1, 10)) }
    var b by remember { mutableIntStateOf(Random.nextInt(1, 10)) }
    var input by remember { mutableStateOf("") }
    var wrong by remember { mutableIntStateOf(0) }
    var cooldown by remember { mutableIntStateOf(0) }
    var flash by remember { mutableStateOf(false) }

    val answer = (a * b).toString()

    LaunchedEffect(cooldown) {
        if (cooldown > 0) {
            delay(1000)
            cooldown -= 1
            if (cooldown == 0) wrong = 0
        }
    }

    // 输满位数即判定，不需要确认键
    LaunchedEffect(input, a, b) {
        if (cooldown == 0 && input.length >= answer.length && input.isNotEmpty()) {
            if (input == answer) {
                delay(140)
                onPass()
            } else {
                flash = true
                wrong += 1
                delay(260)
                input = ""
                if (wrong >= 3) cooldown = 30 else {
                    a = Random.nextInt(1, 10)
                    b = Random.nextInt(1, 10)
                }
                flash = false
            }
        }
    }

    BoxWithConstraints(
        Modifier.fillMaxSize().background(Color(0x99000000))
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onCancel,
            ),
        contentAlignment = Alignment.Center,
    ) {
        // 参考图：弹窗宽 ≈ 24% 屏宽；高度约 0.9 W，所以再用屏高兜一次底。
        val wMax = minOf(maxWidth * 0.86f, 520.dp)
        val lo = minOf(300.dp, wMax)
        val modalW = (maxWidth * 0.24f).coerceAtMost(maxHeight * 1.05f).coerceIn(lo, wMax)
        val wv = modalW.value

        val padH = modalW * 0.10f
        val gap = modalW * 0.036f
        val key = (modalW - padH * 2 - gap * 4) / 5
        val bannerH = modalW * 0.231f

        Surface(
            shape = RoundedCornerShape(modalW * 0.042f),
            color = Color.White,
            shadowElevation = 12.dp,
            modifier = Modifier.clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = {},
            ),
        ) {
            Column(Modifier.width(modalW), horizontalAlignment = Alignment.CenterHorizontally) {
                GateBanner(width = modalW, height = bannerH)

                Spacer(Modifier.height(modalW * 0.045f))
                Text(
                    "家长确认",
                    fontSize = (wv * 0.062f).sp,
                    fontWeight = FontWeight.Black,
                    color = Color(0xFF2B2B2B),
                )
                Spacer(Modifier.height(modalW * 0.035f))
                if (!hint.isNullOrBlank()) {
                    Text(
                        hint,
                        fontSize = (wv * 0.052f).sp,
                        fontWeight = FontWeight.Bold,
                        color = Color(0xFFD9534F),
                        textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                    )
                    Spacer(Modifier.height(modalW * 0.03f))
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        "${CN[a - 1]} X ${CN[b - 1]} =",
                        fontSize = (wv * 0.084f).sp,
                        fontWeight = FontWeight.Black,
                        color = Color(0xFF1F1F1F),
                        modifier = Modifier.testTag("gate-formula"),
                    )
                    Spacer(Modifier.width(modalW * 0.03f))
                    Box(
                        Modifier.width(modalW * 0.30f).height(modalW * 0.125f)
                            .clip(RoundedCornerShape(modalW * 0.028f))
                            .background(if (flash) Color(0xFFFFE0E0) else Color(0xFFF2F2F2)),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            input,
                            fontSize = (wv * 0.062f).sp,
                            fontWeight = FontWeight.Black,
                            color = if (flash) Color(0xFFD9534F) else Color(0xFF1F1F1F),
                            modifier = Modifier.offset(y = (-modalW * 0.004f)),
                        )
                    }
                }

                if (cooldown > 0) {
                    Spacer(Modifier.height(modalW * 0.02f))
                    Text(
                        "答错较多，请 $cooldown 秒后再试",
                        fontSize = (wv * 0.036f).sp,
                        color = Color(0xFFE57373),
                        modifier = Modifier.testTag("gate-cooldown"),
                    )
                }

                Spacer(Modifier.height(modalW * 0.05f))
                Row(horizontalArrangement = Arrangement.spacedBy(gap)) {
                    (0..4).forEach { d ->
                        Key(key, "$d", cooldown == 0) { if (input.length < 3) input += d }
                    }
                }
                Spacer(Modifier.height(gap))
                Row(horizontalArrangement = Arrangement.spacedBy(gap)) {
                    (5..9).forEach { d ->
                        Key(key, "$d", cooldown == 0) { if (input.length < 3) input += d }
                    }
                }
                Spacer(Modifier.height(modalW * 0.055f))
            }
        }
    }
}

/** 横幅：靛蓝渐变 + 斜置 1/2/3 + 抱锁的小锁与橙心。 */
@Composable
private fun GateBanner(width: Dp, height: Dp) {
    Box(
        Modifier.fillMaxWidth().height(height)
            .clip(RoundedCornerShape(topStart = width * 0.042f, topEnd = width * 0.042f))
            .background(Brush.linearGradient(listOf(Color(0xFF6C63FF), Color(0xFF948BFF)))),
    ) {
        val numSize = (width.value * 0.125f).sp
        Text(
            "1", color = Color.White.copy(alpha = 0.20f), fontSize = numSize,
            fontWeight = FontWeight.Black,
            modifier = Modifier.align(Alignment.CenterStart).offset(x = width * 0.06f).rotate(-12f),
        )
        Text(
            "2", color = Color.White.copy(alpha = 0.20f), fontSize = numSize,
            fontWeight = FontWeight.Black,
            modifier = Modifier.align(Alignment.Center).offset(x = -width * 0.05f).rotate(8f),
        )
        Text(
            "3", color = Color.White.copy(alpha = 0.20f), fontSize = numSize,
            fontWeight = FontWeight.Black,
            modifier = Modifier.align(Alignment.Center).offset(x = width * 0.075f).rotate(-6f),
        )
        Row(
            Modifier.align(Alignment.CenterEnd).padding(end = width * 0.055f),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text("🔒", fontSize = (width.value * 0.058f).sp)
            Text("🧡", fontSize = (width.value * 0.105f).sp)
        }
    }
}

@Composable
private fun Key(keySize: Dp, label: String, enabled: Boolean, onClick: () -> Unit) {
    Surface(
        onClick = onClick,
        enabled = enabled,
        shape = RoundedCornerShape(keySize * 0.24f),
        color = if (enabled) KeyFace else KeyFaceOff,
        modifier = Modifier.size(keySize).testTag("gate-key-$label"),
    ) {
        Box(contentAlignment = Alignment.Center) {
            Text(
                label,
                fontSize = (keySize.value * 0.44f).sp,
                fontWeight = FontWeight.Medium,
                color = if (enabled) Color(0xFF222222) else Color(0xFFBDBDBD),
                maxLines = 1,
            )
        }
    }
}
