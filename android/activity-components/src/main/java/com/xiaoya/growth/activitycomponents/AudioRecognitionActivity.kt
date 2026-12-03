package com.xiaoya.growth.activitycomponents

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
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
import coil.compose.AsyncImage

/**
 * audio_recognition（听音选图）活动组件，手机/平板触屏版。
 * 宿主解析资源路径并注入 onPlayAudio；答对进入下一轮，答错原地重试。
 */
@Composable
fun AudioRecognitionActivity(
    rounds: List<AudioRound>,
    onPlayAudio: (String) -> Unit,
    onFinished: (correct: Int, total: Int, accuracy: Double, wrongAttempts: Int) -> Unit = { _, _, _, _ -> },
    title: String = "听一听，选出正确的图片",
) {
    val engine = remember(rounds) { AudioRecognitionEngine(rounds) }
    var idx by remember(rounds) { mutableIntStateOf(0) }
    var wrongPick by remember(rounds) { mutableStateOf<String?>(null) }
    var done by remember(rounds) { mutableStateOf(false) }
    val context = androidx.compose.ui.platform.LocalContext.current

    val round = rounds.getOrNull(idx)
    val green = Color(0xFF33691E)
    val cream = Color(0xFFFFFBF0)

    Column(
        Modifier.fillMaxSize().padding(24.dp).verticalScroll(rememberScrollState()),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        when {
            done -> {
                Text("全部答对啦！", fontSize = 26.sp, fontWeight = FontWeight.Bold, color = green)
                Text(
                    "答对 ${engine.correctCount} 题，作答 ${engine.totalAttempts} 次",
                    fontSize = 16.sp, color = Color(0xFF6D6D6D),
                )
                Button(onClick = {
                    onFinished(engine.correctCount, engine.total, engine.firstTryAccuracy, engine.wrongAttempts)
                }) { Text("完成") }
            }

            round != null -> {
                Text(
                    title,
                    fontSize = 20.sp, fontWeight = FontWeight.Bold, color = green,
                )
                round.promptText?.let {
                    Text(it, fontSize = 24.sp, fontWeight = FontWeight.SemiBold, color = Color(0xFF4E342E))
                }
                Text("${idx + 1} / ${rounds.size}", fontSize = 14.sp, color = Color(0xFF8D8D8D))

                round.audio?.let { audio ->
                    Button(
                        onClick = { onPlayAudio(audio) },
                        modifier = Modifier.width(220.dp),
                    ) { Text("再听一次", fontSize = 18.sp) }
                }

                wrongPick?.let {
                    Text("再试一次哦", fontSize = 16.sp, color = Color(0xFFC62828))
                }

                // 2 列选项网格，小屏可滚动
                round.options.chunked(2).forEach { row ->
                    Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                        row.forEach { option ->
                            val picked = wrongPick == option.optionId
                            Card(
                                modifier = Modifier
                                    .size(width = 168.dp, height = 168.dp)
                                    .clickable {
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
                                shape = RoundedCornerShape(20.dp),
                                border = BorderStroke(
                                    width = if (picked) 3.dp else 1.dp,
                                    color = if (picked) Color(0xFFC62828) else Color(0xFFE0E0E0),
                                ),
                                colors = CardDefaults.cardColors(containerColor = cream),
                                elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
                            ) {
                                Column(
                                    Modifier.fillMaxSize().padding(8.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.Center,
                                ) {
                                    AsyncImage(
                                        model = option.image,
                                        contentDescription = option.label ?: option.optionId,
                                        modifier = Modifier.size(120.dp),
                                    )
                                    option.label?.let {
                                        Text(it, fontSize = 16.sp, color = green, fontWeight = FontWeight.Medium)
                                    }
                                }
                            }
                        }
                    }
                }
            }

            else -> Text("没有可用的题目", fontSize = 18.sp, color = Color(0xFF8D8D8D))
        }
    }
}
