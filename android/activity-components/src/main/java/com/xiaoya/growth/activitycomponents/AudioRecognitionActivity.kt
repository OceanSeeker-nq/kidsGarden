package com.xiaoya.growth.activitycomponents

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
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
 * audio_recognition（听音选图）活动组件，按设计稿实现，**单屏无纵向滚动**：
 * 顶部 返回 + 题号 + 段状进度；中部 喇叭圆钮 + 提示气泡；
 * 下部 大图选项（占满剩余高度，选项多了横向滚动）；底部星星。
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

    BoxWithConstraints(Modifier.fillMaxSize().background(ActivityChrome.Cream)) {
        val s = ActivityChrome.scaleOf(maxHeight.value)
        val pad = (18 * s).dp
        val gap = (14 * s).dp

        Column(Modifier.fillMaxSize().padding(horizontal = pad, vertical = (8 * s).dp)) {
            ActivityTopBar(index = idx, total = rounds.size, onExit = onExit, s = s)

            when {
                done -> Column(
                    Modifier.fillMaxSize(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center,
                ) {
                    Text("🎉", fontSize = (52 * s).sp)
                    Text("全部答对啦！", fontSize = (24 * s).sp, fontWeight = FontWeight.Bold, color = ActivityChrome.DeepGreen)
                    Text(
                        "答对 ${engine.correctCount} 题，作答 ${engine.totalAttempts} 次",
                        fontSize = (15 * s).sp, color = Color(0xFF6D6D6D),
                    )
                    Spacer(Modifier.height((10 * s).dp))
                    StarRow(5, s = s)
                    Spacer(Modifier.height((14 * s).dp))
                    Button(
                        onClick = { onFinished(engine.correctCount, engine.total, engine.firstTryAccuracy, engine.wrongAttempts) },
                        shape = RoundedCornerShape(24.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = ActivityChrome.Sprout),
                    ) { Text("完成", fontSize = (17 * s).sp) }
                }

                round != null -> {
                    // 喇叭 + 提示气泡（固定一行，不随内容变高）
                    Row(
                        Modifier.fillMaxWidth().padding(vertical = (8 * s).dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(gap),
                    ) {
                        Surface(
                            onClick = { round.audio?.let(onPlayAudio) },
                            shape = CircleShape,
                            color = Color.White,
                            shadowElevation = 6.dp,
                            modifier = Modifier.size((74 * s).dp),
                        ) {
                            Box(contentAlignment = Alignment.Center) { Text("🔊", fontSize = (30 * s).sp) }
                        }
                        Surface(
                            shape = RoundedCornerShape((22 * s).dp),
                            color = Color(0xFFFFF4DE),
                            modifier = Modifier.weight(1f),
                        ) {
                            Text(
                                round.promptText?.let { "$title：$it" } ?: title,
                                fontSize = (20 * s).sp,
                                fontWeight = FontWeight.Bold,
                                color = ActivityChrome.Brown,
                                maxLines = 2,
                                modifier = Modifier.padding(horizontal = (20 * s).dp, vertical = (14 * s).dp),
                            )
                        }
                        if (wrongPick != null) {
                            Text("再试一次哦", fontSize = (13 * s).sp, color = Color(0xFFC62828))
                        }
                    }

                    // 选项：一排铺满剩余高度，多了横向滚动
                    BoxWithConstraints(Modifier.fillMaxWidth().weight(1f)) {
                        val n = round.options.size.coerceAtLeast(1)
                        val visible = n.coerceAtMost(4)
                        val byWidth = (maxWidth - gap * (visible - 1)) / visible
                        val side = if (byWidth < maxHeight) byWidth else maxHeight
                        val fits = side * n + gap * (n - 1) <= maxWidth
                        Row(
                            Modifier.fillMaxSize().horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(
                                gap,
                                if (fits) Alignment.CenterHorizontally else Alignment.Start,
                            ),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            round.options.forEach { option ->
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
                                    shape = RoundedCornerShape((20 * s).dp),
                                    color = Color.White,
                                    border = BorderStroke(
                                        width = if (picked) (4 * s).dp else 2.dp,
                                        color = if (picked) Color(0xFF9CCC65) else Color(0xFFEFE6D2),
                                    ),
                                    shadowElevation = 3.dp,
                                    modifier = Modifier.size(side),
                                ) {
                                    Box(Modifier.fillMaxSize().padding((8 * s).dp)) {
                                        AsyncImage(
                                            model = option.image,
                                            contentDescription = option.label ?: option.optionId,
                                            contentScale = ContentScale.Fit,
                                            modifier = Modifier.fillMaxSize().clip(RoundedCornerShape((14 * s).dp)),
                                        )
                                        if (picked) {
                                            Box(
                                                Modifier.align(Alignment.TopEnd).size((32 * s).dp)
                                                    .clip(CircleShape).background(Color(0xFF8BC34A)),
                                                contentAlignment = Alignment.Center,
                                            ) { Text("✓", fontSize = (17 * s).sp, color = Color.White, fontWeight = FontWeight.Bold) }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    Spacer(Modifier.height((6 * s).dp))
                    StarRow(stars, s = s)
                }

                else -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Text("没有可用的题目", fontSize = (17 * s).sp, color = Color(0xFF8D8D8D))
                }
            }
        }
    }
}