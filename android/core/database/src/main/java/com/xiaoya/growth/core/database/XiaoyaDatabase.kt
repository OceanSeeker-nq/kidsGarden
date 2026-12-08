package com.xiaoya.growth.core.database

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import com.xiaoya.growth.core.database.dao.CurriculumDao
import com.xiaoya.growth.core.database.dao.EventDao
import com.xiaoya.growth.core.database.dao.HouseholdDao
import com.xiaoya.growth.core.database.dao.LearningDao
import com.xiaoya.growth.core.database.dao.PackageDao
import com.xiaoya.growth.core.database.dao.SystemDao
import com.xiaoya.growth.core.database.entity.ActivityDefinition
import com.xiaoya.growth.core.database.entity.ActivityResult
import com.xiaoya.growth.core.database.entity.ActivitySession
import com.xiaoya.growth.core.database.entity.AppInstallation
import com.xiaoya.growth.core.database.entity.AppSetting
import com.xiaoya.growth.core.database.entity.BackupRecord
import com.xiaoya.growth.core.database.entity.Child
import com.xiaoya.growth.core.database.entity.ContentPackage
import com.xiaoya.growth.core.database.entity.CurriculumDefinition
import com.xiaoya.growth.core.database.entity.CurriculumNode
import com.xiaoya.growth.core.database.entity.CurriculumRelease
import com.xiaoya.growth.core.database.entity.Household
import com.xiaoya.growth.core.database.entity.LearningEvent
import com.xiaoya.growth.core.database.entity.LearningPlan
import com.xiaoya.growth.core.database.entity.LearningProfile
import com.xiaoya.growth.core.database.entity.PackageFile
import com.xiaoya.growth.core.database.entity.PackageInstallation
import com.xiaoya.growth.core.database.entity.PackageRelease
import com.xiaoya.growth.core.database.entity.Product
import com.xiaoya.growth.core.database.entity.ProductEnrollment
import com.xiaoya.growth.core.database.entity.Schedule
import com.xiaoya.growth.core.database.entity.SchemaMigration
import com.xiaoya.growth.core.database.entity.TaskActivityBinding
import com.xiaoya.growth.core.database.entity.TaskDefinition
import com.xiaoya.growth.core.database.entity.TaskInstance
import com.xiaoya.growth.core.database.entity.TaskProgress

/** 26 表 · version 2 · 建库走 DdlCallback（触发器来自原始 DDL），Entity 做类型安全映射。 */
@Database(
    entities = [
        AppSetting::class, Household::class, Child::class, LearningProfile::class,
        Product::class, ProductEnrollment::class, ContentPackage::class, PackageRelease::class,
        PackageInstallation::class, PackageFile::class,
        CurriculumDefinition::class, CurriculumRelease::class, CurriculumNode::class,
        ActivityDefinition::class, TaskDefinition::class, TaskActivityBinding::class,
        LearningPlan::class, Schedule::class, TaskInstance::class, TaskProgress::class,
        ActivitySession::class, ActivityResult::class,
        LearningEvent::class,
        SchemaMigration::class, BackupRecord::class, AppInstallation::class,
    ],
    version = 2,
    exportSchema = true,
)
abstract class XiaoyaDatabase : RoomDatabase() {
    abstract fun householdDao(): HouseholdDao
    abstract fun packageDao(): PackageDao
    abstract fun curriculumDao(): CurriculumDao
    abstract fun learningDao(): LearningDao
    abstract fun eventDao(): EventDao
    abstract fun systemDao(): SystemDao

    companion object {
        const val DB_NAME = "xiaoya_growth.db"

        fun build(context: Context): XiaoyaDatabase =
            Room.databaseBuilder(context.applicationContext, XiaoyaDatabase::class.java, DB_NAME)
                .addMigrations(MIGRATION_1_2)
                .addCallback(DdlCallback(context.applicationContext))
                .build()
    }
}