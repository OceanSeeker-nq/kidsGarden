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
    /** 已完成但没拿满分：可以「再练一次」（生成 retry_of 实例）。 */
    val retryable: Boolean = false,
    /** 该实例是否为重学实例（指回原任务）。 */
    val isRetry: Boolean = false,
    /** 顺序推进：前面的学习日还没完成，本任务暂未解锁。 */
    val locked: Boolean = false,
)