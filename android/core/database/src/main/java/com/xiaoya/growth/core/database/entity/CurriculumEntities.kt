package com.xiaoya.growth.core.database.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

/** 3. Curriculum and Activity Definitions（6 表）。 */

@Entity(
    tableName = "curriculum_definitions",
    foreignKeys = [
        ForeignKey(
            entity = Product::class,
            parentColumns = ["product_id"],
            childColumns = ["product_id"],
            onDelete = ForeignKey.RESTRICT,
        ),
    ],
)
data class CurriculumDefinition(
    @PrimaryKey @ColumnInfo(name = "curriculum_id") val curriculumId: String,
    @ColumnInfo(name = "product_id") val productId: String,
    @ColumnInfo(name = "curriculum_code") val curriculumCode: String,
    @ColumnInfo(name = "curriculum_name") val curriculumName: String,
    @ColumnInfo(name = "description") val description: String?,
    @ColumnInfo(name = "created_at") val createdAt: Long,
)

@Entity(
    tableName = "curriculum_releases",
    foreignKeys = [
        ForeignKey(
            entity = CurriculumDefinition::class,
            parentColumns = ["curriculum_id", "product_id"],
            childColumns = ["curriculum_id", "product_id"],
            onDelete = ForeignKey.RESTRICT,
        ),
        ForeignKey(
            entity = PackageRelease::class,
            parentColumns = ["release_id", "product_id"],
            childColumns = ["package_release_id", "product_id"],
            onDelete = ForeignKey.RESTRICT,
        ),
    ],
)
data class CurriculumRelease(
    @PrimaryKey @ColumnInfo(name = "curriculum_release_id") val curriculumReleaseId: String,
    @ColumnInfo(name = "curriculum_id") val curriculumId: String,
    @ColumnInfo(name = "product_id") val productId: String,
    @ColumnInfo(name = "package_release_id") val packageReleaseId: String,
    @ColumnInfo(name = "version") val version: String,
    @ColumnInfo(name = "status", defaultValue = "PUBLISHED") val status: String = "PUBLISHED",
    @ColumnInfo(name = "created_at") val createdAt: Long,
    @ColumnInfo(name = "published_at") val publishedAt: Long?,
)

@Entity(
    tableName = "curriculum_nodes",
    foreignKeys = [
        ForeignKey(
            entity = CurriculumRelease::class,
            parentColumns = ["curriculum_release_id"],
            childColumns = ["curriculum_release_id"],
            onDelete = ForeignKey.RESTRICT,
        ),
        ForeignKey(
            entity = CurriculumNode::class,
            parentColumns = ["node_id", "curriculum_release_id"],
            childColumns = ["parent_node_id", "curriculum_release_id"],
            onDelete = ForeignKey.RESTRICT,
        ),
    ],
    indices = [
        Index(
            name = "idx_curriculum_nodes_parent",
            value = ["curriculum_release_id", "parent_node_id", "sort_order"],
        ),
    ],
)
data class CurriculumNode(
    @PrimaryKey @ColumnInfo(name = "node_id") val nodeId: String,
    @ColumnInfo(name = "curriculum_release_id") val curriculumReleaseId: String,
    @ColumnInfo(name = "parent_node_id") val parentNodeId: String?,
    @ColumnInfo(name = "node_type") val nodeType: String,
    @ColumnInfo(name = "node_code") val nodeCode: String,
    @ColumnInfo(name = "title") val title: String,
    @ColumnInfo(name = "description") val description: String?,
    @ColumnInfo(name = "sort_order", defaultValue = "0") val sortOrder: Int = 0,
    @ColumnInfo(name = "config_json", defaultValue = "{}") val configJson: String = "{}",
    @ColumnInfo(name = "created_at") val createdAt: Long,
)

