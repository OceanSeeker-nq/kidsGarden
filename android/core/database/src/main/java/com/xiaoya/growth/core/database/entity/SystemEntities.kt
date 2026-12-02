package com.xiaoya.growth.core.database.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.PrimaryKey

/** 6. System and Backup（3 表）。 */

@Entity(tableName = "schema_migrations")
data class SchemaMigration(
    @PrimaryKey @ColumnInfo(name = "version") val version: Int,
    @ColumnInfo(name = "migration_name") val migrationName: String,
    @ColumnInfo(name = "checksum") val checksum: String,
    @ColumnInfo(name = "applied_at") val appliedAt: Long,
)

@Entity(tableName = "backup_records")
data class BackupRecord(
    @PrimaryKey @ColumnInfo(name = "backup_id") val backupId: String,
    @ColumnInfo(name = "backup_type") val backupType: String,
    @ColumnInfo(name = "file_uri") val fileUri: String,
    @ColumnInfo(name = "format_version") val formatVersion: Int,
    @ColumnInfo(name = "database_version") val databaseVersion: Int,
    @ColumnInfo(name = "file_size") val fileSize: Long?,
    @ColumnInfo(name = "checksum") val checksum: String?,
    @ColumnInfo(name = "status") val status: String,
    @ColumnInfo(name = "created_at") val createdAt: Long,
    @ColumnInfo(name = "completed_at") val completedAt: Long?,
    @ColumnInfo(name = "error_message") val errorMessage: String?,
)

@Entity(tableName = "app_installations")
data class AppInstallation(
    @PrimaryKey @ColumnInfo(name = "app_installation_id") val appInstallationId: String,
    @ColumnInfo(name = "first_installed_at") val firstInstalledAt: Long,
    @ColumnInfo(name = "last_started_at") val lastStartedAt: Long?,
    @ColumnInfo(name = "app_version") val appVersion: String,
    @ColumnInfo(name = "platform_version") val platformVersion: String?,
    @ColumnInfo(name = "created_at") val createdAt: Long,
)