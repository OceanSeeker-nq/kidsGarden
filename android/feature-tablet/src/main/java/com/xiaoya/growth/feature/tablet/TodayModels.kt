package com.xiaoya.growth.feature.tablet

import androidx.compose.ui.graphics.Color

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
    /** 卡位插画：取该活动 config 里的第一张图/封面，平台负责等比裁切。 */
    val coverPath: String? = null,
    /** 所属资源包：首页以「包 = 模块」聚合卡片。 */
    val packageCode: String? = null,
    val packageName: String? = null,
)

/**
 * 平台固定卡位：一种活动形态一张卡。
 * 一个内容包放几条同类型任务都行，卡面只显示「共几条 / 已完成几条」。
 */
data class TodayGroup(
    val type: String,
    val label: String,
    val accent: Color,
    val surface: Color,
    val emoji: String,
    val tasks: List<TodayTask>,
    val coverPath: String?,
) {
    val total: Int get() = tasks.size
    val done: Int get() = tasks.count { it.status == "COMPLETED" }
    val allDone: Boolean get() = total > 0 && done == total
    val locked: Boolean get() = tasks.isNotEmpty() && tasks.all { it.locked }
    /** 下一件该做的事：优先可用的未完成任务。 */
    val next: TodayTask? get() = tasks.firstOrNull { !it.locked && it.status != "COMPLETED" }
}

/** 发现页条目：一个已装资源包的浏览卡（内容由包决定，平台只排版）。 */
data class DiscoverPack(
    val packageName: String,
    val packageCode: String,
    val version: String,
    val coverPath: String?,
    val taskCount: Int = 0,
    /** 包内活动：点开即可试玩，不依赖排课。 */
    val activities: List<DiscoverActivity> = emptyList(),
) {
    val cover: String? get() = coverPath ?: activities.firstNotNullOfOrNull { it.coverPath }
}

/** 包内一个可试玩的活动（平台只管按类型渲染，内容全在 configJson 里）。 */
data class DiscoverActivity(
    val code: String,
    val activityType: String,
    val title: String,
    val configJson: String,
    val coverPath: String? = null,
    /** 活动定义主键：自由练习要按它落结果行，家长端学习记录才查得到。 */
    val activityDefinitionId: String = "",
) {
    val emoji: String get() = ActivityStyles.emojiOf(activityType)
    val typeLabel: String get() = ActivityStyles.labelOf(activityType)
}

/** 平台固定卡位顺序与配色（固定，内容不可改）。 */
object ActivityStyles {
    private val all = listOf(
        TodayGroup("video_lesson", "看动画", Color(0xFF558B2F), Color(0xFFE8F5D6), "🎬", emptyList(), null),
        TodayGroup("audio_recognition", "磨耳朵", Color(0xFFE65100), Color(0xFFFFF0DC), "🎧", emptyList(), null),
        TodayGroup("vocabulary_card", "认单词", Color(0xFFD84315), Color(0xFFFFE3E0), "🍎", emptyList(), null),
        TodayGroup("image_choice", "找一找", Color(0xFF00695C), Color(0xFFDDF3EE), "🔍", emptyList(), null),
        TodayGroup("quiz", "小测验", Color(0xFF1565C0), Color(0xFFDFF0FF), "⭐", emptyList(), null),
    )

    val order: List<String> = all.map { it.type }

    fun of(type: String?): TodayGroup =
        all.firstOrNull { it.type == type } ?: all[2]

    fun labelOf(type: String?): String = of(type).label
    fun emojiOf(type: String?): String = of(type).emoji
}
