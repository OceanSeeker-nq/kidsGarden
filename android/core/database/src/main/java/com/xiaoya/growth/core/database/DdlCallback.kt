package com.xiaoya.growth.core.database

import android.content.Context
import androidx.room.RoomDatabase
import androidx.sqlite.db.SupportSQLiteDatabase
import java.security.MessageDigest

/**
 * 建库策略（P0-a）：
 * - 表 / 列 / 外键 / UNIQUE / 普通索引由 Room 依据 Entity 创建（Entity 与 database/001 DDL 逐列对齐）；
 * - 本回调在 Room 建表后执行 001 中的 8 个触发器（学习事实不可变等守卫），
 *   并以触发器等价实现 DDL 的「每包唯一活动安装」部分唯一索引（Room 无法表达部分索引）；
 * - 执行 002 初始化设置，并把 schema_migrations.checksum 回填为 001 的真实 SHA-256。
 *
 * 说明：DDL 中的 CHECK 约束在运行时由领域/数据层代码 + 上述触发器共同守卫；
 * database/001_initial_schema.sql 仍为规范基线（tools/verify-schema.py 校验）。
 */
class DdlCallback(private val context: Context) : RoomDatabase.Callback() {

    override fun onCreate(db: SupportSQLiteDatabase) {
        val schema001 = readAsset("schema/001_initial_schema.sql")
        // 仅执行触发器（表/索引已由 Room 创建）
        SqlScriptExecutor.execute(db, schema001) {
            it.trimStart().startsWith("CREATE TRIGGER", ignoreCase = true)
        }
        // 每包唯一活动安装（等价 DDL 部分唯一索引 idx_package_one_active_installation）
        db.execSQL(
            "CREATE TRIGGER IF NOT EXISTS trg_one_active_installation_insert " +
                "BEFORE INSERT ON package_installations " +
                "WHEN NEW.is_active = 1 AND EXISTS (" +
                "SELECT 1 FROM package_installations WHERE package_id = NEW.package_id AND is_active = 1) " +
                "BEGIN SELECT RAISE(ABORT, 'Only one active installation per package'); END"
        )
        db.execSQL(
            "CREATE TRIGGER IF NOT EXISTS trg_one_active_installation_update " +
                "BEFORE UPDATE ON package_installations " +
                "WHEN NEW.is_active = 1 AND EXISTS (" +
                "SELECT 1 FROM package_installations WHERE package_id = NEW.package_id AND is_active = 1 " +
                "AND installation_id <> NEW.installation_id) " +
                "BEGIN SELECT RAISE(ABORT, 'Only one active installation per package'); END"
        )
        SqlScriptExecutor.execute(db, readAsset("schema/002_init_settings.sql"))
        // 003 只补一条 v2 迁移记录（结构由 Entity 建好），保证 schema_migrations 反映真实版本
        SqlScriptExecutor.execute(db, readAsset("schema/003_v2_activity_result_source.sql")) {
            it.trimStart().startsWith("INSERT", ignoreCase = true)
        }

        val checksum = MessageDigest.getInstance("SHA-256")
            .digest(schema001.toByteArray(Charsets.UTF_8))
            .joinToString("") { "%02x".format(it) }
        db.execSQL("UPDATE schema_migrations SET checksum = '$checksum' WHERE version = 1")
    }

    private fun readAsset(path: String): String =
        context.assets.open(path).bufferedReader(Charsets.UTF_8).use { it.readText() }
}