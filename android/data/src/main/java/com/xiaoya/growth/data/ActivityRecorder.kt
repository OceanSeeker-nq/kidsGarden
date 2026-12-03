package com.xiaoya.growth.data

import com.xiaoya.growth.core.database.XiaoyaDatabase
import com.xiaoya.growth.core.database.entity.ActivityResult
import com.xiaoya.growth.core.database.entity.ActivitySession
import java.util.UUID

data class ActiveSession(
    val sessionId: String,
    val taskInstanceId: String,
    val activityDefinitionId: String,
    val startedAt: Long,
)

/**
 * 学习事实落库：进入活动创建 session（IN_PROGRESS），完成时置 COMPLETED 并写入不可变 result。
 * 顺序保证：先改 session 状态、再插 result，符合 DDL「已提交结果不得改状态」的守卫。
 */
class ActivityRecorder(private val db: XiaoyaDatabase) {

    private val events = EventRecorder(db)

    suspend fun start(taskInstanceId: String, now: Long = System.currentTimeMillis()): ActiveSession? {
        val inst = db.learningDao().getTaskInstance(taskInstanceId) ?: return null
        val binding = db.curriculumDao().listBindings(inst.taskDefinitionId).firstOrNull() ?: return null
        val sessionId = UUID.randomUUID().toString()
        db.learningDao().insertSession(
            ActivitySession(
                sessionId = sessionId,
                taskInstanceId = taskInstanceId,
                bindingId = binding.bindingId,
                taskDefinitionId = inst.taskDefinitionId,
                activityDefinitionId = binding.activityDefinitionId,
                status = "IN_PROGRESS",
                startedAt = now,
                pausedAt = null,
                lastCheckpointAt = null,
                completedAt = null,
                checkpointJson = null,
                revision = 0,
                createdAt = now,
                updatedAt = now,
            )
        )
        return ActiveSession(sessionId, taskInstanceId, binding.activityDefinitionId, now).also {
            events.record(
                profileId = inst.profileId,
                eventType = EventRecorder.ACTIVITY_STARTED,
                aggregateType = "activity_session",
                aggregateId = sessionId,
                taskInstanceId = taskInstanceId,
                sessionId = sessionId,
                payloadJson = "{\"activity_definition_id\":\"${binding.activityDefinitionId}\",\"binding_id\":\"${binding.bindingId}\"}",
                now = now,
            )
        }
    }

    suspend fun complete(
        session: ActiveSession,
        correctCount: Int,
        totalCount: Int,
        score: Double? = null,
        now: Long = System.currentTimeMillis(),
    ) {
        val current = db.learningDao().getSession(session.sessionId) ?: return
        db.learningDao().updateSession(
            current.copy(status = "COMPLETED", completedAt = now, updatedAt = now, revision = current.revision + 1)
        )
        val resultId = UUID.randomUUID().toString()
        val durationMs = (now - session.startedAt).coerceAtLeast(0)
        db.learningDao().insertResult(
            ActivityResult(
                resultId = resultId,
                sessionId = session.sessionId,
                taskInstanceId = session.taskInstanceId,
                activityDefinitionId = session.activityDefinitionId,
                resultJson = "{\"correct\":$correctCount,\"total\":$totalCount}",
                score = score,
                correctCount = correctCount,
                totalCount = totalCount,
                activeDurationMs = durationMs,
                completedAt = now,
                createdAt = now,
            )
        )
        val inst = db.learningDao().getTaskInstance(session.taskInstanceId)
        if (inst != null) {
            events.record(
                profileId = inst.profileId,
                eventType = EventRecorder.ACTIVITY_COMPLETED,
                aggregateType = "activity_session",
                aggregateId = session.sessionId,
                taskInstanceId = session.taskInstanceId,
                sessionId = session.sessionId,
                payloadJson = "{\"result_id\":\"$resultId\",\"duration_ms\":$durationMs" +
                    (score?.let { ",\"score\":$it" } ?: "") + "}",
                now = now,
            )
        }
    }

    /** 活动被中途放弃：session 置 ABORTED 并记事件，不写 result（学习事实不可变）。 */
    suspend fun abort(session: ActiveSession, reason: String? = null, now: Long = System.currentTimeMillis()) {
        val current = db.learningDao().getSession(session.sessionId) ?: return
        if (current.status == "COMPLETED") return
        db.learningDao().updateSession(
            current.copy(status = "ABORTED", updatedAt = now, revision = current.revision + 1)
        )
        db.learningDao().getTaskInstance(session.taskInstanceId)?.let { inst ->
            db.learningDao().updateTaskInstance(
                inst.copy(status = "AVAILABLE", updatedAt = now)
            )
            events.record(
                profileId = inst.profileId,
                eventType = EventRecorder.ACTIVITY_ABORTED,
                aggregateType = "activity_session",
                aggregateId = session.sessionId,
                taskInstanceId = session.taskInstanceId,
                sessionId = session.sessionId,
                payloadJson = "{\"reason\":\"${reason ?: "user_back"}\"}",
                now = now,
            )
        }
    }
}