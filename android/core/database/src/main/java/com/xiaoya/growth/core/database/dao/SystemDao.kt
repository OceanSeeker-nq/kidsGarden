package com.xiaoya.growth.core.database.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import com.xiaoya.growth.core.database.entity.AppInstallation
import com.xiaoya.growth.core.database.entity.BackupRecord
import com.xiaoya.growth.core.database.entity.SchemaMigration

@Dao
interface SystemDao {
    @Insert suspend fun insertMigration(migration: SchemaMigration)
    @Insert suspend fun insertBackup(record: BackupRecord)
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun upsertAppInstallation(installation: AppInstallation)
    @Update suspend fun updateBackup(record: BackupRecord)

    @Query("SELECT * FROM schema_migrations ORDER BY version")
    suspend fun listMigrations(): List<SchemaMigration>

    @Query("SELECT * FROM backup_records ORDER BY created_at DESC")
    suspend fun listBackups(): List<BackupRecord>

    @Query("SELECT * FROM app_installations LIMIT 1")
    suspend fun getAppInstallation(): AppInstallation?
}