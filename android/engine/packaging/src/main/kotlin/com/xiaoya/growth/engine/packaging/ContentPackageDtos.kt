package com.xiaoya.growth.engine.packaging

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonObject

/** 内容包 DTO，与 schemas 目录下的 JSON Schema 对齐。config 等开放结构用 JsonObject 承载。 */

@Serializable
data class ManifestDto(
    @SerialName("manifest_version") val manifestVersion: String,
    @SerialName("schema_version") val schemaVersion: Int,
    @SerialName("package_id") val packageId: String,
    @SerialName("product_id") val productId: String,
    @SerialName("package_name") val packageName: String,
    @SerialName("product_name") val productName: String,
    @SerialName("package_version") val packageVersion: String,
    @SerialName("min_app_version") val minAppVersion: String? = null,
    val description: String? = null,
    val icon: String? = null,
    @SerialName("release_notes") val releaseNotes: String? = null,
    val curricula: List<String>,
    val activities: List<String>,
    val files: List<ManifestFileDto>,
)

@Serializable
data class ManifestFileDto(
    val path: String,
    val sha256: String,
    val size: Long,
    val required: Boolean = true,
)

@Serializable
data class CurriculumDto(
    @SerialName("schema_version") val schemaVersion: Int,
    @SerialName("curriculum_id") val curriculumId: String,
    @SerialName("curriculum_name") val curriculumName: String,
    val version: String,
    val description: String? = null,
    val nodes: List<CurriculumNodeDto>,
    val tasks: List<TaskDto>,
)

@Serializable
data class CurriculumNodeDto(
    @SerialName("node_code") val nodeCode: String,
    @SerialName("node_type") val nodeType: String,
    @SerialName("parent_code") val parentCode: String? = null,
    val title: String,
    val description: String? = null,
    @SerialName("sort_order") val sortOrder: Int,
    val cover: String? = null,
    val config: JsonObject? = null,
)

@Serializable
data class TaskDto(
    @SerialName("task_code") val taskCode: String,
    @SerialName("node_code") val nodeCode: String,
    val title: String,
    val description: String? = null,
    val required: Boolean,
    @SerialName("sort_order") val sortOrder: Int,
    @SerialName("estimated_duration_seconds") val estimatedDurationSeconds: Int? = null,
    @SerialName("completion_rule") val completionRule: CompletionRuleDto,
    val activities: List<ActivityBindingDto>,
)

@Serializable
data class ActivityBindingDto(
    @SerialName("activity_code") val activityCode: String,
    val required: Boolean,
    @SerialName("sort_order") val sortOrder: Int,
    @SerialName("config_override") val configOverride: JsonObject? = null,
)

@Serializable
data class CompletionRuleDto(
    val type: String,
    @SerialName("rule_version") val ruleVersion: Int,
    @SerialName("min_completed_activities") val minCompletedActivities: Int? = null,
    @SerialName("min_score") val minScore: Double? = null,
    @SerialName("watch_ratio") val watchRatio: Double? = null,
    @SerialName("min_play_count") val minPlayCount: Int? = null,
)

@Serializable
data class ActivityDto(
    @SerialName("schema_version") val schemaVersion: Int,
    @SerialName("activity_code") val activityCode: String,
    @SerialName("activity_type") val activityType: String,
    @SerialName("component_version") val componentVersion: String,
    val title: String? = null,
    val capabilities: CapabilitiesDto,
    @SerialName("completion_rule") val completionRule: CompletionRuleDto,
    val accessibility: JsonObject? = null,
    val config: JsonObject,
)

@Serializable
data class CapabilitiesDto(
    @SerialName("supported_inputs") val supportedInputs: List<String>,
    val pause: Boolean,
    val resume: Boolean,
    val checkpoint: Boolean,
)