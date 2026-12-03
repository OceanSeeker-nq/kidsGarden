package com.xiaoya.growth.media

import android.net.Uri
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.MimeTypes
import java.io.File

/**
 * 平台基础服务：视频播放（可选字幕）。
 *
 * 内容包只声明 `video` 与可选 `subtitle` 路径；字幕格式由平台按扩展名识别，
 * 统一以「默认字幕轨」加载，孩子不需要手动开字幕。
 */
object VideoSources {

    fun uriOf(path: String): Uri =
        if (path.contains("://")) Uri.parse(path) else Uri.fromFile(File(path))

    /** srt / vtt / ass 字幕的 MIME，未知按 SubRip 处理。 */
    fun subtitleMime(path: String): String = when (path.substringAfterLast('.', "").lowercase()) {
        "vtt" -> MimeTypes.TEXT_VTT
        "ass", "ssa" -> MimeTypes.TEXT_SSA
        else -> MimeTypes.APPLICATION_SUBRIP
    }

    /** 组装播放项：视频 + 可选默认字幕轨。 */
    fun mediaItem(videoPath: String, subtitlePath: String?): MediaItem {
        val builder = MediaItem.Builder().setUri(uriOf(videoPath))
        if (!subtitlePath.isNullOrBlank()) {
            builder.setSubtitleConfigurations(
                listOf(
                    MediaItem.SubtitleConfiguration.Builder(uriOf(subtitlePath))
                        .setMimeType(subtitleMime(subtitlePath))
                        .setLanguage("zh")
                        .setSelectionFlags(C.SELECTION_FLAG_DEFAULT)
                        .build()
                )
            )
        }
        return builder.build()
    }
}
