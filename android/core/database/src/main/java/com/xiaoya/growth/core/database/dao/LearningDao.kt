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

    @Query("SELECT * FROM task_instances WHERE profile_id = :profileId AND scheduled_date = :date ORDER BY created_at")
    suspend fun listInstancesForDate(profileId: String, date: String): List<TaskInstance>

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
}