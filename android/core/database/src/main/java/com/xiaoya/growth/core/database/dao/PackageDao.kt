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
}