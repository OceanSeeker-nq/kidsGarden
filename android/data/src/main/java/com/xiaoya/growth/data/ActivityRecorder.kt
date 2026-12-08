package com.xiaoya.growth.data

import com.xiaoya.growth.core.database.XiaoyaDatabase
import com.xiaoya.growth.core.database.entity.ActivityResult
import com.xiaoya.growth.core.database.entity.ActivitySession
import java.util.UUID

/**
 * 一次进行中的活动。
 *
 * - 计划任务：[sessionId] / [taskInstanceId] 有值，[source] = PLAN，完成时先置会话 COMPLETED 再写结果；
 * - 自由练习：[sessionId] / [taskInstanceId] 为 null，[source] = FREEPLAY，没有会话，完成时直接写结果。
 */
data class ActiveSession(
    val sessionId: String?,
    val taskInstanceId: String?,
    val activityDefinitionId: String,
    val profileId: String,
    val startedAt: Long,
    val source: String = SOURCE_PLAN,
) {
    companion object {
        const val SOURCE_PLAN = "PLAN"
        const val SOURCE_FREEPLAY = "FREEPLAY"
    }
}

/**
 * 学习事实落库：进入活动创建 session（IN_PROGRESS），完成时置 COMPLETED 并写入不可变 result。
 * 顺序保证：先改 session 状态、再插 result，符合 DDL「已提交结果不得改状态」的守卫。
 *
 * 自由练习（发现页 / 探索页试玩）没有任务实例，走 [startFreePlay]：不建会话，直接写
 * `source = 'FREEPLAY'` 的结果行，家长端「学习记录」能看到，但今日任务完成率与解锁不受影响。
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
        return ActiveSession(
            sessionId = sessionId,
            taskInstanceId = taskInstanceId,
            activityDefinitionId = binding.activityDefinitionId,
            profileId = inst.profileId,
            startedAt = now,
            source = ActiveSession.SOURCE_PLAN,
        ).also {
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

    /** 自由练习开始：不建会话（没有任务实例可挂），只留开始时间用于算时长。 */
    fun startFreePlay(
        profileId: String,
        activityDefinitionId: String,
        now: Long = System.currentTimeMillis(),
    ): ActiveSession = ActiveSession(
        sessionId = null,
        taskInstanceId = null,
        activityDefinitionId = activityDefinitionId,
        profileId = profileId,
        startedAt = now,
        source = ActiveSession.SOURCE_FREEPLAY,
    )

    suspend fun complete(
        session: ActiveSession,
        correctCount: Int,
        totalCount: Int,
        score: Double? = null,
        now: Long = System.currentTimeMillis(),
    ) {
        val sid = session.sessionId
        if (sid != null) {
            val current = db.learningDao().getSession(sid) ?: return
            db.learningDao().updateSession(
                current.copy(status = "COMPLETED", completedAt = now, updatedAt = now, revision = current.revision + 1)
            )
        }
        val resultId = UUID.randomUUID().toString()
        val durationMs = (now - session.startedAt).coerceAtLeast(0)
        db.learningDao().insertResult(
            ActivityResult(
                resultId = resultId,
                sessionId = sid,
                taskInstanceId = session.taskInstanceId,
                activityDefinitionId = session.activityDefinitionId,
                profileId = session.profileId,
                source = session.source,
                resultJson = "{\"correct\":$correctCount,\"total\":$totalCount}",
                score = score,
                correctCount = correctCount,
                totalCount = totalCount,
                activeDurationMs = durationMs,
                completedAt = now,
                createdAt = now,
            )
        )
        events.record(
            profileId = session.profileId,
            eventType = EventRecorder.ACTIVITY_COMPLETED,
            aggregateType = "activity_session",
            aggregateId = sid ?: "freeplay:$resultId",
            taskInstanceId = session.taskInstanceId,
            sessionId = sid,
            payloadJson = buildString {
                append("{\"result_id\":\"").append(resultId)
                append("\",\"duration_ms\":").append(durationMs)
                append(",\"source\":\"").append(session.source).append('"')
                score?.let { append(",\"score\":").append(it) }
                append('}')
            },
            now = now,
        )
    }

    /** 活动被中途放弃：session 置 ABORTED 并记事件，不写 result（学习事实不可变）。 */
    suspend fun abort(session: ActiveSession, reason: String? = null, now: Long = System.currentTimeMillis()) {
        val sid = session.sessionId ?: return // 自由练习没有会话，直接丢弃
        val current = db.learningDao().getSession(sid) ?: return
        if (current.status == "COMPLETED") return
        db.learningDao().updateSession(
            current.copy(status = "ABORTED", updatedAt = now, revision = current.revision + 1)
        )
        val taskInstanceId = session.taskInstanceId ?: return
        db.learningDao().getTaskInstance(taskInstanceId)?.let { inst ->
            db.learningDao().updateTaskInstance(
                inst.copy(status = "AVAILABLE", updatedAt = now)
            )
            events.record(
                profileId = inst.profileId,
                eventType = EventRecorder.ACTIVITY_ABORTED,
                aggregateType = "activity_session",
                aggregateId = sid,
                taskInstanceId = taskInstanceId,
                sessionId = sid,
                payloadJson = "{\"reason\":\"" + (reason ?: "user_back") + "\"}",
                now = now,
            )
        }
    }
}
