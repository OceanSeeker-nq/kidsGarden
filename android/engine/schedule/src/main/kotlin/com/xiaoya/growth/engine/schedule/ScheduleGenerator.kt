package com.xiaoya.growth.engine.schedule

import java.time.LocalDate

/**
 * 排课生成器（P0-c）。
 * SEQUENTIAL：任务按 sort_order 排序，每个学习日分配 tasksPerDay 个，依次落到后续学习日。
 * daysPerWeek < 7 时，取每周 ISO 周的前 N 天为学习日（默认冻结口径，可调）。
 * carry_over 的「未完成任务顺延」由进度引擎在运行时处理，此处生成初始计划。
 */
class ScheduleGenerator {

    fun generate(
        tasks: List<SchedulableTask>,
        config: ScheduleConfig,
        startDate: LocalDate,
    ): List<DayPlan> {
        if (tasks.isEmpty()) return emptyList()
        val ordered = tasks.sortedWith(compareBy({ it.sortOrder }, { it.taskCode }))
        val chunks = ordered.chunked(config.tasksPerDay)
        val plans = mutableListOf<DayPlan>()
        var date = nextActiveDate(startDate, config.daysPerWeek)
        for (chunk in chunks) {
            plans += DayPlan(date, chunk.map { it.taskCode })
            date = nextActiveDate(date.plusDays(1), config.daysPerWeek)
        }
        return plans
    }

    /** 返回 >= from 的第一个学习日。 */
    private fun nextActiveDate(from: LocalDate, daysPerWeek: Int): LocalDate {
        if (daysPerWeek >= 7) return from
        var d = from
        while (d.dayOfWeek.value > daysPerWeek) d = d.plusDays(1)
        return d
    }
}