package com.xiaoya.growth.engine.schedule

import java.time.LocalDate

/** 排课输入/输出模型（开发规格 2.5：每学习日任务数、每周学习天数、SEQUENTIAL、carry_over）。 */

data class SchedulableTask(
    val taskCode: String,
    val sortOrder: Int,
    val required: Boolean = true,
    val estimatedDurationSeconds: Int? = null,
)

data class ScheduleConfig(
    val tasksPerDay: Int = 2,
    val daysPerWeek: Int = 7,
    val mode: String = "SEQUENTIAL",
    val carryOver: Boolean = true,
) {
    init {
        require(tasksPerDay >= 1) { "tasksPerDay 必须 >= 1" }
        require(daysPerWeek in 1..7) { "daysPerWeek 必须 1..7" }
    }
}

data class DayPlan(
    val date: LocalDate,
    val taskCodes: List<String>,
)