package com.xiaoya.growth.core.database.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

/** 4. Learning Plans and Execution（6 表）。 */

@Entity(
    tableName = "learning_plans",
    foreignKeys = [
        ForeignKey(entity = ProductEnrollment::class, parentColumns = ["enrollment_id", "profile_id", "product_id"], childColumns = ["enrollment_id", "profile_id", "product_id"], onDelete = ForeignKey.RESTRICT),
        ForeignKey(entity = CurriculumRelease::class, parentColumns = ["curriculum_release_id", "product_id"], childColumns = ["curriculum_release_id", "product_id"], onDelete = ForeignKey.RESTRICT),
    ],
    indices = [
        Index(name = "uq_plans_id_profile_cur", value = ["learning_plan_id", "profile_id", "curriculum_release_id"], unique = true),
        Index(name = "uq_plans_id_product", value = ["learning_plan_id", "product_id"], unique = true),
        Index(name = "idx_learning_plans_profile_status", value = ["profile_id", "status"]),
    ],
)
data class LearningPlan(
    @PrimaryKey @ColumnInfo(name = "learning_plan_id") val learningPlanId: String,
    @ColumnInfo(name = "profile_id") val profileId: String,
    @ColumnInfo(name = "enrollment_id") val enrollmentId: String,
    @ColumnInfo(name = "product_id") val productId: String,
    @ColumnInfo(name = "curriculum_release_id") val curriculumReleaseId: String,
    @ColumnInfo(name = "plan_name") val planName: String,
    @ColumnInfo(name = "start_date") val startDate: String,
    @ColumnInfo(name = "end_date") val endDate: String?,
    @ColumnInfo(name = "status", defaultValue = "DRAFT") val status: String = "DRAFT",
    @ColumnInfo(name = "plan_config_json", defaultValue = "{}") val planConfigJson: String = "{}",
    @ColumnInfo(name = "created_at") val createdAt: Long,
    @ColumnInfo(name = "updated_at") val updatedAt: Long,
)

@Entity(
    tableName = "schedules",
    foreignKeys = [
        ForeignKey(entity = LearningPlan::class, parentColumns = ["learning_plan_id"], childColumns = ["learning_plan_id"], onDelete = ForeignKey.RESTRICT),
    ],
    indices = [
        Index(name = "uq_schedules_id_plan", value = ["schedule_id", "learning_plan_id"], unique = true),
        Index(name = "idx_schedules_plan_date", value = ["learning_plan_id", "scheduled_date", "sort_order"]),
    ],
)
data class Schedule(
    @PrimaryKey @ColumnInfo(name = "schedule_id") val scheduleId: String,
    @ColumnInfo(name = "learning_plan_id") val learningPlanId: String,
    @ColumnInfo(name = "scheduled_date") val scheduledDate: String,
    @ColumnInfo(name = "title") val title: String?,
    @ColumnInfo(name = "status", defaultValue = "ACTIVE") val status: String = "ACTIVE",
    @ColumnInfo(name = "sort_order", defaultValue = "0") val sortOrder: Int = 0,
    @ColumnInfo(name = "created_at") val createdAt: Long,
)

/** 勘误 6.4：retry_of_task_instance_id 建模重学；重学 = 新实例指向原实例。 */
@Entity(
    tableName = "task_instances",
    foreignKeys = [
        ForeignKey(entity = LearningPlan::class, parentColumns = ["learning_plan_id", "profile_id", "curriculum_release_id"], childColumns = ["learning_plan_id", "profile_id", "curriculum_release_id"], onDelete = ForeignKey.RESTRICT),
        ForeignKey(entity = TaskDefinition::class, parentColumns = ["task_definition_id", "curriculum_release_id"], childColumns = ["task_definition_id", "curriculum_release_id"], onDelete = ForeignKey.RESTRICT),
        ForeignKey(entity = Schedule::class, parentColumns = ["schedule_id", "learning_plan_id"], childColumns = ["schedule_id", "learning_plan_id"], onDelete = ForeignKey.RESTRICT),
        ForeignKey(entity = TaskInstance::class, parentColumns = ["task_instance_id"], childColumns = ["retry_of_task_instance_id"], onDelete = ForeignKey.RESTRICT),
    ],
    indices = [
        Index(name = "uq_instances_id_profile", value = ["task_instance_id", "profile_id"], unique = true),
        Index(name = "uq_instances_id_plan", value = ["task_instance_id", "learning_plan_id"], unique = true),
        Index(name = "idx_task_instances_profile_date", value = ["profile_id", "scheduled_date", "status"]),
        Index(name = "idx_task_instances_plan_status", value = ["learning_plan_id", "status"]),
    ],
)
data class TaskInstance(
    @PrimaryKey @ColumnInfo(name = "task_instance_id") val taskInstanceId: String,
    @ColumnInfo(name = "profile_id") val profileId: String,
    @ColumnInfo(name = "learning_plan_id") val learningPlanId: String,
    @ColumnInfo(name = "curriculum_release_id") val curriculumReleaseId: String,
    @ColumnInfo(name = "task_definition_id") val taskDefinitionId: String,
    @ColumnInfo(name = "schedule_id") val scheduleId: String?,
    @ColumnInfo(name = "retry_of_task_instance_id") val retryOfTaskInstanceId: String?,
    @ColumnInfo(name = "scheduled_date") val scheduledDate: String,
    @ColumnInfo(name = "status", defaultValue = "AVAILABLE") val status: String = "AVAILABLE",
    @ColumnInfo(name = "started_at") val startedAt: Long?,
    @ColumnInfo(name = "completed_at") val completedAt: Long?,
    @ColumnInfo(name = "created_at") val createdAt: Long,
    @ColumnInfo(name = "updated_at") val updatedAt: Long,
)

