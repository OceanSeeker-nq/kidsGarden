package com.xiaoya.growth.data

import com.xiaoya.growth.core.database.XiaoyaDatabase
import com.xiaoya.growth.core.database.entity.TaskProgress
import com.xiaoya.growth.engine.progress.ProgressEvaluator

/**
 * 任务进度回写：按任务绑定的 required 活动数计算完成度，写 task_progress 并同步任务实例状态，
 * 同时落 TASK_STARTED / TASK_COMPLETED 事件（统计与审计都读事件流）。
 */
class ProgressRecorder(
    private val db: XiaoyaDatabase,
    private val evaluator: ProgressEvaluator = ProgressEvaluator(),
) {

    private val events = EventRecorder(db)

    /** 进入任务：实例置 IN_PROGRESS 并记 TASK_STARTED（重复进入只更新状态，事件只记首次）。 */
    suspend fun recordStart(taskInstanceId: String, now: Long = System.currentTimeMillis()) {
        val inst = db.learningDao().getTaskInstance(taskInstanceId) ?: return
        if (inst.status == "COMPLETED") return
        if (inst.status != "IN_PROGRESS") {
            db.learningDao().updateTaskInstance(
                inst.copy(status = "IN_PROGRESS", startedAt = inst.startedAt ?: now, updatedAt = now)
            )
            events.record(
                profileId = inst.profileId,
                eventType = EventRecorder.TASK_STARTED,
                aggregateType = "task_instance",
                aggregateId = taskInstanceId,
                taskInstanceId = taskInstanceId,
                payloadJson = "{\"started_at\":${inst.startedAt ?: now}}",
                now = now,
            )
        }
    }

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
        if (completed && inst.status != "COMPLETED") {
            val rule = db.curriculumDao().getTaskDefinition(inst.taskDefinitionId)?.completionRuleJson
            val ruleType = rule?.let {
                runCatching {
                    org.json.JSONObject(it).optString("type", "ALL_REQUIRED")
                }.getOrDefault("ALL_REQUIRED")
            } ?: "ALL_REQUIRED"
            events.record(
                profileId = inst.profileId,
                eventType = EventRecorder.TASK_COMPLETED,
                aggregateType = "task_instance",
                aggregateId = taskInstanceId,
                taskInstanceId = taskInstanceId,
                payloadJson = "{\"rule_type\":\"$ruleType\",\"rule_version\":1,\"completed_at\":$now}",
                now = now,
            )
        }
    }

    /** 今日完成率（CANCELLED 剔除 / SKIPPED 计分母不计分子）。 */
    suspend fun todayCompletionRate(profileId: String, date: String): Double =
        evaluator.completionRate(db.learningDao().listInstancesForDate(profileId, date).map { it.status })

    /** 连续学习天数：从今天（今天还没学时从昨天）往前数连续有 ACTIVITY_COMPLETED 的自然日。 */
    suspend fun streakDays(profileId: String, today: String): Int {
        val dates = events.activeDates(profileId).toSet()
        if (dates.isEmpty()) return 0
        var cursor = java.time.LocalDate.parse(today)
        if (cursor.toString() !in dates) cursor = cursor.minusDays(1)
        var streak = 0
        while (cursor.toString() in dates) {
            streak++
            cursor = cursor.minusDays(1)
        }
        return streak
    }
}
