package com.xiaoya.growth.activitycomponents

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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage

/**
 * vocabulary_card 活动组件（触屏版），**单屏无纵向滚动**：
 * 顶栏进度 → 大词卡（图 + 单词 + 喇叭，占满剩余高度）→ 底部「下一张」。
 * 宿主负责把包内相对路径解析为可加载模型并注入 onPlayAudio。
 */
@Composable
fun VocabularyCardActivity(
    items: List<VocabItem>,
    onPlayAudio: (String) -> Unit,
    onComplete: () -> Unit,
    onExit: () -> Unit = {},
) {
    val engine = remember(items) { VocabularyCardEngine(items) }
    var idx by remember(items) { mutableIntStateOf(0) }
    var done by remember(items) { mutableStateOf(false) }
    val context = androidx.compose.ui.platform.LocalContext.current
    val item = items.getOrNull(idx)

    BoxWithConstraints(Modifier.fillMaxSize().background(ActivityChrome.Cream)) {
        val s = ActivityChrome.scaleOf(maxHeight.value)
        val gap = (14 * s).dp

        Column(Modifier.fillMaxSize().padding(horizontal = (18 * s).dp, vertical = (8 * s).dp)) {
            ActivityTopBar(index = idx, total = items.size, onExit = onExit, s = s)

            when {
                done -> Column(
                    Modifier.fillMaxSize(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center,
                ) {
                    Text("🎉", fontSize = (52 * s).sp)
                    Text("太棒了，全部学完啦！", fontSize = (24 * s).sp, fontWeight = FontWeight.Bold, color = ActivityChrome.DeepGreen)
                    Spacer(Modifier.height((14 * s).dp))
                    Button(
                        onClick = onComplete,
                        shape = RoundedCornerShape(24.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = ActivityChrome.Sprout),
                    ) { Text("完成", fontSize = (17 * s).sp) }
                }

                item != null -> {
                    // 大词卡：左图右词，占满剩余高度
                    Surface(
                        shape = RoundedCornerShape((24 * s).dp),
                        color = Color(0xFFFFE3E0),
                        modifier = Modifier.fillMaxWidth().weight(1f),
                    ) {
                        Row(
                            Modifier.fillMaxSize().padding((16 * s).dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(gap),
                        ) {
                            Box(
                                Modifier.weight(1f).fillMaxSize().clip(RoundedCornerShape((18 * s).dp))
                                    .background(Color.White.copy(alpha = 0.8f)),
                                contentAlignment = Alignment.Center,
                            ) {
                                if (item.image != null) {
                                    AsyncImage(
                                        model = item.image,
                                        contentDescription = item.word,
                                        contentScale = ContentScale.Fit,
                                        modifier = Modifier.fillMaxSize().padding((10 * s).dp),
                                    )
                                } else {
                                    Text("🍎", fontSize = (60 * s).sp)
                                }
                            }
                            Column(
                                Modifier.weight(1f),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy((12 * s).dp),
                            ) {
                                Text(
                                    item.word,
                                    fontSize = (40 * s).sp,
                                    fontWeight = FontWeight.Black,
                                    color = Color(0xFFD84315),
                                    maxLines = 2,
                                    fontFamily = com.xiaoya.growth.brand.XiaoyaFonts.Reading,
                                )
                                item.audio?.let { a ->
                                    Surface(
                                        onClick = { onPlayAudio(a) },
                                        shape = CircleShape,
                                        color = Color.White,
                                        shadowElevation = 5.dp,
                                        modifier = Modifier.size((66 * s).dp),
                                    ) {
                                        Box(contentAlignment = Alignment.Center) { Text("🔊", fontSize = (28 * s).sp) }
                                    }
                                }
                            }
                        }
                    }

                    Row(
                        Modifier.fillMaxWidth().padding(vertical = (8 * s).dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        StarRow(((idx + 1).toFloat() / items.size.coerceAtLeast(1) * 5).toInt().coerceIn(0, 5), s = s, modifier = Modifier.weight(1f))
                        Button(
                            onClick = {
                                val finished = engine.markSeenAndNext()
                                idx = engine.index
                                if (finished) {
                                    done = true
                                    SfxPlayer.play(context, SfxPlayer.DONE)
                                }
                            },
                            shape = RoundedCornerShape(22.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = ActivityChrome.Sprout),
                        ) { Text(if (idx == items.size - 1) "学完啦 ✓" else "下一张 ▶", fontSize = (16 * s).sp) }
                    }
                }

                else -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Text("没有单词卡片", fontSize = (17 * s).sp, color = Color(0xFF8D8D8D))
                }
            }
        }
    }
}