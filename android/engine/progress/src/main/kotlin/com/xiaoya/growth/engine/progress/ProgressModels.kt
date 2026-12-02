package com.xiaoya.growth.engine.progress

/** 进度/统计模型（开发规格 2.5 口径）。 */

data class ActivityOutcome(
    val activityCode: String,
    val required: Boolean,
    val completed: Boolean,
    val score: Double? = null,
)

data class TaskRule(
    val type: String,
    val ruleVersion: Int = 1,
    val minCompletedActivities: Int? = null,
    val minScore: Double? = null,
)

data class TaskProgressResult(
    val progressValue: Double,
    val completedRequiredCount: Int,
    val totalRequiredCount: Int,
    val score: Double?,
    val completed: Boolean,
)