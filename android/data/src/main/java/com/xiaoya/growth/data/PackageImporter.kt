package com.xiaoya.growth.data

import com.xiaoya.growth.core.database.XiaoyaDatabase
import com.xiaoya.growth.core.database.entity.ActivityDefinition
import com.xiaoya.growth.core.database.entity.ContentPackage
import com.xiaoya.growth.core.database.entity.CurriculumDefinition
import com.xiaoya.growth.core.database.entity.CurriculumNode
import com.xiaoya.growth.core.database.entity.CurriculumRelease
import com.xiaoya.growth.core.database.entity.PackageFile
import com.xiaoya.growth.core.database.entity.PackageRelease
import com.xiaoya.growth.core.database.entity.Product
import com.xiaoya.growth.core.database.entity.TaskActivityBinding
import com.xiaoya.growth.core.database.entity.TaskDefinition
import com.xiaoya.growth.engine.packaging.ActivityDto
import com.xiaoya.growth.engine.packaging.CompletionRuleDto
import com.xiaoya.growth.engine.packaging.CurriculumDto
import com.xiaoya.growth.engine.packaging.ManifestDto
import com.xiaoya.growth.engine.packaging.PackageValidator
import kotlinx.serialization.json.Json
import java.util.UUID

data class ImportResult(
    val productId: String,
    val packageId: String,
    val releaseId: String,
    val curriculumReleaseIds: List<String>,
)

/** 资源包导入：校验通过后把 DTO 落库（业务 code → 应用生成 UUID）。 */
class PackageImporter(
    private val db: XiaoyaDatabase,
    private val validator: PackageValidator = PackageValidator(),
) {
    private val json = Json { ignoreUnknownKeys = true }

    suspend fun import(
        manifest: ManifestDto,
        curricula: Map<String, CurriculumDto>,
        activities: Map<String, ActivityDto>,
        filePaths: Set<String>,
        manifestHash: String,
        now: Long = System.currentTimeMillis(),
        profileId: String? = null,
    ): ImportResult {
        val errors = validator.validate(manifest, curricula, activities, filePaths)
        require(errors.isEmpty()) { "资源包校验失败: ${errors.joinToString("; ")}" }

        val productId = db.packageDao().getProductByCode(manifest.productId)?.productId
            ?: UUID.randomUUID().toString().also {
                db.packageDao().insertProduct(
                    Product(it, manifest.productId, manifest.productName, manifest.description, manifest.icon, createdAt = now, updatedAt = now)
                )
            }
        val packageId = db.packageDao().getPackageByCode(productId, manifest.packageId)?.packageId
            ?: UUID.randomUUID().toString().also {
                db.packageDao().insertPackage(
                    ContentPackage(it, productId, manifest.packageId, manifest.packageName, manifest.description, createdAt = now, updatedAt = now)
                )
            }
        val releaseId = UUID.randomUUID().toString()
        db.packageDao().insertRelease(
            PackageRelease(releaseId, packageId, productId, manifest.packageVersion, manifest.schemaVersion, manifest.minAppVersion, manifestHash, manifest.releaseNotes, publishedAt = now, createdAt = now)
        )
        db.packageDao().insertFiles(
            manifest.files.map { f ->
                PackageFile(UUID.randomUUID().toString(), releaseId, f.path, fileType(f.path), f.sha256, f.size, f.required, now)
            }
        )

        val activityIdByCode = mutableMapOf<String, String>()
        activities.values.forEach { a ->
            val id = UUID.randomUUID().toString()
            activityIdByCode[a.activityCode] = id
            db.curriculumDao().insertActivityDefinition(
                ActivityDefinition(
                    id, releaseId, a.activityCode, a.activityType, a.schemaVersion, a.componentVersion,
                    a.config.toString(), null, null,
                    json.encodeToString(CompletionRuleDto.serializer(), a.completionRule),
                    a.accessibility?.toString() ?: "{}", now,
                )
            )
        }

        val curriculumReleaseIds = mutableListOf<String>()
        curricula.values.forEach { c ->
            val curriculumId = db.curriculumDao().getDefinition(productId, c.curriculumId)?.curriculumId
                ?: UUID.randomUUID().toString().also {
                    db.curriculumDao().insertDefinition(CurriculumDefinition(it, productId, c.curriculumId, c.curriculumName, c.description, now))
                }
            val curriculumReleaseId = UUID.randomUUID().toString()
            curriculumReleaseIds += curriculumReleaseId
            db.curriculumDao().insertRelease(
                CurriculumRelease(curriculumReleaseId, curriculumId, productId, releaseId, c.version, publishedAt = now, createdAt = now)
            )
            val nodeIdByCode = mutableMapOf<String, String>()
            c.nodes.forEach { n -> nodeIdByCode[n.nodeCode] = UUID.randomUUID().toString() }
            db.curriculumDao().insertNodes(
                c.nodes.map { n ->
                    CurriculumNode(
                        nodeIdByCode.getValue(n.nodeCode), curriculumReleaseId,
                        n.parentCode?.let { nodeIdByCode[it] }, n.nodeType, n.nodeCode, n.title,
                        n.description, n.sortOrder, n.config?.toString() ?: "{}", now,
                    )
                }
            )
            c.tasks.forEach { t ->
                val taskDefId = UUID.randomUUID().toString()
                db.curriculumDao().insertTaskDefinition(
                    TaskDefinition(
                        taskDefId, curriculumReleaseId, releaseId, nodeIdByCode.getValue(t.nodeCode),
                        t.taskCode, t.title, t.description, t.required,
                        json.encodeToString(CompletionRuleDto.serializer(), t.completionRule),
                        t.estimatedDurationSeconds, t.sortOrder, now,
                    )
                )
                db.curriculumDao().insertBindings(
                    t.activities.map { b ->
                        TaskActivityBinding(
                            UUID.randomUUID().toString(), taskDefId, curriculumReleaseId, releaseId,
                            activityIdByCode.getValue(b.activityCode), b.sortOrder, b.required,
                            b.configOverride?.toString() ?: "{}",
                        )
                    }
                )
            }
        }
        return ImportResult(productId, packageId, releaseId, curriculumReleaseIds).also {
            if (profileId != null) {
                EventRecorder(db).record(
                    profileId = profileId,
                    eventType = EventRecorder.PACKAGE_INSTALLED,
                    aggregateType = "package_release",
                    aggregateId = releaseId,
                    payloadJson = "{\"package_code\":\"${manifest.packageId}\",\"version\":\"${manifest.packageVersion}\"}",
                    now = now,
                )
            }
        }
    }

    private fun fileType(path: String): String = when (path.substringAfterLast('.', "").lowercase()) {
        "png", "jpg", "jpeg", "webp" -> "IMAGE"
        "mp3", "wav", "ogg", "m4a" -> "AUDIO"
        "mp4", "webm" -> "VIDEO"
        "json" -> "JSON"
        "ttf", "otf", "woff", "woff2" -> "FONT"
        else -> "OTHER"
    }
}