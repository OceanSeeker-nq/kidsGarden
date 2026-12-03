package com.xiaoya.growth.activitycomponents

/** 单词卡片条目（资源路径已由宿主解析为可加载模型）。 */
data class VocabItem(
    val itemId: String,
    val word: String,
    val image: String? = null,
    val audio: String? = null,
)

/**
 * vocabulary_card 纯逻辑引擎（完成规则 CARDS_ALL_SEEN）。
 * 与 UI 解耦，便于 JVM 单测；UI 通过 index/isComplete 驱动重组。
 */
class VocabularyCardEngine(private val items: List<VocabItem>) {
    var index: Int = 0
        private set
    private val seen = linkedSetOf<String>()

    val total: Int get() = items.size
    val isComplete: Boolean get() = total > 0 && seen.size >= total

    fun current(): VocabItem? = items.getOrNull(index)

    /** 记录当前卡片已看并推进；返回是否已全部学完。 */
    fun markSeenAndNext(): Boolean {
        current()?.let { seen += it.itemId }
        if (isComplete) return true
        if (index < total - 1) index += 1
        return false
    }
}