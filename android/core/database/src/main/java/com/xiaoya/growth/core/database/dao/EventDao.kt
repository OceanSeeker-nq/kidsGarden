package com.xiaoya.growth.core.database.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import com.xiaoya.growth.core.database.entity.LearningEvent

/** 事件不可变：只提供 insert 与查询。 */
@Dao
interface EventDao {
    @Insert suspend fun insert(event: LearningEvent)
    @Insert suspend fun insertAll(events: List<LearningEvent>)

    @Query("SELECT * FROM learning_events WHERE profile_id = :profileId ORDER BY occurred_at")
    suspend fun listForProfile(profileId: String): List<LearningEvent>

    @Query("SELECT * FROM learning_events WHERE task_instance_id = :taskInstanceId ORDER BY occurred_at")
    suspend fun listForTask(taskInstanceId: String): List<LearningEvent>

    @Query("SELECT * FROM learning_events WHERE aggregate_type = :type AND aggregate_id = :id ORDER BY occurred_at")
    suspend fun listForAggregate(type: String, id: String): List<LearningEvent>
}