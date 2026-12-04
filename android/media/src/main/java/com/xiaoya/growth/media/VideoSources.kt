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
    fun mediaItem(
        videoPath: String,
        subtitlePath: String?,
        subtitleOffsetMs: Long = 0L,
        cacheDir: File? = null,
    ): MediaItem {
        val builder = MediaItem.Builder().setUri(uriOf(videoPath))
        // 内容包里的 srt 时间轴和视频对不上时，用 subtitle_offset_ms 整体平移，原文件不动
        val sub = if (!subtitlePath.isNullOrBlank() && subtitleOffsetMs != 0L && cacheDir != null) {
            runCatching { shiftedSubtitle(File(subtitlePath), subtitleOffsetMs, cacheDir).absolutePath }
                .getOrDefault(subtitlePath)
        } else {
            subtitlePath
        }
        if (!sub.isNullOrBlank()) {
            builder.setSubtitleConfigurations(
                listOf(
                    MediaItem.SubtitleConfiguration.Builder(uriOf(sub))
                        .setMimeType(subtitleMime(sub))
                        .setLanguage("zh")
                        .setSelectionFlags(C.SELECTION_FLAG_DEFAULT)
                        .build()
                )
            )
        }
        return builder.build()
    }

    private val timeRe = Regex("""(\d{1,2}):(\d{2}):(\d{2})[,.](\d{3})""")

    /**
     * 把 srt 的全部时间轴整体平移 offsetMs（正数=延后，负数=提前），结果写进 cache 复用。
     * 只处理 srt；解析失败原样返回。
     */
    fun shiftedSubtitle(src: File, offsetMs: Long, cacheDir: File): File {
        if (!src.name.endsWith(".srt", ignoreCase = true)) return src
        val out = File(cacheDir, "sub-${src.nameWithoutExtension}-$offsetMs.srt")
        if (out.exists() && out.length() > 0) return out

        fun shift(m: MatchResult): String {
            val h = m.groupValues[1].toLong()
            val mi = m.groupValues[2].toLong()
            val s = m.groupValues[3].toLong()
            val ms = m.groupValues[4].toLong()
            val t = (((h * 60 + mi) * 60 + s) * 1000 + ms + offsetMs).coerceAtLeast(0)
            return String.format(
                java.util.Locale.US, "%02d:%02d:%02d,%03d",
                t / 3_600_000, (t / 60_000) % 60, (t / 1000) % 60, t % 1000,
            )
        }

        val text = src.readText()
        val shifted = text.lineSequence().joinToString("\n") { line ->
            if (line.contains("-->")) timeRe.replace(line) { shift(it) } else line
        }
        out.writeText(shifted)
        return out
    }
}
