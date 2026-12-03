package com.xiaoya.growth.activitycomponents

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.OutlinedButton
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
 * quiz（选择题）活动组件，手机/平板触屏版。
 * 每题只能选一次：选完立即显示对错，再点"下一题"继续；全部答完显示得分。
 */
@Composable
fun QuizActivity(
    questions: List<QuizQuestion>,
    minScore: Double = 0.0,
    onPlayAudio: (String) -> Unit,
    onFinished: (correct: Int, total: Int, accuracy: Double) -> Unit = { _, _, _ -> },
) {
    val engine = remember(questions) { QuizEngine(questions, minScore) }
    var idx by remember(questions) { mutableIntStateOf(0) }
    var picked by remember(questions) { mutableStateOf<String?>(null) }
    var done by remember(questions) { mutableStateOf(false) }
    val context = androidx.compose.ui.platform.LocalContext.current

    val green = Color(0xFF33691E)
    val cream = Color(0xFFFFFBF0)
    val q = questions.getOrNull(idx)

    Column(
        Modifier.fillMaxSize().padding(24.dp).verticalScroll(rememberScrollState()),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        when {
            done -> {
                Text("答题完成！", fontSize = 26.sp, fontWeight = FontWeight.Bold, color = green)
                Text(
                    "答对 ${engine.correctCount} / ${engine.total} 题",
                    fontSize = 18.sp, color = Color(0xFF4E342E),
                )
                Text(
                    if (engine.isPassed) "通过啦" else "再练一次会更好",
                    fontSize = 16.sp,
                    color = if (engine.isPassed) green else Color(0xFFC62828),
                )
                Button(onClick = { onFinished(engine.correctCount, engine.total, engine.accuracy) }) {
                    Text("完成")
                }
            }

            q != null -> {
                Text("${idx + 1} / ${questions.size}", fontSize = 14.sp, color = Color(0xFF8D8D8D))
                Text(q.text, fontSize = 24.sp, fontWeight = FontWeight.Bold, color = green)
                q.image?.let {
                    AsyncImage(model = it, contentDescription = q.text, modifier = Modifier.size(180.dp))
                }
                q.audio?.let { audio ->
                    OutlinedButton(onClick = { onPlayAudio(audio) }) { Text("听一遍") }
                }

                q.options.forEach { option ->
                    val isPicked = picked == option.optionId
                    val isCorrect = option.optionId == q.correctOptionId
                    val borderColor = when {
                        picked == null -> Color(0xFFE0E0E0)
                        isCorrect -> Color(0xFF66BB6A)
                        isPicked -> Color(0xFFC62828)
                        else -> Color(0xFFE0E0E0)
                    }
                    Card(
                        modifier = Modifier
                            .fillMaxWidth(0.8f)
                            .clickable {
                                if (picked != null) return@clickable
                                picked = option.optionId
                                engine.answer(option.optionId)
                                SfxPlayer.play(
                                    context,
                                    if (option.optionId == q.correctOptionId) SfxPlayer.CORRECT else SfxPlayer.WRONG,
                                )
                            },
                        shape = RoundedCornerShape(18.dp),
                        border = BorderStroke(if (picked != null && (isCorrect || isPicked)) 3.dp else 1.dp, borderColor),
                        colors = CardDefaults.cardColors(containerColor = cream),
                        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
                    ) {
                        Row(
                            Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            option.image?.let {
                                AsyncImage(model = it, contentDescription = option.text, modifier = Modifier.size(56.dp))
                            }
                            Text(option.text, fontSize = 20.sp, color = Color(0xFF4E342E))
                        }
                    }
                }

                if (picked != null) {
                    val correctNow = picked == q.correctOptionId
                    Text(
                        if (correctNow) "答对啦！" else "正确答案：${q.options.firstOrNull { it.optionId == q.correctOptionId }?.text ?: "-"}",
                        fontSize = 16.sp,
                        color = if (correctNow) green else Color(0xFFC62828),
                    )
                    Button(onClick = {
                        picked = null
                        if (idx >= questions.size - 1) {
                            done = true
                            SfxPlayer.play(context, SfxPlayer.DONE)
                        } else {
                            idx += 1
                        }
                    }) { Text(if (idx >= questions.size - 1) "看结果" else "下一题") }
                }
            }

            else -> Text("没有可用的题目", fontSize = 18.sp, color = Color(0xFF8D8D8D))
        }
    }
}
