package com.xiaoya.growth.feature.tablet

/** Today 数据驱动任务卡片 UI 模型（由 app 层从 DB 投影映射）。 */
data class TodayTask(
    val id: String,
    val title: String,
    val status: String,
    val activityType: String?,
    val configJson: String?,
    val progressValue: Double = 0.0,
    val completedRequiredCount: Int = 0,
    val totalRequiredCount: Int = 0,
)