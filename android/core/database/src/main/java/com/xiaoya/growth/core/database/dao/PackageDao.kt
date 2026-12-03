package com.xiaoya.growth.core.database.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Update
import com.xiaoya.growth.core.database.entity.ContentPackage
import com.xiaoya.growth.core.database.entity.PackageFile
import com.xiaoya.growth.core.database.entity.PackageInstallation
import com.xiaoya.growth.core.database.entity.PackageRelease
import com.xiaoya.growth.core.database.entity.Product
import com.xiaoya.growth.core.database.entity.ProductEnrollment

@Dao
interface PackageDao {
    @Insert suspend fun insertProduct(product: Product)
    @Insert suspend fun insertEnrollment(enrollment: ProductEnrollment)
    @Insert suspend fun insertPackage(pkg: ContentPackage)
    @Insert suspend fun insertRelease(release: PackageRelease)
    @Insert suspend fun insertInstallation(installation: PackageInstallation)
    @Insert suspend fun insertFiles(files: List<PackageFile>)
    @Update suspend fun updateInstallation(installation: PackageInstallation)

    /** 内容字段不可变（DDL 触发器守卫），仅允许生命周期 status 变更。 */
    @Query("UPDATE package_releases SET status = :status WHERE release_id = :releaseId")
    suspend fun setReleaseStatus(releaseId: String, status: String)

    @Query("SELECT * FROM products WHERE product_code = :code")
    suspend fun getProductByCode(code: String): Product?

    @Query("SELECT * FROM packages WHERE product_id = :productId AND package_code = :code")
    suspend fun getPackageByCode(productId: String, code: String): ContentPackage?

    @Query("SELECT * FROM package_releases WHERE package_id = :packageId AND version = :version")
    suspend fun getRelease(packageId: String, version: String): PackageRelease?

    @Query("SELECT * FROM package_releases WHERE package_id = :packageId ORDER BY created_at DESC")
    suspend fun listReleases(packageId: String): List<PackageRelease>

    @Query("SELECT * FROM package_installations WHERE package_id = :packageId AND is_active = 1")
    suspend fun getActiveInstallation(packageId: String): PackageInstallation?

    @Query("SELECT * FROM package_installations WHERE installation_id = :id")
    suspend fun getInstallation(id: String): PackageInstallation?

    @Query("SELECT * FROM package_files WHERE release_id = :releaseId")
    suspend fun listFiles(releaseId: String): List<PackageFile>

    @Query("SELECT * FROM product_enrollments WHERE profile_id = :profileId AND status = 'ACTIVE'")
    suspend fun listActiveEnrollments(profileId: String): List<ProductEnrollment>

    @Query("UPDATE package_installations SET is_active = 0 WHERE package_id = :packageId AND is_active = 1")
    suspend fun deactivateInstallations(packageId: String)

    @Query(
        "SELECT p.package_code AS packageCode, p.package_name AS packageName, r.version AS version, " +
            "i.install_path AS installPath, i.installed_at AS installedAt " +
            "FROM package_installations i " +
            "JOIN packages p ON p.package_id = i.package_id " +
            "JOIN package_releases r ON r.release_id = i.release_id " +
            "WHERE i.is_active = 1 ORDER BY i.installed_at DESC"
    )
    suspend fun listActiveInstallations(): List<InstalledPackageRow>
}

/** 家长端资源管理列表投影。 */
data class InstalledPackageRow(
    val packageCode: String,
    val packageName: String,
    val version: String,
    val installPath: String,
    val installedAt: Long?,
)