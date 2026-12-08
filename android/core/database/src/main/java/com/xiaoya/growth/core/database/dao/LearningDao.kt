package com.xiaoya.growth.core.database.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import com.xiaoya.growth.core.database.entity.ActivityResult
import com.xiaoya.growth.core.database.entity.ActivitySession
import com.xiaoya.growth.core.database.entity.LearningPlan
import com.xiaoya.growth.core.database.entity.Schedule
import com.xiaoya.growth.core.database.entity.TaskInstance
import com.xiaoya.growth.core.database.entity.TaskProgress

@Dao
interface LearningDao {
    @Insert suspend fun insertPlan(plan: LearningPlan)
    @Insert suspend fun insertSchedules(schedules: List<Schedule>)
    @Insert suspend fun insertTaskInstances(instances: List<TaskInstance>)
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun upsertProgress(progress: TaskProgress)
    @Insert suspend fun insertSession(session: ActivitySession)

    /** 学习事实不可变：结果只允许 insert，DDL 触发器禁止 UPDATE/DELETE。 */
    @Insert suspend fun insertResult(result: ActivityResult)

    @Update suspend fun updatePlan(plan: LearningPlan)
    @Update suspend fun updateTaskInstance(instance: TaskInstance)

    /** 已提交结果的 Session 不得改 status/归属（触发器守卫）；checkpoint 字段可更新。 */
    @Update suspend fun updateSession(session: ActivitySession)

    @Query("SELECT * FROM learning_plans WHERE profile_id = :profileId AND status = 'ACTIVE'")
    suspend fun listActivePlans(profileId: String): List<LearningPlan>

    /** 家长端计划列表：ACTIVE + PAUSED（暂停中也要能恢复）。 */
    @Query("SELECT * FROM learning_plans WHERE profile_id = :profileId AND status IN ('ACTIVE','PAUSED') ORDER BY created_at")
    suspend fun listRunningPlans(profileId: String): List<LearningPlan>

    @Query("SELECT * FROM learning_plans WHERE learning_plan_id = :planId")
    suspend fun getPlan(planId: String): LearningPlan?

    @Query("SELECT * FROM task_instances WHERE profile_id = :profileId AND scheduled_date = :date ORDER BY created_at")
    suspend fun listInstancesForDate(profileId: String, date: String): List<TaskInstance>

    /** 顺序解锁用：某份计划下的全部实例（按计划日期升序）。 */
    @Query("SELECT * FROM task_instances WHERE learning_plan_id = :planId ORDER BY scheduled_date ASC, created_at ASC")
    suspend fun listInstancesForPlan(planId: String): List<TaskInstance>

    /** 结转候选：过去日期仍未被完成的任务实例。 */
    @Query(
        "SELECT * FROM task_instances WHERE profile_id = :profileId AND scheduled_date < :date " +
            "AND status IN ('AVAILABLE', 'IN_PROGRESS') ORDER BY scheduled_date ASC, created_at ASC"
    )
    suspend fun listUnfinishedBefore(profileId: String, date: String): List<TaskInstance>

    @Query("SELECT * FROM task_instances WHERE task_instance_id = :id")
    suspend fun getTaskInstance(id: String): TaskInstance?

    @Query("SELECT * FROM task_progress WHERE task_instance_id = :id")
    suspend fun getProgress(id: String): TaskProgress?

    @Query("SELECT * FROM activity_sessions WHERE task_instance_id = :taskInstanceId ORDER BY created_at")
    suspend fun listSessions(taskInstanceId: String): List<ActivitySession>

    @Query("SELECT * FROM activity_sessions WHERE session_id = :id")
    suspend fun getSession(id: String): ActivitySession?

    @Query("SELECT * FROM activity_results WHERE session_id = :sessionId")
    suspend fun getResultBySession(sessionId: String): ActivityResult?

    @Query("SELECT * FROM activity_results WHERE task_instance_id = :taskInstanceId")
    suspend fun listResultsForTask(taskInstanceId: String): List<ActivityResult>

    @Query(
        "SELECT ti.task_instance_id AS taskInstanceId, td.title AS title, ti.status AS status, " +
            "ad.activity_code AS activityCode, ad.activity_type AS activityType, ad.config_json AS configJson, " +
            "COALESCE(tp.progress_value, 0.0) AS progressValue, " +
            "COALESCE(tp.completed_required_count, 0) AS completedRequiredCount, " +
            "COALESCE(tp.total_required_count, 0) AS totalRequiredCount, " +
            "p.package_code AS packageCode, p.package_name AS packageName " +
            "FROM task_instances ti " +
            "JOIN task_definitions td ON td.task_definition_id = ti.task_definition_id " +
            "LEFT JOIN task_activity_bindings tab ON tab.task_definition_id = td.task_definition_id " +
            "LEFT JOIN activity_definitions ad ON ad.activity_definition_id = tab.activity_definition_id " +
            "LEFT JOIN task_progress tp ON tp.task_instance_id = ti.task_instance_id " +
            "JOIN curriculum_releases cr ON cr.curriculum_release_id = ti.curriculum_release_id " +
            "JOIN package_releases pr ON pr.release_id = cr.package_release_id " +
            "JOIN packages p ON p.package_id = pr.package_id " +
            "WHERE ti.profile_id = :profileId AND ti.scheduled_date = :date AND ti.status != 'CANCELLED' " +
            "ORDER BY td.sort_order, tab.sort_order"
    )
    suspend fun todayRows(profileId: String, date: String): List<TodayTaskRow>

