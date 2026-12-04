package com.xiaoya.growth.media

import java.util.Locale

/**
 * srt 时间轴整体平移（纯函数，方便单测）。
 *
 * 内容包里的字幕和视频对不上时，平台按 `subtitle_offset_ms` 把每条的
 * `开始 --> 结束` 一起挪，正数延后、负数提前，结果不小于 0。
 */
object SrtShift {

    private val timeRe = Regex("""(\d{1,2}):(\d{2}):(\d{2})[,.](\d{3})""")

    fun shift(srt: String, offsetMs: Long): String = srt.lineSequence().joinToString("\n") { line ->
        if (line.contains("-->")) timeRe.replace(line) { m -> format(parseMs(m) + offsetMs) } else line
    }

    private fun parseMs(m: MatchResult): Long {
        val h = m.groupValues[1].toLong()
        val mi = m.groupValues[2].toLong()
        val s = m.groupValues[3].toLong()
        val ms = m.groupValues[4].toLong()
        return ((h * 60 + mi) * 60 + s) * 1000 + ms
    }

    private fun format(valueMs: Long): String {
        val t = valueMs.coerceAtLeast(0)
        return String.format(
            Locale.US, "%02d:%02d:%02d,%03d",
            t / 3_600_000, (t / 60_000) % 60, (t / 1000) % 60, t % 1000,
        )
    }
}
