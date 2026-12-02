package com.xiaoya.growth.engine.packaging

import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.jsonPrimitive

/**
 * 资源包安装校验器（对齐 tools/package-tool.py 与 schemas/）。
 * 纯结构 / 引用完整性校验；文件哈希比对由调用方提供 filePaths 与哈希回调完成。
 * 返回错误清单，空列表 = 通过。
 */
class PackageValidator {

    private val codeRe = Regex("^[a-z0-9][a-z0-9_-]{0,63}$")
    private val manifestCodeRe = Regex("^[a-z0-9][a-z0-9-]{0,63}$")
    private val semverRe = Regex("^\\d+\\.\\d+\\.\\d+$")
    private val shaRe = Regex("^[a-f0-9]{64}$")
    private val curriculumPathRe = Regex("^curriculum/[A-Za-z0-9._-]+\\.json$")
    private val activityPathRe = Regex("^activities/[A-Za-z0-9._-]+\\.json$")
    private val resourcePathRe = Regex("^resources/[A-Za-z0-9._/-]+$")
    private val nodeTypes = setOf("MODULE", "UNIT", "LESSON", "TASK_GROUP")
    private val activityTypes = setOf("vocabulary_card", "image_choice", "audio_recognition", "video_lesson", "quiz")
    private val taskRuleTypes = setOf("ALL_REQUIRED", "ANY_REQUIRED", "THRESHOLD", "MIN_SCORE", "MANUAL")
    private val activityRuleTypes = setOf("CARDS_ALL_SEEN", "ROUNDS_ALL_ANSWERED", "MIN_SCORE", "WATCH_RATIO", "PLAY_COUNT")

    fun validate(
        manifest: ManifestDto,
        curricula: Map<String, CurriculumDto>,
        activities: Map<String, ActivityDto>,
        filePaths: Set<String>,
    ): List<String> {
        val errors = mutableListOf<String>()
        validateManifest(manifest, filePaths, errors)
        curricula.forEach { (path, c) -> validateCurriculum(path, c, activities, filePaths, errors) }
        activities.forEach { (path, a) -> validateActivity(path, a, filePaths, errors) }
        return errors
    }

    private fun validateManifest(m: ManifestDto, filePaths: Set<String>, errors: MutableList<String>) {
        if (m.manifestVersion != "1.0") errors += "manifest_version 必须为 1.0"
        if (m.schemaVersion < 1) errors += "schema_version 必须 >= 1"
        if (!manifestCodeRe.matches(m.packageId)) errors += "package_id 非法 code: ${m.packageId}"
        if (!manifestCodeRe.matches(m.productId)) errors += "product_id 非法 code: ${m.productId}"
        if (!semverRe.matches(m.packageVersion)) errors += "package_version 非法 semver: ${m.packageVersion}"
        m.minAppVersion?.let { if (!semverRe.matches(it)) errors += "min_app_version 非法 semver: $it" }
        if (m.curricula.isEmpty()) errors += "curricula 不能为空"
        if (m.activities.isEmpty()) errors += "activities 不能为空"
        m.curricula.forEach { p ->
            if (!curriculumPathRe.matches(p)) errors += "curriculum 路径非法: $p"
            if (p !in filePaths) errors += "curriculum 文件缺失: $p"
        }
        m.activities.forEach { p ->
            if (!activityPathRe.matches(p)) errors += "activity 路径非法: $p"
            if (p !in filePaths) errors += "activity 文件缺失: $p"
        }
        m.icon?.let {
            if (!resourcePathRe.matches(it)) errors += "icon 路径非法: $it"
            if (it !in filePaths) errors += "icon 文件缺失: $it"
        }
        if (m.files.isEmpty()) errors += "files 清单不能为空"
        m.files.forEach { f ->
            if (f.path.contains("..") || f.path.startsWith("/")) errors += "文件路径不安全: ${f.path}"
            if (!shaRe.matches(f.sha256)) errors += "sha256 非法: ${f.path}"
            if (f.size < 0) errors += "size 负数: ${f.path}"
            if (f.path !in filePaths) errors += "files 清单文件缺失: ${f.path}"
        }
    }

