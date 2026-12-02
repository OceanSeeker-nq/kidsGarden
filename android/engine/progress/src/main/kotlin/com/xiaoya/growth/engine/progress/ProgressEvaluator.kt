package com.xiaoya.growth.engine.progress

/**
 * 任务完成度评估（P0-d）。
 * 口径：只统计 required 活动；progress = 已完成 required / 总 required；
 * score = 已完成 required 活动得分均值；完成判定按 completion_rule.type。
 */
class ProgressEvaluator {

    fun evaluate(rule: TaskRule, outcomes: List<ActivityOutcome>): TaskProgressResult {
        val required = outcomes.filter { it.required }
        val total = required.size
        val done = required.count { it.completed }
        val progress = if (total == 0) 1.0 else done.toDouble() / total
        val scores = required.filter { it.completed && it.score != null }.mapNotNull { it.score }
        val score = if (scores.isEmpty()) null else scores.average()

        val completed = when (rule.type) {
            "ALL_REQUIRED" -> done == total
            "ANY_REQUIRED" -> done >= 1
            "THRESHOLD" -> done >= (rule.minCompletedActivities ?: 1)
            "MIN_SCORE" -> done == total && score != null && rule.minScore != null && score >= rule.minScore
            "MANUAL" -> false
            else -> false
        }
        return TaskProgressResult(progress.coerceIn(0.0, 1.0), done, total, score, completed)
    }

    /**
     * 完成率统计：CANCELLED 剔除；SKIPPED 计分母不计分子；COMPLETED 计分子。
     */
    fun completionRate(statuses: List<String>): Double {
        val eligible = statuses.filter { it != "CANCELLED" }
        if (eligible.isEmpty()) return 0.0
        return eligible.count { it == "COMPLETED" }.toDouble() / eligible.size
    }
}