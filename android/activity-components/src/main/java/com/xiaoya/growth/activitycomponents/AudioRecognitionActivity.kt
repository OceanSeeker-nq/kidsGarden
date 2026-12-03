package com.xiaoya.growth.activitycomponents

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import kotlin.math.roundToInt

/**
 * audio_recognition（听音选图）活动组件，按设计稿实现：
 * 顶部 返回 + 题号 + 段状进度 + 暂停；中部 喇叭圆钮 + 提示气泡；下方 大图选项；底部星星。
 * 内容只提供音频与图片，布局、判定、动效由平台固定。
 */
@Composable
fun AudioRecognitionActivity(
    rounds: List<AudioRound>,
    onPlayAudio: (String) -> Unit,
    onFinished: (correct: Int, total: Int, accuracy: Double, wrongAttempts: Int) -> Unit = { _, _, _, _ -> },
    onExit: () -> Unit = {},
    title: String = "听一听，选出正确的图片",
) {
    val engine = remember(rounds) { AudioRecognitionEngine(rounds) }
    var idx by remember(rounds) { mutableIntStateOf(0) }
    var wrongPick by remember(rounds) { mutableStateOf<String?>(null) }
    var done by remember(rounds) { mutableStateOf(false) }
    val context = LocalContext.current

    val round = rounds.getOrNull(idx)
    val stars = if (rounds.isEmpty()) 0
    else ((engine.correctCount.toFloat() / rounds.size) * 5).roundToInt().coerceIn(0, 5)

    Column(Modifier.fillMaxSize().padding(horizontal = 20.dp)) {
        ActivityTopBar(
            index = idx,
            total = rounds.size,
            onExit = onExit,
            onPause = null,
        )

        when {
            done -> {
                Column(
                    Modifier.fillMaxSize(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center,
                ) {
                    Text("🎉", fontSize = 64.sp)
                    Text("全部答对啦！", fontSize = 26.sp, fontWeight = FontWeight.Bold, color = ActivityChrome.DeepGreen)
                    Text(
                        "答对 ${engine.correctCount} 题，作答 ${engine.totalAttempts} 次",
                        fontSize = 16.sp, color = Color(0xFF6D6D6D),
                    )
                    Spacer(Modifier.height(12.dp))
                    StarRow(5)
                    Spacer(Modifier.height(20.dp))
                    Button(
                        onClick = {
                            onFinished(engine.correctCount, engine.total, engine.firstTryAccuracy, engine.wrongAttempts)
                        },
                        shape = RoundedCornerShape(24.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = ActivityChrome.Sprout),
                    ) { Text("完成", fontSize = 18.sp) }
                }
            }

            round != null -> {
                Column(
                    Modifier.fillMaxSize().verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    // 喇叭 + 提示气泡
                    Row(
                        Modifier.fillMaxWidth().padding(top = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(14.dp),
                    ) {
                        Surface(
                            onClick = { round.audio?.let(onPlayAudio) },
                            shape = CircleShape,
                            color = Color.White,
                            shadowElevation = 6.dp,
                            modifier = Modifier.size(84.dp),
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Text("🔊", fontSize = 34.sp)
                            }
                        }
                        Surface(
                            shape = RoundedCornerShape(24.dp),
                            color = Color(0xFFFFF4DE),
                            modifier = Modifier.weight(1f),
                        ) {
                            Text(
                                round.promptText?.let { "$title：$it" } ?: title,
                                fontSize = 22.sp,
                                fontWeight = FontWeight.Bold,
                                color = ActivityChrome.Brown,
                                modifier = Modifier.padding(horizontal = 22.dp, vertical = 18.dp),
                            )
                        }
                    }

                    if (wrongPick != null) {
                        Text("再试一次哦", fontSize = 14.sp, color = Color(0xFFC62828))
                    }

                    // 选项：宽屏一排，窄屏两列
                    val perRow = if (round.options.size <= 2) round.options.size else 2
                    round.options.chunked(perRow.coerceAtLeast(1)).forEach { row ->
                        Row(
                            Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            row.forEach { option ->
                                val picked = wrongPick == option.optionId
                                Surface(
                                    onClick = {
                                        when (engine.answer(option.optionId)) {
                                            AudioAnswer.FINISHED -> {
                                                wrongPick = null
                                                done = true
                                                SfxPlayer.play(context, SfxPlayer.DONE)
                                            }
                                            AudioAnswer.ADVANCED -> {
                                                wrongPick = null
                                                idx = engine.index
                                                SfxPlayer.play(context, SfxPlayer.CORRECT)
                                            }
                                            AudioAnswer.WRONG -> {
                                                wrongPick = option.optionId
                                                SfxPlayer.play(context, SfxPlayer.WRONG)
                                            }
                                            AudioAnswer.NO_ROUND -> Unit
                                        }
                                    },
                                    shape = RoundedCornerShape(22.dp),
                                    color = Color.White,
                                    border = BorderStroke(
                                        width = if (picked) 4.dp else 2.dp,
                                        color = if (picked) Color(0xFF9CCC65) else Color(0xFFEFE6D2),
                                    ),
                                    shadowElevation = 3.dp,
                                    modifier = Modifier.weight(1f).aspectRatio(1f),
                                ) {
                                    Box(Modifier.fillMaxSize().padding(8.dp)) {
                                        AsyncImage(
                                            model = option.image,
                                            contentDescription = option.label ?: option.optionId,
                                            contentScale = ContentScale.Fit,
                                            modifier = Modifier.fillMaxSize().clip(RoundedCornerShape(16.dp)),
                                        )
                                        if (picked) {
                                            Box(
                                                Modifier.align(Alignment.TopEnd).size(34.dp)
                                                    .clip(CircleShape)
                                                    .background(Color(0xFF8BC34A)),
                                                contentAlignment = Alignment.Center,
                                            ) { Text("✓", fontSize = 18.sp, color = Color.White, fontWeight = FontWeight.Bold) }
                                        }
                                    }
                                }
                            }
                            repeat(perRow - row.size) { Spacer(Modifier.weight(1f)) }
                        }
                    }

                    Spacer(Modifier.height(6.dp))
                    StarRow(stars)
                    Spacer(Modifier.height(10.dp))
                }
            }

            else -> Text("没有可用的题目", fontSize = 18.sp, color = Color(0xFF8D8D8D))
        }
    }
}
