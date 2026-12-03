package com.xiaoya.growth.backup

import android.content.Context
import java.io.File

/**
 * 数据备份（SQLite 文件级，完整且可跨设备迁移）。
 *
 * 导出：WAL checkpoint 后把 xiaoya_growth.db 复制到目标输出流。
 * 导入：只落地为 .restore 待还原文件，由下次应用启动时替换（避免覆盖正在使用的数据库）。
 */
class BackupManager(private val context: Context) {

    private val dbFile: File
        get() = context.getDatabasePath(DB_NAME)

    private val pendingRestore: File
        get() = File(context.filesDir, "$DB_NAME.restore")

    fun exportTo(out: java.io.OutputStream): Long {
        val db = dbFile
        if (!db.isFile) throw IllegalStateException("数据库尚不存在，暂无可备份数据")
        // 合并 WAL 到主库，保证单文件备份完整
        runCatching {
            android.database.sqlite.SQLiteDatabase.openDatabase(db.path, null, android.database.sqlite.SQLiteDatabase.OPEN_READWRITE)
                .use { it.rawQuery("PRAGMA wal_checkpoint(FULL)", null).use { c -> if (c.moveToFirst()) Unit } }
        }
        out.use { o -> db.inputStream().use { it.copyTo(o) } }
        return db.length()
    }

    /** 暂存待还原文件；返回文件大小。重启后由 Application 应用。 */
    fun stageRestore(input: java.io.InputStream): Long {
        val tmp = File(context.filesDir, "$DB_NAME.restore.tmp")
        input.use { i -> tmp.outputStream().use { i.copyTo(it) } }
        if (tmp.length() < 512 || !hasSqliteHeader(tmp)) {
            tmp.delete()
            throw IllegalStateException("所选文件不是有效的数据库备份")
        }
        if (pendingRestore.exists()) pendingRestore.delete()
        if (!tmp.renameTo(pendingRestore)) throw IllegalStateException("备份暂存失败")
        return pendingRestore.length()
    }

    fun hasPendingRestore(): Boolean = pendingRestore.isFile

    /** 由 Application 在打开数据库之前调用。 */
    fun applyPendingRestore() {
        if (!pendingRestore.isFile) return
        val db = dbFile
        db.parentFile?.mkdirs()
        File("${db.path}-wal").delete()
        File("${db.path}-shm").delete()
        File("${db.path}-journal").delete()
        if (db.exists()) db.delete()
        if (!pendingRestore.renameTo(db)) {
            pendingRestore.copyTo(db, overwrite = true)
            pendingRestore.delete()
        }
    }

    private fun hasSqliteHeader(f: File): Boolean {
        val header = ByteArray(16)
        f.inputStream().use { if (it.read(header) != 16) return false }
        return String(header) == "SQLite format 3\u0000"
    }

    companion object {
        const val DB_NAME = "xiaoya_growth.db"
    }
}