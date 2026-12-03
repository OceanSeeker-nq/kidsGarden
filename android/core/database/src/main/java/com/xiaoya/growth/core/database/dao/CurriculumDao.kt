package com.xiaoya.growth.core.database.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import com.xiaoya.growth.core.database.entity.ActivityDefinition
import com.xiaoya.growth.core.database.entity.CurriculumDefinition
import com.xiaoya.growth.core.database.entity.CurriculumNode
import com.xiaoya.growth.core.database.entity.CurriculumRelease
import com.xiaoya.growth.core.database.entity.TaskActivityBinding
import com.xiaoya.growth.core.database.entity.TaskDefinition

@Dao
interface CurriculumDao {
    @Insert suspend fun insertDefinition(definition: CurriculumDefinition)
    @Insert suspend fun insertRelease(release: CurriculumRelease)
    @Insert suspend fun insertNodes(nodes: List<CurriculumNode>)
    @Insert suspend fun insertActivityDefinition(definition: ActivityDefinition)
    @Insert suspend fun insertTaskDefinition(definition: TaskDefinition)
    @Insert suspend fun insertBindings(bindings: List<TaskActivityBinding>)

    @Query("SELECT * FROM curriculum_definitions WHERE product_id = :productId AND curriculum_code = :code")
    suspend fun getDefinition(productId: String, code: String): CurriculumDefinition?

    @Query("SELECT * FROM curriculum_releases WHERE curriculum_id = :curriculumId AND version = :version")
    suspend fun getCurriculumRelease(curriculumId: String, version: String): CurriculumRelease?

    @Query("SELECT * FROM curriculum_nodes WHERE curriculum_release_id = :releaseId ORDER BY sort_order")
    suspend fun listNodes(releaseId: String): List<CurriculumNode>

    @Query("SELECT * FROM task_definitions WHERE curriculum_release_id = :releaseId ORDER BY sort_order")
    suspend fun listTaskDefinitions(releaseId: String): List<TaskDefinition>

    @Query("SELECT * FROM task_definitions WHERE task_definition_id = :taskDefinitionId")
    suspend fun getTaskDefinition(taskDefinitionId: String): TaskDefinition?

    @Query("SELECT * FROM activity_definitions WHERE package_release_id = :releaseId AND activity_code = :code")
    suspend fun getActivityDefinition(releaseId: String, code: String): ActivityDefinition?

    @Query("SELECT * FROM task_activity_bindings WHERE task_definition_id = :taskId ORDER BY sort_order")
    suspend fun listBindings(taskId: String): List<TaskActivityBinding>

    @Query("SELECT * FROM curriculum_releases ORDER BY created_at DESC LIMIT 1")
    suspend fun latestActiveRelease(): CurriculumRelease?

    /** 某门课（product）最新一版课程版本，启用/恢复该科目时据此重建计划。 */
    @Query("SELECT * FROM curriculum_releases WHERE product_id = :productId ORDER BY created_at DESC LIMIT 1")
    suspend fun latestReleaseForProduct(productId: String): CurriculumRelease?
}