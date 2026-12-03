package com.xiaoya.growth.data

import com.xiaoya.growth.core.database.XiaoyaDatabase
import com.xiaoya.growth.core.database.entity.LearningEvent
import java.util.UUID

/**
 * 学习事件流（learning_events 表，只追加不可改）。
 * 统计口径（连续学习天数、时长汇总、审计追溯）都从这里读，因此业务写入必须同时落事件。
 */
class EventRecorder(private val db: XiaoyaDatabase) {

    suspend fun record(
        profileId: String,
        eventType: String,
        aggregateType: String,
        aggregateId: String,
        taskInstanceId: String? = null,
        sessionId: String? = null,
        payloadJson: String = "{}",
        now: Long = System.currentTimeMillis(),
    ) {
        runCatching {
            db.eventDao().insert(
                LearningEvent(
                    eventId = UUID.randomUUID().toString(),
                    profileId = profileId,
                    eventType = eventType,
                    aggregateType = aggregateType,
                    aggregateId = aggregateId,
                    taskInstanceId = taskInstanceId,
                    sessionId = sessionId,
                    occurredAt = now,
                    recordedAt = now,
                    payloadJson = payloadJson,
                )
            )
        }
    }

    companion object {
        const val CHILD_CREATED = "CHILD_CREATED"
        const val PRODUCT_ENROLLED = "PRODUCT_ENROLLED"
        const val PLAN_CREATED = "PLAN_CREATED"
        const val TASK_CREATED = "TASK_CREATED"
        const val TASK_STARTED = "TASK_STARTED"
        const val TASK_COMPLETED = "TASK_COMPLETED"
        const val ACTIVITY_STARTED = "ACTIVITY_STARTED"
        const val ACTIVITY_COMPLETED = "ACTIVITY_COMPLETED"
        const val ACTIVITY_ABORTED = "ACTIVITY_ABORTED"
        const val TASK_RELEARN_CREATED = "TASK_RELEARN_CREATED"
        const val PACKAGE_INSTALLED = "PACKAGE_INSTALLED"
        const val PACKAGE_UNINSTALLED = "PACKAGE_UNINSTALLED"
        const val SUBJECT_ENABLED = "SUBJECT_ENABLED"
        const val SUBJECT_DISABLED = "SUBJECT_DISABLED"
    }

    /** 连续学习天数：有 ACTIVITY_COMPLETED 的自然日集合（升序）。 */
    suspend fun activeDates(profileId: String): List<String> =
        db.eventDao().listForProfile(profileId)
            .filter { it.eventType == ACTIVITY_COMPLETED }
            .map { java.time.Instant.ofEpochMilli(it.occurredAt).atZone(java.time.ZoneId.systemDefault()).toLocalDate().toString() }
            .distinct()
            .sorted()
}