@Entity(
    tableName = "task_progress",
    foreignKeys = [
        ForeignKey(entity = TaskInstance::class, parentColumns = ["task_instance_id"], childColumns = ["task_instance_id"], onDelete = ForeignKey.RESTRICT),
    ],
)
data class TaskProgress(
    @PrimaryKey @ColumnInfo(name = "task_instance_id") val taskInstanceId: String,
    @ColumnInfo(name = "progress_value", defaultValue = "0") val progressValue: Double = 0.0,
    @ColumnInfo(name = "completed_required_count", defaultValue = "0") val completedRequiredCount: Int = 0,
    @ColumnInfo(name = "total_required_count", defaultValue = "0") val totalRequiredCount: Int = 0,
    @ColumnInfo(name = "score") val score: Double?,
    @ColumnInfo(name = "total_active_duration_ms", defaultValue = "0") val totalActiveDurationMs: Long = 0L,
    @ColumnInfo(name = "completion_status", defaultValue = "NOT_STARTED") val completionStatus: String = "NOT_STARTED",
    @ColumnInfo(name = "completed_at") val completedAt: Long?,
    @ColumnInfo(name = "updated_at") val updatedAt: Long,
)

/** 勘误 6.2：三字段复合外键 (binding_id, task_definition_id, activity_definition_id)。 */
@Entity(
    tableName = "activity_sessions",
    foreignKeys = [
        ForeignKey(entity = TaskInstance::class, parentColumns = ["task_instance_id"], childColumns = ["task_instance_id"], onDelete = ForeignKey.RESTRICT),
        ForeignKey(entity = TaskActivityBinding::class, parentColumns = ["binding_id", "task_definition_id", "activity_definition_id"], childColumns = ["binding_id", "task_definition_id", "activity_definition_id"], onDelete = ForeignKey.RESTRICT),
    ],
    indices = [
        Index(name = "uq_sessions_id_instance", value = ["session_id", "task_instance_id"], unique = true),
        Index(name = "uq_sessions_id_activity", value = ["session_id", "activity_definition_id"], unique = true),
        Index(name = "idx_activity_sessions_task", value = ["task_instance_id", "status"]),
    ],
)
data class ActivitySession(
    @PrimaryKey @ColumnInfo(name = "session_id") val sessionId: String,
    @ColumnInfo(name = "task_instance_id") val taskInstanceId: String,
    @ColumnInfo(name = "binding_id") val bindingId: String,
    @ColumnInfo(name = "task_definition_id") val taskDefinitionId: String,
    @ColumnInfo(name = "activity_definition_id") val activityDefinitionId: String,
    @ColumnInfo(name = "status", defaultValue = "CREATED") val status: String = "CREATED",
    @ColumnInfo(name = "started_at") val startedAt: Long?,
    @ColumnInfo(name = "paused_at") val pausedAt: Long?,
    @ColumnInfo(name = "last_checkpoint_at") val lastCheckpointAt: Long?,
    @ColumnInfo(name = "completed_at") val completedAt: Long?,
    @ColumnInfo(name = "checkpoint_json") val checkpointJson: String?,
    @ColumnInfo(name = "revision", defaultValue = "0") val revision: Int = 0,
    @ColumnInfo(name = "created_at") val createdAt: Long,
    @ColumnInfo(name = "updated_at") val updatedAt: Long,
)

/** 学习事实不可变：DAO 只 insert + 查询，DDL 触发器禁止 UPDATE/DELETE。 */
@Entity(
    tableName = "activity_results",
    foreignKeys = [
        ForeignKey(entity = ActivitySession::class, parentColumns = ["session_id", "task_instance_id"], childColumns = ["session_id", "task_instance_id"], onDelete = ForeignKey.RESTRICT),
        ForeignKey(entity = ActivitySession::class, parentColumns = ["session_id", "activity_definition_id"], childColumns = ["session_id", "activity_definition_id"], onDelete = ForeignKey.RESTRICT),
    ],
    indices = [
        Index(name = "uq_results_session", value = ["session_id"], unique = true),
        Index(name = "idx_activity_results_completed", value = ["completed_at"]),
        Index(name = "idx_activity_results_profile_time", value = ["profile_id", "completed_at"]),
    ],
)
data class ActivityResult(
    @PrimaryKey @ColumnInfo(name = "result_id") val resultId: String,
    /** 计划任务才有会话；自由练习为 null（复合外键对 NULL 放行）。 */
    @ColumnInfo(name = "session_id") val sessionId: String? = null,
    @ColumnInfo(name = "task_instance_id") val taskInstanceId: String? = null,
    @ColumnInfo(name = "activity_definition_id") val activityDefinitionId: String,
    /** 冗余存档案号：自由练习没有任务实例可 join，家长端按孩子查记录直接用它。 */
    @ColumnInfo(name = "profile_id") val profileId: String,
    /** PLAN = 今日计划任务；FREEPLAY = 发现页 / 探索页自由练习。 */
    @ColumnInfo(name = "source", defaultValue = "PLAN") val source: String = "PLAN",
    @ColumnInfo(name = "result_json") val resultJson: String,
    @ColumnInfo(name = "score") val score: Double?,
    @ColumnInfo(name = "correct_count") val correctCount: Int?,
    @ColumnInfo(name = "total_count") val totalCount: Int?,
    @ColumnInfo(name = "active_duration_ms", defaultValue = "0") val activeDurationMs: Long = 0L,
    @ColumnInfo(name = "completed_at") val completedAt: Long,
    @ColumnInfo(name = "created_at") val createdAt: Long,
)