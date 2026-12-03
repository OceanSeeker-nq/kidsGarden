package com.xiaoya.growth.data

import com.xiaoya.growth.core.database.XiaoyaDatabase
import com.xiaoya.growth.core.database.entity.TaskProgress
import com.xiaoya.growth.engine.progress.ProgressEvaluator

/**
 * 任务进度回写：按任务绑定的 required 活动数计算完成度，写 task_progress 并同步任务实例状态。
 * 学习事实（ActivitySession/ActivityResult）后续再补，先保证进度闭环可见。
 */
class ProgressRecorder(
    private val db: XiaoyaDatabase,
    private val evaluator: ProgressEvaluator = ProgressEvaluator(),
) {
    suspend fun recordCompletion(taskInstanceId: String, completedActivities: Int = 1, now: Long = System.currentTimeMillis()) {
        val inst = db.learningDao().getTaskInstance(taskInstanceId) ?: return
        val bindings = db.curriculumDao().listBindings(inst.taskDefinitionId)
        val requiredCount = bindings.count { it.required }.let { if (it == 0) bindings.size else it }
        val total = if (requiredCount == 0) 1 else requiredCount
        val done = completedActivities.coerceIn(0, total)
        val progress = done.toDouble() / total
        val completed = done >= total

        db.learningDao().upsertProgress(
            TaskProgress(
                taskInstanceId = taskInstanceId,
                progressValue = progress,
                completedRequiredCount = done,
                totalRequiredCount = total,
                score = null,
                totalActiveDurationMs = 0,
                completionStatus = if (completed) "COMPLETED" else "IN_PROGRESS",
                completedAt = if (completed) now else null,
                updatedAt = now,
            )
        )
        db.learningDao().updateTaskInstance(
            inst.copy(
                status = if (completed) "COMPLETED" else "IN_PROGRESS",
                completedAt = if (completed) now else inst.completedAt,
                updatedAt = now,
            )
        )
    }

    /** 今日完成率（CANCELLED 剔除 / SKIPPED 计分母不计分子）。 */
    suspend fun todayCompletionRate(profileId: String, date: String): Double =
        evaluator.completionRate(db.learningDao().listInstancesForDate(profileId, date).map { it.status })
}