package com.xiaoya.growth.data

import android.content.Context
import com.xiaoya.growth.core.database.XiaoyaDatabase
import com.xiaoya.growth.core.database.entity.PackageInstallation
import com.xiaoya.growth.engine.packaging.ActivityDto
import com.xiaoya.growth.engine.packaging.CurriculumDto
import com.xiaoya.growth.engine.packaging.ManifestDto
import kotlinx.serialization.json.Json
import java.io.File
import java.security.MessageDigest
import java.util.UUID
import java.util.zip.ZipInputStream

data class InstallOutcome(
    val productId: String,
    val packageId: String,
    val releaseId: String,
    val packageCode: String,
    val packageName: String,
    val version: String,
    val installPath: String,
)

class PackageInstallException(message: String) : Exception(message)

/**
 * 从本地 zip 安装资源包：解压 → 定位包根 → 读取 manifest/课程/活动 → 校验 → 落盘 → 落库安装记录。
 * 纯本地无后端；zip 内路径做越界防护。
 */
class PackageInstaller(
    private val db: XiaoyaDatabase,
    private val context: Context,
    private val importer: PackageImporter = PackageImporter(db),
) {
    private val json = Json { ignoreUnknownKeys = true }

    suspend fun installFromZip(zipFile: File, now: Long = System.currentTimeMillis(), profileId: String? = null): InstallOutcome {
        val staging = File(context.cacheDir, "pkg-staging-${UUID.randomUUID()}")
        staging.mkdirs()
        try {
            unzip(zipFile, staging)
            val root = findPackageRoot(staging)
            val manifestFile = File(root, "manifest.json")
            if (!manifestFile.isFile) throw PackageInstallException("压缩包内缺少 manifest.json")
            val manifestBytes = manifestFile.readBytes()
            val manifest = decode<ManifestDto>(manifestBytes) { "manifest.json 解析失败: $it" }

            val curricula = manifest.curricula.associateWith { path ->
                val f = File(root, path)
                if (!f.isFile) throw PackageInstallException("缺少课程文件: $path")
                decode<CurriculumDto>(f.readBytes()) { "课程文件解析失败($path): $it" }
            }
            val activities = manifest.activities.associateWith { path ->
                val f = File(root, path)
                if (!f.isFile) throw PackageInstallException("缺少活动文件: $path")
                decode<ActivityDto>(f.readBytes()) { "活动文件解析失败($path): $it" }
            }
            val actualPaths = collectRelativePaths(root)
            val hash = sha256(manifestBytes)

            val target = File(context.filesDir, "packages/${manifest.packageId}/${manifest.packageVersion}")
            if (target.exists()) target.deleteRecursively()
            target.parentFile?.mkdirs()
            if (!root.renameTo(target)) root.copyRecursively(target, overwrite = true)

            val result = importer.import(manifest, curricula, activities, actualPaths, hash, now, profileId)
            db.packageDao().deactivateInstallations(result.packageId)
            db.packageDao().insertInstallation(
                PackageInstallation(
                    installationId = UUID.randomUUID().toString(),
                    packageId = result.packageId,
                    releaseId = result.releaseId,
                    installPath = target.absolutePath,
                    status = "INSTALLED",
                    isActive = true,
                    installedAt = now,
                    lastVerifiedAt = now,
                    errorCode = null,
                    errorMessage = null,
                )
            )
            db.packageDao().setReleaseStatus(result.releaseId, "INSTALLED")
            return InstallOutcome(
                result.productId, result.packageId, result.releaseId,
                manifest.packageId, manifest.packageName, manifest.packageVersion, target.absolutePath,
            )
        } finally {
            staging.deleteRecursively()
        }
    }

    private inline fun <reified T> decode(bytes: ByteArray, onError: (String) -> String): T =
        runCatching { json.decodeFromString<T>(String(bytes)) }.getOrElse { throw PackageInstallException(onError(it.message ?: "未知错误")) }

    private fun unzip(zipFile: File, dest: File): Set<String> {
        val destPath = dest.canonicalPath
        val paths = mutableSetOf<String>()
        ZipInputStream(zipFile.inputStream().buffered()).use { zin ->
            var entry = zin.nextEntry
            while (entry != null) {
                val name = entry.name.replace('\\', '/')
                if (name.isNotBlank() && !name.endsWith("/")) {
                    val out = File(dest, name)
                    if (!out.canonicalPath.startsWith(destPath)) {
                        throw PackageInstallException("压缩包含非法路径: $name")
                    }
                    out.parentFile?.mkdirs()
                    out.outputStream().use { zin.copyTo(it) }
                    paths += name
                }
                zin.closeEntry()
                entry = zin.nextEntry
            }
        }
        if (paths.isEmpty()) throw PackageInstallException("压缩包为空")
        return paths
    }

    /** 兼容 zip 内含单层顶层目录的打包方式。 */
    private fun findPackageRoot(dir: File): File {
        if (File(dir, "manifest.json").isFile) return dir
        val children = dir.listFiles()?.filter { it.isDirectory }.orEmpty()
        if (children.size == 1 && File(children[0], "manifest.json").isFile) return children[0]
        throw PackageInstallException("未找到包根目录（manifest.json 应在压缩包根或唯一一级目录下）")
    }

    private fun collectRelativePaths(root: File): Set<String> {
        val rootPath = root.toPath()
        return root.walkTopDown()
            .filter { it.isFile }
            .map { rootPath.relativize(it.toPath()).toString().replace('\\', '/') }
            .toSet()
    }

    private fun sha256(bytes: ByteArray): String =
        MessageDigest.getInstance("SHA-256").digest(bytes).joinToString("") { "%02x".format(it) }
}