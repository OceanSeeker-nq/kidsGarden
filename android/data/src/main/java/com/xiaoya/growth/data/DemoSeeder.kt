package com.xiaoya.growth.data

import android.content.Context
import com.xiaoya.growth.core.database.XiaoyaDatabase
import com.xiaoya.growth.core.database.entity.AppSetting
import com.xiaoya.growth.engine.packaging.ActivityDto
import com.xiaoya.growth.engine.packaging.CurriculumDto
import com.xiaoya.growth.engine.packaging.ManifestDto
import com.xiaoya.growth.engine.schedule.ScheduleConfig
import kotlinx.serialization.json.Json
import java.io.File
import java.security.MessageDigest
import java.time.LocalDate

/**
 * 首启种子：把内置示例英语包（assets）导入 + 建默认孩子/计划，让 Today 立即有真实任务。
 * 资源文件从 assets 拷贝到 filesDir/demo-package/，供 Coil/MediaPlayer 以绝对路径加载。
 * 仅首启执行一次（app_settings 记录 profileId）。
 */
class DemoSeeder(private val db: XiaoyaDatabase, private val context: Context) {

    private val json = Json { ignoreUnknownKeys = true }

    suspend fun seedIfNeeded(now: Long = System.currentTimeMillis()): String {
        db.householdDao().getSetting(KEY_PROFILE)?.settingValue?.let { return it }

        val manifestBytes = context.assets.open("manifest.json").readBytes()
        val manifest = json.decodeFromString(ManifestDto.serializer(), String(manifestBytes))
        val curricula = manifest.curricula.associateWith { path ->
            json.decodeFromString(CurriculumDto.serializer(), String(context.assets.open(path).readBytes()))
        }
        val activities = manifest.activities.associateWith { path ->
            json.decodeFromString(ActivityDto.serializer(), String(context.assets.open(path).readBytes()))
        }
        val base = File(context.filesDir, "demo-package")
        manifest.files.forEach { f ->
            val out = File(base, f.path)
            out.parentFile?.mkdirs()
            context.assets.open(f.path).use { input -> out.outputStream().use { input.copyTo(it) } }
        }
        val filePaths = manifest.files.map { it.path }.toSet()
        val hash = MessageDigest.getInstance("SHA-256").digest(manifestBytes)
            .joinToString("") { "%02x".format(it) }

        val result = PackageImporter(db).import(manifest, curricula, activities, filePaths, hash, now)
        val child = ChildRepository(db).createChild("我家", "小宝", now)
        PlanRepository(db).createPlan(
            child.profileId, result.productId, result.curriculumReleaseIds[0],
            "水果计划", ScheduleConfig(tasksPerDay = 2, daysPerWeek = 7), LocalDate.now(), now,
        )
        db.householdDao().upsertSetting(AppSetting(KEY_PROFILE, child.profileId, updatedAt = now))
        return child.profileId
    }

    fun resolveResource(rel: String): String = File(context.filesDir, "demo-package/$rel").absolutePath

    companion object {
        const val KEY_PROFILE = "demo_profile_id"
    }
}