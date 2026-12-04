package com.xiaoya.growth.activitycomponents

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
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
    /** 字幕整体平移（毫秒，正数=字幕延后）。内容包用 `subtitle_offset_ms` 声明。 */
    subtitleOffsetMs: Long = 0L,
    onFinished: (watchedRatio: Double) -> Unit = {},
    onExit: () -> Unit = {},
) {
    val context = LocalContext.current
    var watched by remember(videoPath) { mutableStateOf(0.0) }
    var error by remember(videoPath) { mutableStateOf<String?>(null) }
    var buffering by remember(videoPath) { mutableStateOf(true) }
    val reached = watched >= watchRatio

    val exoPlayer = remember(videoPath, subtitlePath, subtitleOffsetMs) {
        ExoPlayer.Builder(context).build().apply {
            repeatMode = Player.REPEAT_MODE_OFF
            setMediaItem(VideoSources.mediaItem(videoPath, subtitlePath, subtitleOffsetMs, context.cacheDir))
            prepare()
            playWhenReady = true
        }
    }

    DisposableEffect(exoPlayer) {
        val listener = object : Player.Listener {
            override fun onPlayerError(e: PlaybackException) {
                error = "视频无法播放"
                buffering = false
            }

            override fun onPlaybackStateChanged(playbackState: Int) {
                // 缓冲中显示品牌动效；READY/ENDED 就收起来
                buffering = playbackState == Player.STATE_BUFFERING ||
                    (playbackState == Player.STATE_IDLE && error == null)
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

    androidx.compose.foundation.layout.BoxWithConstraints(
        Modifier.fillMaxSize().background(ActivityChrome.Cream)
    ) {
        val s = ActivityChrome.scaleOf(maxHeight.value)
        Column(
            Modifier.fillMaxSize().padding(horizontal = (18 * s).dp, vertical = (8 * s).dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy((8 * s).dp),
        ) {
            androidx.compose.foundation.layout.Row(
                Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy((14 * s).dp),
            ) {
                androidx.compose.material3.Surface(
                    onClick = onExit,
                    shape = androidx.compose.foundation.shape.CircleShape,
                    color = Color.White,
                    shadowElevation = 3.dp,
                    modifier = Modifier.size((46 * s).dp),
                ) {
                    androidx.compose.foundation.layout.Box(contentAlignment = Alignment.Center) {
                        Text("←", fontSize = (21 * s).sp, color = ActivityChrome.Brown, fontWeight = FontWeight.Bold)
                    }
                }
                Text(
                    title ?: "看视频，学一学",
                    fontSize = (20 * s).sp, fontWeight = FontWeight.Bold, color = ActivityChrome.DeepGreen,
                    modifier = Modifier.weight(1f), maxLines = 1,
                )
                Text("已观看 ${(watched * 100).toInt()}%", fontSize = (13 * s).sp, color = Color(0xFF8D8D8D))
            }

            androidx.compose.foundation.layout.Box(
                Modifier.fillMaxWidth().weight(1f),
                contentAlignment = Alignment.Center,
            ) {
                AndroidView(
                    modifier = Modifier.fillMaxSize(),
                    factory = { ctx ->
                        PlayerView(ctx).apply {
                            player = exoPlayer
                            useController = true
                            setShowSubtitleButton(false)
                            subtitleView?.setFractionalTextSize(0.06f)
                        }
                    },
                )
                // 资源加载（视频缓冲）统一用品牌 Lottie 动效：居中、大小随屏幕比例走
                if (buffering) {
                    com.xiaoya.growth.brand.BrandLoading(
                        size = ((140 * s).coerceIn(72f, 160f)).dp,
                        label = "准备中…",
                    )
                }
            }

            LinearProgressIndicator(
                progress = { watched.toFloat() },
                modifier = Modifier.fillMaxWidth(),
                color = ActivityChrome.Sprout,
                trackColor = Color(0xFFE8F5E9),
            )
            error?.let { Text(it, fontSize = (13 * s).sp, color = Color(0xFFC62828)) }

            Button(
                onClick = {
                    SfxPlayer.play(context, SfxPlayer.DONE)
                    onFinished(watched)
                },
                enabled = reached || error != null,
                shape = androidx.compose.foundation.shape.RoundedCornerShape(22.dp),
                colors = androidx.compose.material3.ButtonDefaults.buttonColors(containerColor = ActivityChrome.Sprout),
            ) { Text(if (reached) "完成 ✓" else "看够 ${(watchRatio * 100).toInt()}% 才能完成", fontSize = (16 * s).sp) }
        }
    }
}

/** 供宿主解析配置：内容包给相对路径，平台负责转绝对路径。 */
@Suppress("unused")
internal fun mediaItemOf(video: String, subtitle: String?): MediaItem = VideoSources.mediaItem(video, subtitle)
