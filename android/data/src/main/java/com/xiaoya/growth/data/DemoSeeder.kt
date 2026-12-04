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
 * 首启种子：扫描 assets 下所有内置内容包（`<package_id>/<version>/manifest.json`）并逐个安装。
 * 平台化设计：内核不认内容类型（英语/数学/儿歌…都只是资源），只认包；
 * 新增内容只需往 content/builtin 放目录，代码零改动。
 *
 * 安装策略：
 * - 每个包按 manifest 版本记一个 setting（builtin_version_<packageId>），版本一致则跳过；
 * - 版本变化时重新导入资源，并只归档同一 product 系列的旧计划后重建，其他包的计划不受影响；
 * - 资源落到 filesDir/packages/<packageId>-<version>/，由 [resolveResource] 建立相对路径索引。
 */
class DemoSeeder(private val db: XiaoyaDatabase, private val context: Context) {

    private val json = Json { ignoreUnknownKeys = true }
    private val resourceIndex = LinkedHashMap<String, File>()

    /** 上次重建资源索引的时间，用于 miss 时的重建节流。 */
    private var lastIndexAt = 0L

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
        val repo = PlanRepository(db)
        if (installedVersion != null) {
            // 只归档同一包系列的旧计划，其他内容包照常进行
            repo.archiveActivePlans(profileId, LocalDate.now(), now, productId = result.productId)
        }
        repo.createPlan(
            profileId, result.productId, result.curriculumReleaseIds.first(),
            "${manifest.packageName} ${manifest.packageVersion}",
            ScheduleConfig(tasksPerDay = 2, daysPerWeek = 7), LocalDate.now(), now,
        )
        db.householdDao().upsertSetting(AppSetting(versionKey, manifest.packageVersion, updatedAt = now))
    }

    /** 资源相对路径 → 绝对文件，跨包查找；同名资源先安装者优先。 */
    fun resolveResource(rel: String): String {
        resourceIndex[rel]?.let { return it.absolutePath }
        // 索引可能是在包装完之前建的（首启时首页先渲染、内容包还在后台复制），
        // 也可能被刚导入的新包填漏了：miss 一次就重建，别让视频拿着一个不存在的路径去播。
        if (System.currentTimeMillis() - lastIndexAt > 2_000) {
            indexResources()
            lastIndexAt = System.currentTimeMillis()
        }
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
                val rel = it.relativeTo(pkgDir).invariantSeparatorsPath
                // 内置包目录是 <id>-<version>，rel 直接就是 resources/...
                resourceIndex.putIfAbsent(rel, it)
                // zip 导入的目录是 <id>/<version>，rel 会多带一段版本号，去掉它再存一份别名
                val head = rel.substringBefore('/', "")
                if (head.matches(VERSION_SEGMENT) && rel.contains('/')) {
                    resourceIndex.putIfAbsent(rel.substringAfter('/'), it)
                }
            }
        }
    }

    companion object {
        const val KEY_PROFILE = "demo_profile_id"
        private const val KEY_VERSION_PREFIX = "builtin_version_"

        /** zip 导入布局 packages/&lt;id&gt;/&lt;version&gt;/resources/...，用来识别多出来的版本段。 */
        private val VERSION_SEGMENT = Regex("\\d+\\.\\d+\\.\\d+")
    }
}
