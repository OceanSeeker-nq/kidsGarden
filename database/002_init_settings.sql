-- =========================================================
-- Xiaoya Growth · Initial Settings
-- 建库成功后执行一次；database_schema_version 已按勘误 6.8 移除
-- （版本事实以 Room version + schema_migrations 为准）
-- =========================================================

INSERT INTO app_settings (setting_key, setting_value, value_type, updated_at)
VALUES
    ('offline_mode', 'true', 'BOOLEAN', 0),
    ('auto_download_enabled', 'false', 'BOOLEAN', 0),
    ('wifi_only_download', 'true', 'BOOLEAN', 0),
    ('current_child_id', NULL, 'STRING', 0);

INSERT INTO schema_migrations (version, migration_name, checksum, applied_at)
VALUES (1, '001_initial_schema', 'SEE_BUILD_PIPELINE', 0);
-- checksum 由构建流水线对 001_initial_schema.sql 计算 SHA-256 后替换写入。