    private fun validateCurriculum(
        path: String, c: CurriculumDto, activities: Map<String, ActivityDto>,
        filePaths: Set<String>, errors: MutableList<String>,
    ) {
        if (c.schemaVersion != 1) errors += "$path schema_version 必须为 1"
        if (!codeRe.matches(c.curriculumId)) errors += "$path curriculum_id 非法"
        if (!semverRe.matches(c.version)) errors += "$path version 非法 semver"
        if (c.nodes.isEmpty()) errors += "$path nodes 不能为空"
        if (c.tasks.isEmpty()) errors += "$path tasks 不能为空"

        val nodeCodes = mutableSetOf<String>()
        val parentMap = mutableMapOf<String, String?>()
        c.nodes.forEach { n ->
            if (!codeRe.matches(n.nodeCode)) errors += "$path node_code 非法: ${n.nodeCode}"
            if (!nodeCodes.add(n.nodeCode)) errors += "$path node_code 重复: ${n.nodeCode}"
            if (n.nodeType !in nodeTypes) errors += "$path node_type 非法: ${n.nodeType}"
            if (n.sortOrder < 0) errors += "$path sort_order 负数: ${n.nodeCode}"
            n.cover?.let { if (it !in filePaths) errors += "$path cover 缺失: $it" }
            parentMap[n.nodeCode] = n.parentCode
        }
        // parent 引用存在 + 无循环
        c.nodes.forEach { n ->
            n.parentCode?.let { p ->
                if (p !in nodeCodes) errors += "$path parent_code 不存在: $p"
                else {
                    val seen = mutableSetOf<String>()
                    var cur: String? = n.nodeCode
                    while (cur != null) {
                        if (!seen.add(cur)) { errors += "$path 节点循环: ${n.nodeCode}"; break }
                        cur = parentMap[cur]
                    }
                }
            }
        }
        val taskCodes = mutableSetOf<String>()
        c.tasks.forEach { t ->
            if (!codeRe.matches(t.taskCode)) errors += "$path task_code 非法: ${t.taskCode}"
            if (!taskCodes.add(t.taskCode)) errors += "$path task_code 重复: ${t.taskCode}"
            if (t.nodeCode !in nodeCodes) errors += "$path task 指向不存在节点: ${t.nodeCode}"
            if (t.sortOrder < 0) errors += "$path task sort_order 负数"
            t.estimatedDurationSeconds?.let { if (it < 0) errors += "$path estimated_duration 负数" }
            validateRule(t.completionRule, taskRuleTypes, "$path task ${t.taskCode}", errors)
            if (t.activities.isEmpty()) errors += "$path task ${t.taskCode} activities 为空"
            val bound = mutableSetOf<String>()
            t.activities.forEach { b ->
                if (!codeRe.matches(b.activityCode)) errors += "$path binding activity_code 非法"
                if (!bound.add(b.activityCode)) errors += "$path task ${t.taskCode} 活动重复绑定: ${b.activityCode}"
                if (activities.values.none { it.activityCode == b.activityCode })
                    errors += "$path task ${t.taskCode} 绑定活动不存在: ${b.activityCode}"
            }
        }
    }

    private fun validateActivity(path: String, a: ActivityDto, filePaths: Set<String>, errors: MutableList<String>) {
        if (a.schemaVersion != 1) errors += "$path schema_version 必须为 1"
        if (!codeRe.matches(a.activityCode)) errors += "$path activity_code 非法"
        if (a.activityType !in activityTypes) errors += "$path activity_type 非法: ${a.activityType}"
        if (!semverRe.matches(a.componentVersion)) errors += "$path component_version 非法 semver"
        if (a.capabilities.supportedInputs.isEmpty()) errors += "$path supported_inputs 为空"
        a.capabilities.supportedInputs.forEach { if (it !in setOf("touch", "dpad")) errors += "$path supported_input 非法: $it" }
        validateRule(a.completionRule, activityRuleTypes, "$path activity", errors)
        extractResourcePaths(a.config).forEach { r ->
            if (!resourcePathRe.matches(r)) errors += "$path config 资源路径非法: $r"
            if (r !in filePaths) errors += "$path config 资源缺失: $r"
        }
    }

    private fun validateRule(rule: CompletionRuleDto, allowed: Set<String>, where: String, errors: MutableList<String>) {
        if (rule.type !in allowed) errors += "$where completion_rule.type 非法: ${rule.type}"
        if (rule.ruleVersion < 1) errors += "$where rule_version 必须 >= 1"
        when (rule.type) {
            "THRESHOLD" -> if (rule.minCompletedActivities == null) errors += "$where THRESHOLD 缺 min_completed_activities"
            "MIN_SCORE" -> if (rule.minScore == null) errors += "$where MIN_SCORE 缺 min_score"
            "WATCH_RATIO" -> if (rule.watchRatio == null) errors += "$where WATCH_RATIO 缺 watch_ratio"
            "PLAY_COUNT" -> if (rule.minPlayCount == null) errors += "$where PLAY_COUNT 缺 min_play_count"
        }
        rule.minScore?.let { if (it < 0 || it > 1) errors += "$where min_score 越界" }
        rule.watchRatio?.let { if (it < 0 || it > 1) errors += "$where watch_ratio 越界" }
    }

    private fun extractResourcePaths(element: JsonElement): List<String> {
        val out = mutableListOf<String>()
        fun walk(e: JsonElement) {
            when (e) {
                is JsonObject -> e.values.forEach { walk(it) }
                is JsonArray -> e.forEach { walk(it) }
                is JsonPrimitive -> if (e.isString) {
                    val s = e.jsonPrimitive.content
                    if (s.startsWith("resources/")) out += s
                }
                else -> {}
            }
        }
        walk(element)
        return out
    }
}