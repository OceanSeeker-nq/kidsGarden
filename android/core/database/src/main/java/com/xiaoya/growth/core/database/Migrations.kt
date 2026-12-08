package com.xiaoya.growth.core.database

import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

/**
 * v1 → v2（003）：`activity_results` 支持自由练习。
 *
 * 变更点：
 * - 新增 `profile_id`（NOT NULL）：自由练习没有任务实例可 join，直接按孩子查；
 * - 新增 `source`（`PLAN` / `FREEPLAY`，默认 `PLAN`）；
 * - `session_id` / `task_instance_id` 放开可空：自由练习没有会话；
 * - 新索引 `idx_activity_results_profile_time`，家长端「学习记录」按孩子 + 时间查。
 *
 * 做法：SQLite 不支持改列可空，走「建新表 → 搬数据 → 换名」，旧表上的触发器随 DROP 一起消失，
 * 最后按 v2 口径重建三个触发器（自由练习不再要求「会话已完成」）。老数据一律回填 `PLAN`。
 */
val MIGRATION_1_2 = object : Migration(1, 2) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS activity_results_v2 (
                result_id TEXT NOT NULL PRIMARY KEY,
                session_id TEXT,
                task_instance_id TEXT,
                activity_definition_id TEXT NOT NULL,
                profile_id TEXT NOT NULL,
                source TEXT NOT NULL DEFAULT 'PLAN',
                result_json TEXT NOT NULL,
                score REAL,
                correct_count INTEGER,
                total_count INTEGER,
                active_duration_ms INTEGER NOT NULL DEFAULT 0,
                completed_at INTEGER NOT NULL,
                created_at INTEGER NOT NULL,
                FOREIGN KEY (session_id, task_instance_id)
                    REFERENCES activity_sessions(session_id, task_instance_id) ON DELETE RESTRICT,
                FOREIGN KEY (session_id, activity_definition_id)
                    REFERENCES activity_sessions(session_id, activity_definition_id) ON DELETE RESTRICT
            )
            """.trimIndent()
        )
        db.execSQL(
            """
            INSERT INTO activity_results_v2 (
                result_id, session_id, task_instance_id, activity_definition_id, profile_id, source,
                result_json, score, correct_count, total_count, active_duration_ms, completed_at, created_at
            )
            SELECT
                r.result_id, r.session_id, r.task_instance_id, r.activity_definition_id,
                COALESCE(ti.profile_id, ''), 'PLAN',
                r.result_json, r.score, r.correct_count, r.total_count, r.active_duration_ms,
                r.completed_at, r.created_at
            FROM activity_results r
            LEFT JOIN task_instances ti ON ti.task_instance_id = r.task_instance_id
            """.trimIndent()
        )
        db.execSQL("DROP TABLE activity_results")
        db.execSQL("ALTER TABLE activity_results_v2 RENAME TO activity_results")

        db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS uq_results_session ON activity_results(session_id)")
        db.execSQL("CREATE INDEX IF NOT EXISTS idx_activity_results_completed ON activity_results(completed_at)")
        db.execSQL(
            "CREATE INDEX IF NOT EXISTS idx_activity_results_profile_time " +
                "ON activity_results(profile_id, completed_at)"
        )

        db.execSQL(
            "CREATE TRIGGER IF NOT EXISTS trg_activity_results_no_update " +
                "BEFORE UPDATE ON activity_results " +
                "BEGIN SELECT RAISE(ABORT, 'Activity results are immutable'); END"
        )
        db.execSQL(
            "CREATE TRIGGER IF NOT EXISTS trg_activity_results_no_delete " +
                "BEFORE DELETE ON activity_results " +
                "BEGIN SELECT RAISE(ABORT, 'Activity results cannot be deleted'); END"
        )
        db.execSQL(
            "CREATE TRIGGER IF NOT EXISTS trg_activity_result_requires_completed_session " +
                "BEFORE INSERT ON activity_results " +
                "WHEN NEW.source = 'PLAN' AND NOT EXISTS (" +
                "SELECT 1 FROM activity_sessions s " +
                "WHERE s.session_id = NEW.session_id " +
                "AND s.task_instance_id = NEW.task_instance_id " +
                "AND s.activity_definition_id = NEW.activity_definition_id " +
                "AND s.status = 'COMPLETED') " +
                "BEGIN SELECT RAISE(ABORT, 'Activity session must be completed first'); END"
        )

        db.execSQL(
            "INSERT OR IGNORE INTO schema_migrations (version, migration_name, checksum, applied_at) " +
                "VALUES (2, '003_activity_result_source', 'APPLIED_IN_APP', " +
                "${System.currentTimeMillis()})"
        )
    }
}
