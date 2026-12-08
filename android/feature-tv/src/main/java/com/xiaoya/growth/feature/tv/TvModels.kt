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
    /** 卡面插画：由 app 层从活动 config 里解析出的第一张图。 */
    val coverPath: String? = null,
    /** 所属资源包（一张模块卡 = 一个包）。 */
    val packageCode: String? = null,
    val packageName: String? = null,
    /** 探索页的试玩项：不计入今日进度；家长开了「自由练习记录」时写一条 FREEPLAY 结果。 */
    val freePlay: Boolean = false,
    /** 活动定义主键：自由练习要按它落结果行。 */
    val activityDefinitionId: String? = null,
)

/** TV 孩子切换项：profileId 是真正要切换的档案 id。 */
data class TvChildUi(
    val childId: String,
    val profileId: String,
    val name: String,
)

/** TV 模块卡：一个资源包一张卡，卡内是包里的任务。 */
data class TvModule(
    val code: String,
    val name: String,
    val accent: androidx.compose.ui.graphics.Color,
    val coverPath: String?,
    val primary: String,
    val secondary: String,
    val tasks: List<TvTask>,
) {
    val total: Int get() = tasks.size
    val done: Int get() = tasks.count { it.status == "COMPLETED" }
    val locked: Boolean get() = tasks.isNotEmpty() && tasks.all { it.locked }
    val next: TvTask? get() = tasks.firstOrNull { !it.locked && it.status != "COMPLETED" }
}

/** TV 卡位：一种活动形态一张卡，配色与图标由平台固定，内容只填数据。 */
data class TvGroup(
    val type: String,
    val label: String,
    val desc: String,
    val emoji: String,
    val tasks: List<TvTask>,
    val coverPath: String?,
) {
    val total: Int get() = tasks.size
    val allDone: Boolean get() = total > 0 && tasks.all { it.status == "COMPLETED" }
    val locked: Boolean get() = tasks.isNotEmpty() && tasks.all { it.locked }
    val next: TvTask? get() = tasks.firstOrNull { !it.locked && it.status != "COMPLETED" }
}

object TvStyles {
    private val all = listOf(
        TvGroup("video_lesson", "看动画", "有趣的动画，开启今天的学习", "🎬", emptyList(), null),
        TvGroup("audio_recognition", "磨耳朵", "听一听，磨出好语感", "🎧", emptyList(), null),
        TvGroup("vocabulary_card", "认一认", "看图认词，积累更多词汇", "🍎", emptyList(), null),
        TvGroup("image_choice", "找一找", "看清题目，找到正确答案", "🔍", emptyList(), null),
        TvGroup("quiz", "小测验", "来挑战一下，看看学会了多少", "⭐", emptyList(), null),
    )

    val order: List<String> = all.map { it.type }

    fun of(type: String?): TvGroup = all.firstOrNull { it.type == type } ?: all[2]
}