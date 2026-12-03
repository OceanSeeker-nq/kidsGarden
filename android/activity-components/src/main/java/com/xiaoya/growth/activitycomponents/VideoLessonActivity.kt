package com.xiaoya.growth.activitycomponents

import android.widget.MediaController
import android.widget.VideoView
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import kotlinx.coroutines.delay

/**
 * video_lesson 活动组件（手机/平板/TV 通用，基于系统 VideoView，不引入额外播放器依赖）。
 * 完成规则对应契约 WATCH_RATIO：观看比例达到 [watchRatio]（默认 0.9）才允许完成。
 */
@Composable
fun VideoLessonActivity(
    videoPath: String,
    title: String? = null,
    watchRatio: Double = 0.9,
    onFinished: (watchedRatio: Double) -> Unit = {},
) {
    val context = LocalContext.current
    var player by remember(videoPath) { mutableStateOf<VideoView?>(null) }
    var watched by remember(videoPath) { mutableStateOf(0.0) }
    var error by remember(videoPath) { mutableStateOf<String?>(null) }
    val reached = watched >= watchRatio

    LaunchedEffect(videoPath) {
        while (true) {
            val vv = player
            if (vv != null) {
                val duration = runCatching { vv.duration }.getOrDefault(0)
                val position = runCatching { vv.currentPosition }.getOrDefault(0)
                if (duration > 0) {
                    val r = (position.toDouble() / duration).coerceIn(0.0, 1.0)
                    if (r > watched) watched = r
                }
            }
            delay(500)
        }
    }

    Column(
        Modifier.fillMaxSize().padding(20.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Text(
            title ?: "看视频，学一学",
            fontSize = 20.sp, fontWeight = FontWeight.Bold, color = Color(0xFF33691E),
        )

        AndroidView(
            modifier = Modifier.fillMaxWidth().height(360.dp),
            factory = { ctx ->
                VideoView(ctx).apply {
                    setMediaController(MediaController(ctx).also { it.setAnchorView(this) })
                    val uri = if (videoPath.contains("://")) {
                        android.net.Uri.parse(videoPath)
                    } else {
                        android.net.Uri.fromFile(java.io.File(videoPath))
                    }
                    setVideoURI(uri)
                    setOnPreparedListener { mp ->
                        mp.isLooping = false
                        start()
                    }
                    setOnErrorListener { _, _, _ ->
                        error = "视频无法播放"
                        true
                    }
                    player = this
                }
            },
        )

        LinearProgressIndicator(
            progress = { watched.toFloat() },
            modifier = Modifier.fillMaxWidth(),
            color = Color(0xFF7CB342),
            trackColor = Color(0xFFE8F5E9),
        )
        Text(
            "已观看 ${(watched * 100).toInt()}%",
            fontSize = 13.sp, color = Color(0xFF8D8D8D),
        )
        error?.let { Text(it, fontSize = 14.sp, color = Color(0xFFC62828)) }

        Button(
            onClick = {
                SfxPlayer.play(context, SfxPlayer.DONE)
                onFinished(watched)
            },
            enabled = reached || error != null,
        ) { Text(if (reached) "完成" else "看够 ${(watchRatio * 100).toInt()}% 才能完成", fontSize = 16.sp) }
    }
}
