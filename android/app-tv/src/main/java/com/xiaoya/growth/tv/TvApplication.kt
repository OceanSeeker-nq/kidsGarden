package com.xiaoya.growth.tv

import android.app.Application
import com.xiaoya.growth.backup.BackupManager
import dagger.hilt.android.HiltAndroidApp

@HiltAndroidApp
class TvApplication : Application() {
    override fun onCreate() {
        super.onCreate()
        // 家长在电视上选了「恢复备份」后，文件只是暂存；真正替换库在下次启动这里做，
        // 避免运行中把正在用的 SQLite 换掉（与平板 TabletApplication 同一套逻辑）。
        runCatching { BackupManager(this).applyPendingRestore() }
        // 启动页动画预热：电视解码与解析更慢，必须提前把 json 解好
        com.xiaoya.growth.brand.preloadBrandAnimations(this)
    }
}