    /** 归档/暂停计划时，把今天及以后未完成的实例作废（含仍锁着的），避免恢复后与重排的实例重复。 */
    @Query(
        "UPDATE task_instances SET status = 'CANCELLED', updated_at = :now " +
            "WHERE learning_plan_id = :planId AND scheduled_date >= :fromDate " +
            "AND status IN ('AVAILABLE', 'IN_PROGRESS', 'LOCKED')"
    )
    suspend fun cancelUpcomingInstances(planId: String, fromDate: String, now: Long): Int

    /**
     * 家长端学习记录：某孩子最近的活动作答结果（按完成时间倒序）。
     * `profile_id` 直接来自结果行，所以自由练习（无任务实例）也能查到；
     * `onlyPlan = true` 时只返回今日计划任务的结果（自由练习被过滤掉）。
     */
    @Query(
        "SELECT ar.result_id AS resultId, ar.task_instance_id AS taskInstanceId, " +
            "ad.activity_code AS activityCode, ad.activity_type AS activityType, " +
            "ar.source AS source, ar.score AS score, " +
            "ar.correct_count AS correctCount, ar.total_count AS totalCount, " +
            "ar.completed_at AS completedAt " +
            "FROM activity_results ar " +
            "LEFT JOIN activity_definitions ad ON ad.activity_definition_id = ar.activity_definition_id " +
            "WHERE ar.profile_id = :profileId AND (:onlyPlan = 0 OR ar.source = 'PLAN') " +
            "ORDER BY ar.completed_at DESC LIMIT :limit"
    )
    suspend fun recentResults(
        profileId: String,
        limit: Int = 20,
        onlyPlan: Boolean = false,
    ): List<RecentResultRow>

    /** 当天各任务的最低得分，用于判断是否值得「再练一次」。 */
    @Query(
        "SELECT ar.task_instance_id AS taskInstanceId, MIN(ar.score) AS minScore " +
            "FROM activity_results ar " +
            "JOIN task_instances ti ON ti.task_instance_id = ar.task_instance_id " +
            "WHERE ti.profile_id = :profileId AND ti.scheduled_date = :date " +
            "GROUP BY ar.task_instance_id"
    )
    suspend fun taskMinScores(profileId: String, date: String): List<TaskScoreRow>

    /** 按「资源包」汇总任务完成情况（平台只认包，不认学科）。 */
    @Query(
        "SELECT pk.package_name AS name, COUNT(ti.task_instance_id) AS total, " +
            "SUM(CASE WHEN ti.status = 'COMPLETED' THEN 1 ELSE 0 END) AS completed " +
            "FROM task_instances ti " +
            "JOIN curriculum_releases cr ON cr.curriculum_release_id = ti.curriculum_release_id " +
            "JOIN package_releases pr ON pr.release_id = cr.package_release_id " +
            "JOIN packages pk ON pk.package_id = pr.package_id " +
            "WHERE ti.profile_id = :profileId AND ti.status != 'CANCELLED' " +
            "GROUP BY pk.package_id, pk.package_name ORDER BY pk.created_at"
    )
    suspend fun packageProgress(profileId: String): List<PackageProgressRow>

    /** 累计有效学习时长（活动结果实际时长之和，含自由练习）。 */
    @Query(
        "SELECT COALESCE(SUM(ar.active_duration_ms), 0) FROM activity_results ar " +
            "WHERE ar.profile_id = :profileId"
    )
    suspend fun totalActiveMs(profileId: String): Long

    /**
     * 某个自然日内跨包累计有效学习时长（毫秒）。家长端「每日总配额」用这个判定，不按单个资源包各自限额。
     *
     * `onlyPlan = true` 时只累加今日计划任务的结果（`source = 'PLAN'`），自由练习不占额度；
     * 默认含自由练习（家长直觉是「今天总共看了多久」）。
     */
    @Query(
        "SELECT COALESCE(SUM(ar.active_duration_ms), 0) FROM activity_results ar " +
            "WHERE ar.profile_id = :profileId " +
            "AND ar.completed_at >= :dayStartMs AND ar.completed_at < :dayEndMs " +
            "AND (:onlyPlan = 0 OR ar.source = 'PLAN')"
    )
    suspend fun activeMsBetween(
        profileId: String,
        dayStartMs: Long,
        dayEndMs: Long,
        onlyPlan: Boolean = false,
    ): Long
}

/** 资源包进度投影。 */
data class PackageProgressRow(
    val name: String,
    val total: Int,
    val completed: Int,
)

/** 任务最低得分投影（score 可为空：活动未上报分数）。 */
data class TaskScoreRow(
    val taskInstanceId: String,
    val minScore: Double?,
)

/** 学习记录投影（`source` = PLAN / FREEPLAY，自由练习没有 taskInstanceId）。 */
data class RecentResultRow(
    val resultId: String,
    val taskInstanceId: String?,
    val activityCode: String?,
    val activityType: String?,
    val source: String = "PLAN",
    val score: Double?,
    val correctCount: Int?,
    val totalCount: Int?,
    val completedAt: Long,
)

/** Today 数据驱动投影：任务实例 + 标题 + 绑定活动配置 + 进度。 */
data class TodayTaskRow(
    val taskInstanceId: String,
    val title: String,
    val status: String,
    val activityCode: String?,
    val activityType: String?,
    val configJson: String?,
    val progressValue: Double,
    val completedRequiredCount: Int,
    val totalRequiredCount: Int,
    /** 该任务所属资源包：首页按「包 = 模块」聚合卡片。 */
    val packageCode: String? = null,
    val packageName: String? = null,
)