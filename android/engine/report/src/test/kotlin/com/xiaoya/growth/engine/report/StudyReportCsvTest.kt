package com.xiaoya.growth.engine.report

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDateTime
import java.time.ZoneId

class StudyReportCsvTest {

    private val shanghai = ZoneId.of("Asia/Shanghai")

    /** 2026-12-04 09:05:00 上海时间 */
    private val ts = LocalDateTime.of(2026, 12, 4, 9, 5).atZone(shanghai).toInstant().toEpochMilli()

    private fun row(
        child: String = "小明",
        at: Long = ts,
        task: String = "字母歌",
        type: String = "video_lesson",
        score: String = "已完成",
    ) = StudyReportRow(child, at, task, type, score)

    @Test
    fun `表头带 BOM 且用 CRLF`() {
        val csv = StudyReportCsv.render(emptyList(), shanghai)
        assertTrue("首字符必须是 BOM", csv.startsWith("\uFEFF"))
        assertEquals("\uFEFF孩子,日期,任务,类型,得分,时间\r\n", csv)
    }

    @Test
    fun `日期与时间分开两列`() {
        val csv = StudyReportCsv.render(listOf(row()), shanghai)
        val line = csv.split("\r\n")[1]
        assertEquals("小明,2026-12-04,字母歌,video_lesson,已完成,09:05", line)
    }

    @Test
    fun `逗号引号换行都做转义`() {
        // 半角逗号才是 CSV 分隔符，必须整段加引号；全角「，」不影响
        val csv = StudyReportCsv.render(
            listOf(row(task = "认一认,说一说", child = "小\"明")),
            shanghai,
        )
        val line = csv.split("\r\n")[1]
        assertTrue(line.startsWith("\"小\"\"明\",2026-12-04,\"认一认,说一说\""))
        assertEquals("\"含\n换行\"", StudyReportCsv.escape("含\n换行"))
        assertEquals("全角，不用转义", StudyReportCsv.escape("全角，不用转义"))
    }

    @Test
    fun `得分列有对错给分数，没对错给已完成`() {
        assertEquals("3/4", StudyReportCsv.score(3, 4))
        assertEquals("0/4", StudyReportCsv.score(null, 4))
        assertEquals("已完成", StudyReportCsv.score(1, 0))
        assertEquals("已完成", StudyReportCsv.score(null, null))
    }

    @Test
    fun `多行顺序保持不变`() {
        val csv = StudyReportCsv.render(
            listOf(row(task = "第一项"), row(task = "第二项")),
            shanghai,
        )
        val lines = csv.trimEnd().split("\r\n")
        assertEquals(3, lines.size)
        assertTrue(lines[1].contains("第一项"))
        assertTrue(lines[2].contains("第二项"))
    }

    @Test
    fun `活动类型有中文名`() {
        assertEquals("视频课", ActivityTypeLabels.of("video_lesson"))
        assertEquals("听音选图", ActivityTypeLabels.of("audio_recognition"))
        assertEquals("学习活动", ActivityTypeLabels.of(null))
        assertEquals("学习活动", ActivityTypeLabels.of("unknown_future_type"))
    }
}
