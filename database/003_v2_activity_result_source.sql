-- =========================================================
-- 003 · activity_results v2（自由练习可记录）
-- =========================================================
-- 1. 变更内容
--    - 新增 profile_id TEXT NOT NULL：自由练习没有 task_instance 可 join，家长端直接按孩子查；
--    - 新增 source TEXT NOT NULL DEFAULT 'PLAN'：PLAN（今日计划）/ FREEPLAY（发现页、探索页试玩）；
--    - session_id / task_instance_id 放开可空：自由练习没有会话（复合外键 MATCH SIMPLE 对 NULL 放行）；
--    - 新索引 idx_activity_results_profile_time(profile_id, completed_at)；
--    - 触发器 trg_activity_result_requires_completed_session 增加 `WHEN NEW.source = 'PLAN'`。
--
-- 2. 应用内迁移（Room MIGRATION_1_2，SQLite 不支持改列可空，走重建表）
--    CREATE TABLE activity_results_v2 (... v2 列 ...);
--    INSERT INTO activity_results_v2 (...) SELECT ..., COALESCE(ti.profile_id,''), 'PLAN', ...
--      FROM activity_results r LEFT JOIN task_instances ti ON ti.task_instance_id = r.task_instance_id;
--    DROP TABLE activity_results;
--    ALTER TABLE activity_results_v2 RENAME TO activity_results;
--    CREATE UNIQUE INDEX uq_results_session ...;
--    CREATE INDEX idx_activity_results_completed ...;
--    CREATE INDEX idx_activity_results_profile_time ...;
--    -- 旧表上的三个触发器随 DROP 消失，按 v2 口径重建
--
-- 3. 新库（Room onCreate）不需要本文件改结构：Entity 已按 v2 声明，触发器来自 001 的 v2 版本。
--    本文件只补一条迁移记录，保证 schema_migrations 能反映 v2。
-- =========================================================

INSERT OR IGNORE INTO schema_migrations (version, migration_name, checksum, applied_at)
VALUES (2, '003_activity_result_source', 'APPLIED_IN_APP', 0);
