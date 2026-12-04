package com.xiaoya.growth.media

import org.junit.Assert.assertEquals
import org.junit.Test

class SrtShiftTest {

    private val sample = """
        1
        00:00:00,600 --> 00:00:04,200
        A - B - C

        2
        00:00:14,600 --> 00:00:18,400
        Now I know my A B Cs
    """.trimIndent()

    @Test
    fun `延后时两条时间轴一起挪`() {
        val out = SrtShift.shift(sample, 1_200)
        assertEquals(true, out.contains("00:00:01,800 --> 00:00:05,400"))
        assertEquals(true, out.contains("00:00:15,800 --> 00:00:19,600"))
    }

    @Test
    fun `提前时不会出现负数时间`() {
        val out = SrtShift.shift(sample, -2_000)
        // 0.6s - 2s 被夹到 0；4.2s - 2s = 2.2s
        assertEquals(true, out.contains("00:00:00,000 --> 00:00:02,200"))
        // 时间轴里不能出现负号（正文里的连字符不算）
        assertEquals(false, out.contains("-00:"))
    }

    @Test
    fun `偏移为 0 时原样返回`() {
        assertEquals(sample, SrtShift.shift(sample, 0))
    }

    @Test
    fun `正文和时间轴之外的行不动`() {
        val out = SrtShift.shift(sample, 1_000)
        assertEquals(true, out.contains("Now I know my A B Cs"))
        assertEquals(true, out.contains("00:00:01,600 --> 00:00:05,200"))
    }

    @Test
    fun `跨小时也能正确进位`() {
        val srt = "1\n01:59:59,900 --> 02:00:00,100\nx"
        val out = SrtShift.shift(srt, 200)
        assertEquals(true, out.contains("02:00:00,100 --> 02:00:00,300"))
    }
}
