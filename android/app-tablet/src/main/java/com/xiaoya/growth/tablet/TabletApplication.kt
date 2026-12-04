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
        // 启动页动画预热：解析放到这儿，Compose 首帧就能拿到缓存
        com.xiaoya.growth.brand.preloadBrandAnimations(this)
    }
}