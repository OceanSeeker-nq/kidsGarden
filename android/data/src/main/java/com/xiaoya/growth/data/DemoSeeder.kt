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
 * 首启种子：扫描 assets 下所有内置课程包（`<package_id>/<version>/manifest.json`）并逐个安装。
 * 平台化设计：内核不认识"英语"或"数学"，只认包；新增学科只需往 content/builtin 放目录。
 *
 * 安装策略：
 * - 每个包按 manifest 版本记一个 setting（builtin_version_<packageId>），版本一致则跳过；
 * - 版本变化时重新导入资源，并只归档该 product 的旧计划后重建，其他学科的计划不受影响；
 * - 资源落到 filesDir/packages/<packageId>-<version>/，由 [resolveResource] 建立相对路径索引。
 */
class DemoSeeder(private val db: XiaoyaDatabase, private val context: Context) {

    private val json = Json { ignoreUnknownKeys = true }
    private val resourceIndex = LinkedHashMap<String, File>()

    suspend fun seedIfNeeded(now: Long = System.currentTimeMillis()): String? {
        val existingProfileId = db.householdDao().getSetting(KEY_PROFILE)?.settingValue
        val packages = discoverBuiltinPackages()
        if (packages.isEmpty()) return existingProfileId

        val profileId = existingProfileId ?: run {
            val child = ChildRepository(db).createChild("我家", "小宝", "panda", now)
            db.householdDao().upsertSetting(AppSetting(KEY_PROFILE, child.profileId, updatedAt = now))
            child.profileId
        }

        packages.forEach { (assetDir, manifest) ->
            runCatching { installPackage(assetDir, manifest, profileId, now) }
        }
        indexResources()
        return profileId
    }

    /** assets 形如 `english-basic/1.2.0/manifest.json`；只认两级且带 manifest 的目录。 */
    private fun discoverBuiltinPackages(): List<Pair<String, ManifestDto>> {
        val found = mutableListOf<Pair<String, ManifestDto>>()
        val topDirs = context.assets.list("") ?: return found
        for (first in topDirs) {
            val secondDirs = runCatching { context.assets.list(first) }.getOrNull() ?: continue
            for (second in secondDirs) {
                val path = "$first/$second/manifest.json"
                val bytes = runCatching { context.assets.open(path).readBytes() }.getOrNull() ?: continue
                val manifest = runCatching {
                    json.decodeFromString(ManifestDto.serializer(), String(bytes))
                }.getOrNull() ?: continue
                found += "$first/$second" to manifest
            }
        }
        return found
    }

    private suspend fun installPackage(
        assetDir: String,
        manifest: ManifestDto,
        profileId: String,
        now: Long,
    ) {
        val versionKey = KEY_VERSION_PREFIX + manifest.packageId
        val installedVersion = db.householdDao().getSetting(versionKey)?.settingValue

        val curricula = manifest.curricula.associateWith { path ->
            json.decodeFromString(CurriculumDto.serializer(), String(context.assets.open("$assetDir/$path").readBytes()))
        }
        val activities = manifest.activities.associateWith { path ->
            json.decodeFromString(ActivityDto.serializer(), String(context.assets.open("$assetDir/$path").readBytes()))
        }

        val base = File(context.filesDir, "packages/${manifest.packageId}-${manifest.packageVersion}")
        manifest.files.forEach { f ->
            val out = File(base, f.path)
            if (out.exists() && out.length() == f.size) return@forEach
            out.parentFile?.mkdirs()
            context.assets.open("$assetDir/${f.path}").use { input -> out.outputStream().use { input.copyTo(it) } }
        }

        if (installedVersion == manifest.packageVersion) return

        val filePaths = manifest.files.map { it.path }.toSet()
        val hash = MessageDigest.getInstance("SHA-256")
            .digest(json.encodeToString(ManifestDto.serializer(), manifest).toByteArray())
            .joinToString("") { "%02x".format(it) }

        val result = PackageImporter(db).import(manifest, curricula, activities, filePaths, hash, now, profileId)
        db.householdDao().upsertSetting(AppSetting(versionKey, manifest.packageVersion, updatedAt = now))
        // 家长卸载过的科目：只补回资源，保持停用，不自动重新排课。
        if (db.packageDao().getProduct(result.productId)?.status == "DISABLED") return
        val repo = PlanRepository(db)
        if (installedVersion != null) {
            // 仅归档同一学科的旧计划，其他课程照常进行
            repo.archiveActivePlans(profileId, LocalDate.now(), now, productId = result.productId)
        }
        repo.createPlan(
            profileId, result.productId, result.curriculumReleaseIds.first(),
            "${manifest.packageName} ${manifest.packageVersion}",
            ScheduleConfig(tasksPerDay = 2, daysPerWeek = 7), LocalDate.now(), now,
        )
    }

    /** 资源相对路径 → 绝对文件，跨包查找；同名资源先安装者优先。 */
    fun resolveResource(rel: String): String {
        if (resourceIndex.isEmpty()) indexResources()
        resourceIndex[rel]?.let { return it.absolutePath }
        val legacy = File(context.filesDir, "demo-package/$rel")
        return legacy.absolutePath
    }

    private fun indexResources() {
        resourceIndex.clear()
        File(context.filesDir, "demo-package").takeIf { it.isDirectory }?.let { legacy ->
            legacy.walkTopDown().filter { it.isFile }.forEach {
                resourceIndex.putIfAbsent(it.relativeTo(legacy).invariantSeparatorsPath, it)
            }
        }
        File(context.filesDir, "packages").takeIf { it.isDirectory }?.listFiles()?.forEach { pkgDir ->
            pkgDir.walkTopDown().filter { it.isFile }.forEach {
                resourceIndex.putIfAbsent(it.relativeTo(pkgDir).invariantSeparatorsPath, it)
            }
        }
    }

    companion object {
        const val KEY_PROFILE = "demo_profile_id"
        const val KEY_VERSION_PREFIX = "builtin_version_"
    }
}
