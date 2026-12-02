package com.xiaoya.growth.core.database.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

/** 2. Product and Package（6 表）。 */

@Entity(
    tableName = "products",
    indices = [
        Index(name = "uq_products_code", value = ["product_code"], unique = true),
        Index(name = "uq_products_id_code", value = ["product_id", "product_code"], unique = true),
    ],
)
data class Product(
    @PrimaryKey @ColumnInfo(name = "product_id") val productId: String,
    @ColumnInfo(name = "product_code") val productCode: String,
    @ColumnInfo(name = "product_name") val productName: String,
    @ColumnInfo(name = "description") val description: String?,
    @ColumnInfo(name = "icon_path") val iconPath: String?,
    @ColumnInfo(name = "status", defaultValue = "ACTIVE") val status: String = "ACTIVE",
    @ColumnInfo(name = "created_at") val createdAt: Long,
    @ColumnInfo(name = "updated_at") val updatedAt: Long,
)

@Entity(
    tableName = "product_enrollments",
    foreignKeys = [
        ForeignKey(entity = LearningProfile::class, parentColumns = ["profile_id"], childColumns = ["profile_id"], onDelete = ForeignKey.RESTRICT),
        ForeignKey(entity = Product::class, parentColumns = ["product_id"], childColumns = ["product_id"], onDelete = ForeignKey.RESTRICT),
    ],
    indices = [
        Index(name = "uq_enrollments_profile_product", value = ["profile_id", "product_id"], unique = true),
        Index(name = "uq_enrollments_id_profile_product", value = ["enrollment_id", "profile_id", "product_id"], unique = true),
        Index(name = "idx_enrollments_profile_status", value = ["profile_id", "status"]),
    ],
)
data class ProductEnrollment(
    @PrimaryKey @ColumnInfo(name = "enrollment_id") val enrollmentId: String,
    @ColumnInfo(name = "profile_id") val profileId: String,
    @ColumnInfo(name = "product_id") val productId: String,
    @ColumnInfo(name = "status", defaultValue = "ACTIVE") val status: String = "ACTIVE",
    @ColumnInfo(name = "enrolled_at") val enrolledAt: Long,
    @ColumnInfo(name = "updated_at") val updatedAt: Long,
)

@Entity(
    tableName = "packages",
    foreignKeys = [
        ForeignKey(entity = Product::class, parentColumns = ["product_id"], childColumns = ["product_id"], onDelete = ForeignKey.RESTRICT),
    ],
    indices = [
        Index(name = "uq_packages_product_code", value = ["product_id", "package_code"], unique = true),
        Index(name = "uq_packages_id_product", value = ["package_id", "product_id"], unique = true),
    ],
)
data class ContentPackage(
    @PrimaryKey @ColumnInfo(name = "package_id") val packageId: String,
    @ColumnInfo(name = "product_id") val productId: String,
    @ColumnInfo(name = "package_code") val packageCode: String,
    @ColumnInfo(name = "package_name") val packageName: String,
    @ColumnInfo(name = "description") val description: String?,
    @ColumnInfo(name = "status", defaultValue = "ACTIVE") val status: String = "ACTIVE",
    @ColumnInfo(name = "created_at") val createdAt: Long,
    @ColumnInfo(name = "updated_at") val updatedAt: Long,
)

@Entity(
    tableName = "package_releases",
    foreignKeys = [
        ForeignKey(entity = ContentPackage::class, parentColumns = ["package_id", "product_id"], childColumns = ["package_id", "product_id"], onDelete = ForeignKey.RESTRICT),
    ],
    indices = [
        Index(name = "uq_releases_package_version", value = ["package_id", "version"], unique = true),
        Index(name = "uq_releases_id_package", value = ["release_id", "package_id"], unique = true),
        Index(name = "uq_releases_id_product", value = ["release_id", "product_id"], unique = true),
        Index(name = "uq_releases_id_package_product", value = ["release_id", "package_id", "product_id"], unique = true),
        Index(name = "idx_package_releases_package", value = ["package_id", "created_at"]),
    ],
)
data class PackageRelease(
    @PrimaryKey @ColumnInfo(name = "release_id") val releaseId: String,
    @ColumnInfo(name = "package_id") val packageId: String,
    @ColumnInfo(name = "product_id") val productId: String,
    @ColumnInfo(name = "version") val version: String,
    @ColumnInfo(name = "schema_version") val schemaVersion: Int,
    @ColumnInfo(name = "min_app_version") val minAppVersion: String?,
    @ColumnInfo(name = "manifest_hash") val manifestHash: String,
    @ColumnInfo(name = "release_notes") val releaseNotes: String?,
    @ColumnInfo(name = "status", defaultValue = "AVAILABLE") val status: String = "AVAILABLE",
    @ColumnInfo(name = "published_at") val publishedAt: Long?,
    @ColumnInfo(name = "created_at") val createdAt: Long,
)

/**
 * 勘误 6.5：无 UPDATING；升级永远新建 installation 行。
 * 每包唯一活动安装：DDL 用部分唯一索引表达，Room 无法表达部分索引，
 * 改由 DdlCallback 的 trg_one_active_installation_* 触发器等价守卫。
 */
@Entity(
    tableName = "package_installations",
    foreignKeys = [
        ForeignKey(entity = PackageRelease::class, parentColumns = ["release_id", "package_id"], childColumns = ["release_id", "package_id"], onDelete = ForeignKey.RESTRICT),
    ],
    indices = [
        Index(name = "uq_installations_id_package", value = ["installation_id", "package_id"], unique = true),
        Index(name = "uq_installations_id_release", value = ["installation_id", "release_id"], unique = true),
    ],
)
data class PackageInstallation(
    @PrimaryKey @ColumnInfo(name = "installation_id") val installationId: String,
    @ColumnInfo(name = "package_id") val packageId: String,
    @ColumnInfo(name = "release_id") val releaseId: String,
    @ColumnInfo(name = "install_path") val installPath: String,
    @ColumnInfo(name = "status") val status: String,
    @ColumnInfo(name = "is_active", defaultValue = "0") val isActive: Boolean = false,
    @ColumnInfo(name = "installed_at") val installedAt: Long?,
    @ColumnInfo(name = "last_verified_at") val lastVerifiedAt: Long?,
    @ColumnInfo(name = "error_code") val errorCode: String?,
    @ColumnInfo(name = "error_message") val errorMessage: String?,
)

@Entity(
    tableName = "package_files",
    foreignKeys = [
        ForeignKey(entity = PackageRelease::class, parentColumns = ["release_id"], childColumns = ["release_id"], onDelete = ForeignKey.RESTRICT),
    ],
    indices = [
        Index(name = "uq_files_release_path", value = ["release_id", "relative_path"], unique = true),
        Index(name = "uq_files_id_release", value = ["file_id", "release_id"], unique = true),
        Index(name = "idx_package_files_release", value = ["release_id"]),
    ],
)
data class PackageFile(
    @PrimaryKey @ColumnInfo(name = "file_id") val fileId: String,
    @ColumnInfo(name = "release_id") val releaseId: String,
    @ColumnInfo(name = "relative_path") val relativePath: String,
    @ColumnInfo(name = "file_type") val fileType: String,
    @ColumnInfo(name = "sha256") val sha256: String,
    @ColumnInfo(name = "file_size") val fileSize: Long,
    @ColumnInfo(name = "required", defaultValue = "1") val required: Boolean = true,
    @ColumnInfo(name = "created_at") val createdAt: Long,
)