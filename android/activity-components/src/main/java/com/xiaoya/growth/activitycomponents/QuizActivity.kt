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
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage

/**
 * quiz（选择题）活动组件，触屏版，**单屏无纵向滚动**。
 * 顶栏题号进度 → 题干（图 + 文字 + 听一遍）→ 选项横排（多了横向滚动）→ 底部反馈/下一题。
 * 每题只能选一次：选完立即显示对错，再点「下一题」继续。
 */
@Composable
fun QuizActivity(
    questions: List<QuizQuestion>,
    minScore: Double = 0.0,
    onPlayAudio: (String) -> Unit,
    onFinished: (correct: Int, total: Int, accuracy: Double) -> Unit = { _, _, _ -> },
    onExit: () -> Unit = {},
) {
    val engine = remember(questions) { QuizEngine(questions, minScore) }
    var idx by remember(questions) { mutableIntStateOf(0) }
    var picked by remember(questions) { mutableStateOf<String?>(null) }
    var done by remember(questions) { mutableStateOf(false) }
    val context = androidx.compose.ui.platform.LocalContext.current
    val q = questions.getOrNull(idx)

    BoxWithConstraints(Modifier.fillMaxSize().background(ActivityChrome.Cream)) {
        val s = ActivityChrome.scaleOf(maxHeight.value)
        val gap = (14 * s).dp

        Column(Modifier.fillMaxSize().padding(horizontal = (18 * s).dp, vertical = (8 * s).dp)) {
            ActivityTopBar(index = idx, total = questions.size, onExit = onExit, s = s)

            when {
                done -> Column(
                    Modifier.fillMaxSize(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center,
                ) {
                    Text("🎉", fontSize = (52 * s).sp)
                    Text("答题完成！", fontSize = (24 * s).sp, fontWeight = FontWeight.Bold, color = ActivityChrome.DeepGreen)
                    Text("答对 ${engine.correctCount} / ${engine.total} 题", fontSize = (16 * s).sp, color = ActivityChrome.Brown)
                    Text(
                        if (engine.isPassed) "通过啦" else "再练一次会更好",
                        fontSize = (14 * s).sp,
                        color = if (engine.isPassed) ActivityChrome.DeepGreen else Color(0xFFC62828),
                    )
                    Spacer(Modifier.height((12 * s).dp))
                    Button(
                        onClick = { onFinished(engine.correctCount, engine.total, engine.accuracy) },
                        shape = RoundedCornerShape(24.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = ActivityChrome.Sprout),
                    ) { Text("完成", fontSize = (17 * s).sp) }
                }

                q != null -> {
                    // 题干：图 + 文字 + 听一遍（一行，固定高度）
                    Row(
                        Modifier.fillMaxWidth().padding(vertical = (8 * s).dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(gap),
                    ) {
                        q.image?.let {
                            AsyncImage(
                                model = it,
                                contentDescription = q.text,
                                contentScale = ContentScale.Fit,
                                modifier = Modifier.size((76 * s).dp).clip(RoundedCornerShape((14 * s).dp)),
                            )
                        }
                        Surface(
                            shape = RoundedCornerShape((22 * s).dp),
                            color = Color(0xFFFFF4DE),
                            modifier = Modifier.weight(1f),
                        ) {
                            Text(
                                q.text,
                                fontSize = (20 * s).sp,
                                fontWeight = FontWeight.Bold,
                                color = ActivityChrome.Brown,
                                maxLines = 2,
                                modifier = Modifier.padding(horizontal = (20 * s).dp, vertical = (14 * s).dp),
                            )
                        }
                        q.audio?.let { audio ->
                            Surface(
                                onClick = { onPlayAudio(audio) },
                                shape = RoundedCornerShape(20.dp),
                                color = Color.White,
                                shadowElevation = 3.dp,
                            ) {
                                Text(
                                    "🔊 听一遍",
                                    fontSize = (14 * s).sp,
                                    color = ActivityChrome.Brown,
                                    modifier = Modifier.padding(horizontal = (14 * s).dp, vertical = (10 * s).dp),
                                )
                            }
                        }
                    }

                    // 选项横排
                    BoxWithConstraints(Modifier.fillMaxWidth().weight(1f)) {
                        val n = q.options.size.coerceAtLeast(1)
                        val visible = n.coerceAtMost(4)
                        val byWidth = (maxWidth - gap * (visible - 1)) / visible
                        val cardW = if (byWidth < maxHeight * 1.2f) byWidth else maxHeight * 1.2f
                        val fits = cardW * n + gap * (n - 1) <= maxWidth
                        Row(
                            Modifier.fillMaxSize().horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(
                                gap,
                                if (fits) Alignment.CenterHorizontally else Alignment.Start,
                            ),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            q.options.forEach { option ->
                                val isPicked = picked == option.optionId
                                val isCorrect = option.optionId == q.correctOptionId
                                val borderColor = when {
                                    picked == null -> Color(0xFFEFE6D2)
                                    isCorrect -> Color(0xFF66BB6A)
                                    isPicked -> Color(0xFFC62828)
                                    else -> Color(0xFFEFE6D2)
                                }
                                Surface(
                                    onClick = {
                                        if (picked != null) return@Surface
                                        picked = option.optionId
                                        engine.answer(option.optionId)
                                        SfxPlayer.play(
                                            context,
                                            if (option.optionId == q.correctOptionId) SfxPlayer.CORRECT else SfxPlayer.WRONG,
                                        )
                                    },
                                    shape = RoundedCornerShape((20 * s).dp),
                                    color = Color.White,
                                    border = BorderStroke(
                                        if (picked != null && (isCorrect || isPicked)) (4 * s).dp else 2.dp,
                                        borderColor,
                                    ),
                                    shadowElevation = 3.dp,
                                    modifier = Modifier.width(cardW).fillMaxSize(),
                                ) {
                                    Column(
                                        Modifier.fillMaxSize().padding((12 * s).dp),
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        verticalArrangement = Arrangement.Center,
                                    ) {
                                        option.image?.let {
                                            AsyncImage(
                                                model = it,
                                                contentDescription = option.text,
                                                contentScale = ContentScale.Fit,
                                                modifier = Modifier.weight(1f).fillMaxWidth(),
                                            )
                                            Spacer(Modifier.height((8 * s).dp))
                                        }
                                        Text(
                                            option.text,
                                            fontSize = (18 * s).sp,
                                            fontWeight = FontWeight.Bold,
                                            color = ActivityChrome.Brown,
                                            maxLines = 2,
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // 底部反馈 + 下一题
                    Row(
                        Modifier.fillMaxWidth().padding(vertical = (6 * s).dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(gap),
                    ) {
                        if (picked != null) {
                            val correctNow = picked == q.correctOptionId
                            Text(
                                if (correctNow) "答对啦！"
                                else "正确答案：${q.options.firstOrNull { it.optionId == q.correctOptionId }?.text ?: "-"}",
                                fontSize = (15 * s).sp,
                                fontWeight = FontWeight.Bold,
                                color = if (correctNow) ActivityChrome.DeepGreen else Color(0xFFC62828),
                                modifier = Modifier.weight(1f),
                                maxLines = 1,
                            )
                            Button(
                                onClick = {
                                    picked = null
                                    if (idx >= questions.size - 1) {
                                        done = true
                                        SfxPlayer.play(context, SfxPlayer.DONE)
                                    } else idx += 1
                                },
                                shape = RoundedCornerShape(22.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = ActivityChrome.Sprout),
                            ) { Text(if (idx >= questions.size - 1) "看结果" else "下一题 ▶", fontSize = (16 * s).sp) }
                        } else {
                            Spacer(Modifier.weight(1f))
                            Text("选一个答案吧", fontSize = (14 * s).sp, color = Color(0xFF9E9E9E))
                            Spacer(Modifier.weight(1f))
                        }
                    }
                }

                else -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Text("没有可用的题目", fontSize = (17 * s).sp, color = Color(0xFF8D8D8D))
                }
            }
        }
    }
}