package com.xiaoya.growth.engine.report

import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

/** 学习报告一行：字段与 CSV 列一一对应，格式由本引擎负责，宿主只填数据。 */
data class StudyReportRow(
    /** 孩子名（档案名，家长自己起的） */
    val child: String,
    /** 完成时间（epoch ms） */
    val completedAt: Long,
    /** 任务标题 / 活动标题 */
    val task: String,
    /** 活动类型原文（vocabulary_card / quiz / video_lesson …） */
    val type: String,
    /** 得分展示：`3/4`，无对错的活动给「已完成」 */
    val score: String,
)

/**
 * 学习报告 CSV 生成（与平台无关，纯 JVM，可单测）。
 *
 * 约定（双端一致，也不给 Excel/WPS 添麻烦）：
 * - UTF-8 BOM 开头，双击不乱码；
 * - CRLF 换行；
 * - 列顺序 孩子,日期,任务,类型,得分,时间，日期只有 `yyyy-MM-dd`、时间只有 `HH:mm`；
 * - 含逗号 / 双引号 / 换行的字段按 RFC 4180 加引号并双写引号。
 */
object StudyReportCsv {

    const val BOM = '\uFEFF'

    private val dateFmt = DateTimeFormatter.ofPattern("yyyy-MM-dd")
    private val timeFmt = DateTimeFormatter.ofPattern("HH:mm")

    private const val HEADER = "孩子,日期,任务,类型,得分,时间"

    fun render(rows: List<StudyReportRow>, zone: ZoneId = ZoneId.systemDefault()): String =
        buildString {
            append(BOM)
            append(HEADER).append("\r\n")
            rows.forEach { r ->
                val ts = Instant.ofEpochMilli(r.completedAt).atZone(zone)
                append(
                    listOf(
                        escape(r.child),
                        dateFmt.format(ts),
                        escape(r.task),
                        escape(r.type),
                        escape(r.score),
                        timeFmt.format(ts),
                    ).joinToString(","),
                ).append("\r\n")
            }
        }

    /** 有逗号、双引号或换行时整段加引号，内部双引号双写。 */
    fun escape(value: String): String =
        if (value.any { it == ',' || it == '"' || it == '\n' || it == '\r' }) {
            "\"" + value.replace("\"", "\"\"") + "\""
        } else {
            value
        }

    /** 得分列统一格式：有对错给 `correct/total`，没有给「已完成」。 */
    fun score(correct: Int?, total: Int?): String =
        if (total != null && total > 0) "${correct ?: 0}/$total" else "已完成"
}

/** 活动类型的中文名（家长报告里读得懂的口径，双端共用一份）。 */
object ActivityTypeLabels {
    fun of(type: String?): String = when (type) {
        "vocabulary_card" -> "单词卡"
        "audio_recognition" -> "听音选图"
        "image_choice" -> "看图选图"
        "quiz" -> "小测验"
        "video_lesson" -> "视频课"
        else -> "学习活动"
    }
}
