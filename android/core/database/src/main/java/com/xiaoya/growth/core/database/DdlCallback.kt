package com.xiaoya.growth.core.database

import android.content.Context
import androidx.room.RoomDatabase
import androidx.sqlite.db.SupportSQLiteDatabase
import java.security.MessageDigest

/**
 * 以仓库 database/001_initial_schema.sql 为唯一建库来源。
 *
 * Room 先按 Entity 预建表；本回调随后删除这些空表并执行原始 DDL，
 * 从而完整保留 CHECK 约束、部分唯一索引与 8 个触发器（Room 注解无法表达的部分）。
 * 再执行 002 初始化，并把 schema_migrations.checksum 回填为 001 的真实 SHA-256。
 * Room 的 schema 校验在回调之后运行：Entity 必须与 DDL 逐列对齐（由 CI Robolectric 测试守卫）。
 */
class DdlCallback(private val context: Context) : RoomDatabase.Callback() {

    override fun onCreate(db: SupportSQLiteDatabase) {
        // 删除 Room 预建表（均为空表，RESTRICT 外键无阻碍）；保留 room_master_table / android_metadata
        db.query(
            "SELECT name FROM sqlite_master WHERE type = 'table' " +
                "AND name NOT LIKE 'sqlite_%' AND name NOT IN ('room_master_table', 'android_metadata')"
        ).use { cursor ->
            val names = mutableListOf<String>()
            while (cursor.moveToNext()) names.add(cursor.getString(0))
            names.forEach { db.execSQL("DROP TABLE IF EXISTS `$it`") }
        }

        val schema001 = readAsset("schema/001_initial_schema.sql")
        SqlScriptExecutor.execute(db, schema001)
        SqlScriptExecutor.execute(db, readAsset("schema/002_init_settings.sql"))

        val checksum = MessageDigest.getInstance("SHA-256")
            .digest(schema001.toByteArray(Charsets.UTF_8))
            .joinToString("") { "%02x".format(it) }
        db.execSQL("UPDATE schema_migrations SET checksum = '$checksum' WHERE version = 1")
    }

    private fun readAsset(path: String): String =
        context.assets.open(path).bufferedReader(Charsets.UTF_8).use { it.readText() }
}