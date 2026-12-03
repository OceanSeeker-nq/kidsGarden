package com.xiaoya.growth.activitycomponents

/** 选择题的一个选项（以文字为主，可选配图）。 */
data class QuizOption(
    val optionId: String,
    val text: String,
    val image: String? = null,
)

/** 一道选择题。 */
data class QuizQuestion(
    val questionId: String,
    val text: String,
    val image: String? = null,
    val audio: String? = null,
    val options: List<QuizOption>,
    val correctOptionId: String,
)

/** 单题作答结果。 */
enum class QuizAnswer {
    /** 答对，已进入下一题。 */
    CORRECT,

    /** 答错，已记录并进入下一题（一次性作答，不重试）。 */
    WRONG,

    /** 答完最后一题。 */
    FINISHED,

    /** 没有可用题目。 */
    NO_QUESTION,
}

/**
 * quiz（选择题）纯逻辑引擎。
 * 与 rounds 类活动不同，每道题只作答一次，答错也推进；完成条件为全部题目作答完毕，
 * 是否达标由 isPassed（默认 minScore = 0，即对应契约 MIN_SCORE 的 min_score 口径）判断。
 */
class QuizEngine(
    private val questions: List<QuizQuestion>,
    private val minScore: Double = 0.0,
) {
    var index: Int = 0
        private set

    /** 每题的选择（questionId -> optionId），用于结果落库。 */
    val answers: MutableMap<String, String> = linkedMapOf()

    var correctCount: Int = 0
        private set

    val total: Int get() = questions.size
    val answeredCount: Int get() = answers.size
    val isComplete: Boolean get() = total > 0 && answers.size >= total
    val accuracy: Double get() = if (total == 0) 0.0 else correctCount.toDouble() / total
    val isPassed: Boolean get() = isComplete && accuracy >= minScore

    fun current(): QuizQuestion? = questions.getOrNull(index)

    fun answer(optionId: String): QuizAnswer {
        val q = current() ?: return QuizAnswer.NO_QUESTION
        if (answers.containsKey(q.questionId)) return QuizAnswer.NO_QUESTION
        answers[q.questionId] = optionId
        val correct = optionId == q.correctOptionId
        if (correct) correctCount += 1
        if (isComplete) return QuizAnswer.FINISHED
        if (index < total - 1) index += 1
        return if (correct) QuizAnswer.CORRECT else QuizAnswer.WRONG
    }
}
