package com.xiaoya.growth.feature.tv

/** TV Today 卡片 UI 模型（由 app 层从 DB 投影映射）。 */
data class TvTask(
    val id: String,
    val title: String,
    val status: String,
    val activityType: String?,
    val configJson: String?,
    val progressValue: Double = 0.0,
    val completedRequiredCount: Int = 0,
    val totalRequiredCount: Int = 0,
    /** 顺序推进：前面的学习日还没完成，本任务暂未解锁。 */
    val locked: Boolean = false,
)