@Entity(
    tableName = "activity_definitions",
    foreignKeys = [
        ForeignKey(
            entity = PackageRelease::class,
            parentColumns = ["release_id"],
            childColumns = ["package_release_id"],
            onDelete = ForeignKey.RESTRICT,
        ),
    ],
)
data class ActivityDefinition(
    @PrimaryKey @ColumnInfo(name = "activity_definition_id") val activityDefinitionId: String,
    @ColumnInfo(name = "package_release_id") val packageReleaseId: String,
    @ColumnInfo(name = "activity_code") val activityCode: String,
    @ColumnInfo(name = "activity_type") val activityType: String,
    @ColumnInfo(name = "activity_schema_version") val activitySchemaVersion: Int,
    @ColumnInfo(name = "component_version") val componentVersion: String,
    @ColumnInfo(name = "config_json", defaultValue = "{}") val configJson: String = "{}",
    @ColumnInfo(name = "input_schema_json") val inputSchemaJson: String?,
    @ColumnInfo(name = "output_schema_json") val outputSchemaJson: String?,
    @ColumnInfo(name = "completion_rule_json", defaultValue = "{}") val completionRuleJson: String = "{}",
    @ColumnInfo(name = "accessibility_json", defaultValue = "{}") val accessibilityJson: String = "{}",
    @ColumnInfo(name = "created_at") val createdAt: Long,
)

/** 勘误 6.2：复合唯一键 (task_definition_id, curriculum_release_id[, package_release_id]) 由 DDL 保证。 */
@Entity(
    tableName = "task_definitions",
    foreignKeys = [
        ForeignKey(
            entity = CurriculumRelease::class,
            parentColumns = ["curriculum_release_id", "package_release_id"],
            childColumns = ["curriculum_release_id", "package_release_id"],
            onDelete = ForeignKey.RESTRICT,
        ),
        ForeignKey(
            entity = CurriculumNode::class,
            parentColumns = ["node_id", "curriculum_release_id"],
            childColumns = ["node_id", "curriculum_release_id"],
            onDelete = ForeignKey.RESTRICT,
        ),
    ],
    indices = [Index(name = "idx_task_definitions_curriculum", value = ["curriculum_release_id", "node_id"])],
)
data class TaskDefinition(
    @PrimaryKey @ColumnInfo(name = "task_definition_id") val taskDefinitionId: String,
    @ColumnInfo(name = "curriculum_release_id") val curriculumReleaseId: String,
    @ColumnInfo(name = "package_release_id") val packageReleaseId: String,
    @ColumnInfo(name = "node_id") val nodeId: String,
    @ColumnInfo(name = "task_code") val taskCode: String,
    @ColumnInfo(name = "title") val title: String,
    @ColumnInfo(name = "description") val description: String?,
    @ColumnInfo(name = "required", defaultValue = "1") val required: Boolean = true,
    @ColumnInfo(name = "completion_rule_json", defaultValue = "{}") val completionRuleJson: String = "{}",
    @ColumnInfo(name = "estimated_duration_seconds") val estimatedDurationSeconds: Int?,
    @ColumnInfo(name = "sort_order", defaultValue = "0") val sortOrder: Int = 0,
    @ColumnInfo(name = "created_at") val createdAt: Long,
)

/** 勘误 6.2：三字段复合唯一键保证 Session 的 binding/task/activity 指向同一条真实绑定。 */
@Entity(
    tableName = "task_activity_bindings",
    foreignKeys = [
        ForeignKey(
            entity = TaskDefinition::class,
            parentColumns = ["task_definition_id", "curriculum_release_id", "package_release_id"],
            childColumns = ["task_definition_id", "curriculum_release_id", "package_release_id"],
            onDelete = ForeignKey.RESTRICT,
        ),
        ForeignKey(
            entity = ActivityDefinition::class,
            parentColumns = ["activity_definition_id", "package_release_id"],
            childColumns = ["activity_definition_id", "package_release_id"],
            onDelete = ForeignKey.RESTRICT,
        ),
    ],
    indices = [Index(name = "idx_bindings_task_order", value = ["task_definition_id", "sort_order"])],
)
data class TaskActivityBinding(
    @PrimaryKey @ColumnInfo(name = "binding_id") val bindingId: String,
    @ColumnInfo(name = "task_definition_id") val taskDefinitionId: String,
    @ColumnInfo(name = "curriculum_release_id") val curriculumReleaseId: String,
    @ColumnInfo(name = "package_release_id") val packageReleaseId: String,
    @ColumnInfo(name = "activity_definition_id") val activityDefinitionId: String,
    @ColumnInfo(name = "sort_order", defaultValue = "0") val sortOrder: Int = 0,
    @ColumnInfo(name = "required", defaultValue = "1") val required: Boolean = true,
    @ColumnInfo(name = "config_override_json", defaultValue = "{}") val configOverrideJson: String = "{}",
)