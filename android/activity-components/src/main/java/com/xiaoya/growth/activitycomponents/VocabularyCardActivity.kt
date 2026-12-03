package com.xiaoya.growth.activitycomponents

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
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
 * vocabulary_card 活动组件（手机/平板触屏版）。
 * 宿主负责把包内相对路径解析为可加载模型并注入 onPlayAudio；组件只关心展示与推进。
 */
@Composable
fun VocabularyCardActivity(
    items: List<VocabItem>,
    onPlayAudio: (String) -> Unit,
    onComplete: () -> Unit,
) {
    val engine = remember(items) { VocabularyCardEngine(items) }
    var idx by remember(items) { mutableIntStateOf(0) }
    var done by remember(items) { mutableStateOf(false) }
    val context = androidx.compose.ui.platform.LocalContext.current
    val item = items.getOrNull(idx)

    Column(
        Modifier.fillMaxSize().padding(24.dp).verticalScroll(rememberScrollState()),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        when {
            done -> {
                Text("太棒了，全部学完啦！", fontSize = 26.sp, fontWeight = FontWeight.Bold, color = Color(0xFF33691E))
                Button(onClick = onComplete) { Text("完成") }
            }
            item != null -> {
                item.image?.let {
                    AsyncImage(model = it, contentDescription = item.word, modifier = Modifier.size(200.dp))
                }
                Text(item.word, fontSize = 32.sp, fontWeight = FontWeight.Bold, color = Color(0xFF33691E))
                Text("${idx + 1} / ${items.size}", fontSize = 14.sp, color = Color(0xFF8D8D8D))
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    item.audio?.let { a -> Button(onClick = { onPlayAudio(a) }) { Text("听发音") } }
                    Button(onClick = {
                        val finished = engine.markSeenAndNext()
                        idx = engine.index
                        if (finished) {
                            done = true
                            SfxPlayer.play(context, SfxPlayer.DONE)
                        }
                    }) { Text(if (idx == items.size - 1) "学完啦" else "下一张") }
                }
            }
            else -> Text("没有单词卡片", fontSize = 18.sp, color = Color(0xFF8D8D8D))
        }
    }
}