package com.xiaoya.growth.activitycomponents

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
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
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.PlayerView
import com.xiaoya.growth.media.VideoSources
import kotlinx.coroutines.delay

/**
 * video_lesson 活动组件（手机/平板/TV 通用）。
 *
 * 平台基础服务：ExoPlayer 播放 + 字幕（srt/vtt/ass，默认开启）+ 播放进度上报。
 * 内容侧只需给 `video` 与可选 `subtitle`，完成规则 WATCH_RATIO 由平台判定。
 */
@Composable
fun VideoLessonActivity(
    videoPath: String,
    subtitlePath: String? = null,
    title: String? = null,
    watchRatio: Double = 0.9,
    onFinished: (watchedRatio: Double) -> Unit = {},
) {
    val context = LocalContext.current
    var watched by remember(videoPath) { mutableStateOf(0.0) }
    var error by remember(videoPath) { mutableStateOf<String?>(null) }
    val reached = watched >= watchRatio

    val exoPlayer = remember(videoPath, subtitlePath) {
        ExoPlayer.Builder(context).build().apply {
            repeatMode = Player.REPEAT_MODE_OFF
            setMediaItem(VideoSources.mediaItem(videoPath, subtitlePath))
            prepare()
            playWhenReady = true
        }
    }

    DisposableEffect(exoPlayer) {
        val listener = object : Player.Listener {
            override fun onPlayerError(e: PlaybackException) {
                error = "视频无法播放"
            }
        }
        exoPlayer.addListener(listener)
        onDispose {
            exoPlayer.removeListener(listener)
            exoPlayer.release()
        }
    }

    LaunchedEffect(exoPlayer) {
        while (true) {
            val duration = exoPlayer.duration
            if (duration > 0) {
                val r = (exoPlayer.currentPosition.toDouble() / duration).coerceIn(0.0, 1.0)
                if (r > watched) watched = r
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
            modifier = Modifier.fillMaxWidth().weight(1f),
            factory = { ctx ->
                PlayerView(ctx).apply {
                    player = exoPlayer
                    useController = true
                    setShowSubtitleButton(false)
                    subtitleView?.setFractionalTextSize(0.06f)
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

/** 供宿主解析配置：内容包给相对路径，平台负责转绝对路径。 */
@Suppress("unused")
internal fun mediaItemOf(video: String, subtitle: String?): MediaItem = VideoSources.mediaItem(video, subtitle)
