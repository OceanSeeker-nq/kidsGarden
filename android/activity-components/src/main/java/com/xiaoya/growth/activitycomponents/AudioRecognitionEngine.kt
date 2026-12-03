package com.xiaoya.growth.activitycomponents

/** 听音选图的一个选项（图片已由宿主解析为可加载模型）。 */
data class AudioOption(
    val optionId: String,
    val image: String? = null,
    val label: String? = null,
)

/** 听音选图的一轮：播放 audio，从 options 中选出 correctOptionId。 */
data class AudioRound(
    val roundId: String,
    val audio: String? = null,
    val options: List<AudioOption>,
    val correctOptionId: String,
    /** 题干文字（image_choice 用 prompt_text 注入；audio_recognition 通常为 null）。 */
    val promptText: String? = null,
)

/** 作答结果。 */
enum class AudioAnswer {
    /** 答对，还有下一轮。 */
    ADVANCED,

    /** 答对且已是最后一轮，全部完成。 */
    FINISHED,

    /** 答错，停留在本轮可重试。 */
    WRONG,

    /** 没有可用轮次。 */
    NO_ROUND,
}

/**
 * audio_recognition（听音选图）纯逻辑引擎。
 * 完成规则对应契约 ROUNDS_ALL_ANSWERED：每一轮都至少答对一次即完成；
 * 答错可重试，accuracy 用于 MIN_SCORE 类评分口径（答对轮次 / 总作答次数）。
 */
class AudioRecognitionEngine(private val rounds: List<AudioRound>) {
    var index: Int = 0
        private set

    private val solved = linkedSetOf<String>()

    /** 累计答错次数，供家长端/事件上报参考。 */
    var wrongAttempts: Int = 0
        private set

    /** 累计作答次数（含答错）。 */
    var totalAttempts: Int = 0
        private set

    val total: Int get() = rounds.size
    val correctCount: Int get() = solved.size
    val isComplete: Boolean get() = total > 0 && solved.size >= total

    /** 一次答对即满分口径：全部轮次答对且没有答错。 */
    val firstTryAccuracy: Double
        get() = when {
            total == 0 -> 0.0
            wrongAttempts > 0 -> solved.size.toDouble() / totalAttempts
            else -> 1.0
        }

    fun current(): AudioRound? = rounds.getOrNull(index)

    fun answer(optionId: String): AudioAnswer {
        val round = current() ?: return AudioAnswer.NO_ROUND
        totalAttempts += 1
        if (optionId != round.correctOptionId) {
            wrongAttempts += 1
            return AudioAnswer.WRONG
        }
        solved += round.roundId
        if (isComplete) return AudioAnswer.FINISHED
        if (index < total - 1) index += 1
        return AudioAnswer.ADVANCED
    }
}
