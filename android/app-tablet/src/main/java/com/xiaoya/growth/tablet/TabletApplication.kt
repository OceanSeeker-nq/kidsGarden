package com.xiaoya.growth.tablet

import android.app.Application
import com.xiaoya.growth.backup.BackupManager
import dagger.hilt.android.HiltAndroidApp

@HiltAndroidApp
class TabletApplication : Application() {
    override fun onCreate() {
        super.onCreate()
        // 若存在待还原备份，在数据库被打开前替换
        runCatching { BackupManager(this).applyPendingRestore() }
    }
}