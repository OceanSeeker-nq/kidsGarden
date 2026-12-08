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

    /**
     * 发现页用：某个已装内容包里的全部活动（平台不关心它是什么内容，只按 activity_type 渲染）。
     * 一个活动可能被多个任务引用，调用方按 activityCode 去重即可。
     */
    @Query(
        "SELECT ad.activity_definition_id AS activityDefinitionId, " +
            "ad.activity_code AS activityCode, ad.activity_type AS activityType, " +
            "ad.config_json AS configJson, td.title AS title, td.sort_order AS sortOrder " +
            "FROM activity_definitions ad " +
            "JOIN task_activity_bindings tab ON tab.activity_definition_id = ad.activity_definition_id " +
            "JOIN task_definitions td ON td.task_definition_id = tab.task_definition_id " +
            "JOIN curriculum_releases cr ON cr.curriculum_release_id = td.curriculum_release_id " +
            "JOIN package_releases pr ON pr.release_id = cr.package_release_id " +
            "JOIN packages p ON p.package_id = pr.package_id " +
            "WHERE p.package_code = :packageCode " +
            "ORDER BY td.sort_order, tab.sort_order"
    )
    suspend fun listActivitiesForPackage(packageCode: String): List<DiscoverActivityRow>
}

/** 发现页活动投影。 */
data class DiscoverActivityRow(
    val activityDefinitionId: String,
    val activityCode: String,
    val activityType: String,
    val configJson: String,
    val title: String,
    val sortOrder: Int,
)