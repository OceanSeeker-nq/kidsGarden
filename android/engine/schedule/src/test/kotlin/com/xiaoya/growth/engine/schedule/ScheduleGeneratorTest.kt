package com.xiaoya.growth.engine.schedule

import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ScheduleGeneratorTest {

    private val gen = ScheduleGenerator()
    private fun tasks(n: Int) = (1..n).map { SchedulableTask("t$it", sortOrder = it) }

    @Test
    fun twoPerDayEveryDay() {
        // 2026-12-02 是周三
        val plans = gen.generate(tasks(5), ScheduleConfig(tasksPerDay = 2, daysPerWeek = 7), LocalDate.of(2026, 12, 2))
        assertEquals(3, plans.size)
        assertEquals(listOf("t1", "t2"), plans[0].taskCodes)
        assertEquals(LocalDate.of(2026, 12, 2), plans[0].date)
        assertEquals(listOf("t3", "t4"), plans[1].taskCodes)
        assertEquals(LocalDate.of(2026, 12, 3), plans[1].date)
        assertEquals(listOf("t5"), plans[2].taskCodes)
        assertEquals(LocalDate.of(2026, 12, 4), plans[2].date)
    }

    @Test
    fun respectsSortOrder() {
        val shuffled = listOf(SchedulableTask("b", 2), SchedulableTask("a", 1), SchedulableTask("c", 3))
        val plans = gen.generate(shuffled, ScheduleConfig(tasksPerDay = 3), LocalDate.of(2026, 12, 2))
        assertEquals(listOf("a", "b", "c"), plans[0].taskCodes)
    }

    @Test
    fun weekdaysOnly() {
        // daysPerWeek=5 → 周一..周五；2026-12-05 是周六，应顺延到 12-07 周一
        val plans = gen.generate(tasks(4), ScheduleConfig(tasksPerDay = 2, daysPerWeek = 5), LocalDate.of(2026, 12, 5))
        assertEquals(LocalDate.of(2026, 12, 7), plans[0].date)
        assertEquals(LocalDate.of(2026, 12, 8), plans[1].date)
    }

    @Test
    fun emptyTasks() {
        assertTrue(gen.generate(emptyList(), ScheduleConfig(), LocalDate.of(2026, 12, 2)).isEmpty())
    }
}