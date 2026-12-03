package com.xiaoya.growth.tablet.di

import android.content.Context
import com.xiaoya.growth.core.database.XiaoyaDatabase
import com.xiaoya.growth.data.ChildRepository
import com.xiaoya.growth.data.DemoSeeder
import com.xiaoya.growth.data.PackageImporter
import com.xiaoya.growth.data.PackageInstaller
import com.xiaoya.growth.data.PlanRepository
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object AppModule {

    @Provides @Singleton
    fun database(@ApplicationContext context: Context): XiaoyaDatabase = XiaoyaDatabase.build(context)

    @Provides @Singleton
    fun childRepository(db: XiaoyaDatabase): ChildRepository = ChildRepository(db)

    @Provides @Singleton
    fun packageImporter(db: XiaoyaDatabase): PackageImporter = PackageImporter(db)

    @Provides @Singleton
    fun planRepository(db: XiaoyaDatabase): PlanRepository = PlanRepository(db)

    @Provides @Singleton
    fun demoSeeder(db: XiaoyaDatabase, @ApplicationContext context: Context): DemoSeeder = DemoSeeder(db, context)

    @Provides @Singleton
    fun packageInstaller(db: XiaoyaDatabase, @ApplicationContext context: Context): PackageInstaller = PackageInstaller(db, context)

    @Provides @Singleton
    fun progressRecorder(db: XiaoyaDatabase): com.xiaoya.growth.data.ProgressRecorder = com.xiaoya.growth.data.ProgressRecorder(db)

    @Provides @Singleton
    fun backupManager(@ApplicationContext context: Context): com.xiaoya.growth.backup.BackupManager = com.xiaoya.growth.backup.BackupManager(context)

    @Provides @Singleton
    fun activityRecorder(db: XiaoyaDatabase): com.xiaoya.growth.data.ActivityRecorder = com.xiaoya.growth.data.ActivityRecorder(db)

    @Provides @Singleton
    fun subjectRepository(
        db: XiaoyaDatabase,
        @ApplicationContext context: Context,
    ): com.xiaoya.growth.data.SubjectRepository = com.xiaoya.growth.data.SubjectRepository(db, context)
}