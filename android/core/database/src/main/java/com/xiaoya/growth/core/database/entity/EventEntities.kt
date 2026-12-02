package com.xiaoya.growth.core.database.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

/** 5. Local Learning Events（1 表）。勘误 6.3：session 复合外键保证事件与任务实例同链。 */
@Entity(
    tableName = "learning_events",
    foreignKeys = [
        ForeignKey(
            entity = LearningProfile::class,
            parentColumns = ["profile_id"],
            childColumns = ["profile_id"],
            onDelete = ForeignKey.RESTRICT,
        ),
        ForeignKey(
            entity = TaskInstance::class,
            parentColumns = ["task_instance_id", "profile_id"],
            childColumns = ["task_instance_id", "profile_id"],
            onDelete = ForeignKey.RESTRICT,
        ),
        ForeignKey(
            entity = ActivitySession::class,
            parentColumns = ["session_id", "task_instance_id"],
            childColumns = ["session_id", "task_instance_id"],
            onDelete = ForeignKey.RESTRICT,
        ),
    ],
    indices = [
        Index(name = "idx_learning_events_profile_time", value = ["profile_id", "occurred_at"]),
        Index(name = "idx_learning_events_aggregate", value = ["aggregate_type", "aggregate_id"]),
        Index(name = "idx_learning_events_task", value = ["task_instance_id"]),
    ],
)
data class LearningEvent(
    @PrimaryKey @ColumnInfo(name = "event_id") val eventId: String,
    @ColumnInfo(name = "profile_id") val profileId: String,
    @ColumnInfo(name = "event_type") val eventType: String,
    @ColumnInfo(name = "aggregate_type") val aggregateType: String,
    @ColumnInfo(name = "aggregate_id") val aggregateId: String,
    @ColumnInfo(name = "task_instance_id") val taskInstanceId: String?,
    @ColumnInfo(name = "session_id") val sessionId: String?,
    @ColumnInfo(name = "occurred_at") val occurredAt: Long,
    @ColumnInfo(name = "recorded_at") val recordedAt: Long,
    @ColumnInfo(name = "schema_version", defaultValue = "1") val schemaVersion: Int = 1,
    @ColumnInfo(name = "payload_json", defaultValue = "{}") val payloadJson: String = "{}",
)