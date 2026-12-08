-- =========================================================
-- Xiaoya Growth · Initial Schema (V2.4-errata merged)
-- 唯一建库脚本：2.3.1 基线 + 2.4 第 6 章勘误已全部合并
-- 26 张核心表 · Android / Room / SQLite
-- 执行环境要求：SQLite 3.25+（部分索引/复合外键），WAL
-- =========================================================

PRAGMA foreign_keys = ON;

-- ---------------------------------------------------------
-- 1. Application and Household (4)
-- ---------------------------------------------------------

CREATE TABLE app_settings (
    setting_key TEXT PRIMARY KEY NOT NULL,
    setting_value TEXT,
    value_type TEXT NOT NULL DEFAULT 'STRING'
        CHECK (value_type IN ('STRING','INTEGER','BOOLEAN','JSON')),
    updated_at INTEGER NOT NULL
);

CREATE TABLE households (
    household_id TEXT PRIMARY KEY NOT NULL,
    household_name TEXT NOT NULL,
    status TEXT NOT NULL DEFAULT 'ACTIVE'
        CHECK (status IN ('ACTIVE','ARCHIVED')),
    created_at INTEGER NOT NULL,
    updated_at INTEGER NOT NULL
);

CREATE TABLE children (
    child_id TEXT PRIMARY KEY NOT NULL,
    household_id TEXT NOT NULL,
    display_name TEXT NOT NULL,
    birthday TEXT,
    avatar_path TEXT,
    status TEXT NOT NULL DEFAULT 'ACTIVE'
        CHECK (status IN ('ACTIVE','ARCHIVED')),
    created_at INTEGER NOT NULL,
    updated_at INTEGER NOT NULL,

    UNIQUE (child_id, household_id),

    FOREIGN KEY (household_id)
        REFERENCES households(household_id)
        ON DELETE RESTRICT,

    CHECK (birthday IS NULL OR length(birthday) = 10)
);

CREATE TABLE learning_profiles (
    profile_id TEXT PRIMARY KEY NOT NULL,
    child_id TEXT NOT NULL,
    profile_name TEXT NOT NULL DEFAULT 'Default',
    preferences_json TEXT NOT NULL DEFAULT '{}',
    accessibility_json TEXT NOT NULL DEFAULT '{}',
    status TEXT NOT NULL DEFAULT 'ACTIVE'
        CHECK (status IN ('ACTIVE','ARCHIVED')),
    created_at INTEGER NOT NULL,
    updated_at INTEGER NOT NULL,

    UNIQUE (profile_id, child_id),

    FOREIGN KEY (child_id)
        REFERENCES children(child_id)
        ON DELETE RESTRICT
);

-- ---------------------------------------------------------
-- 2. Product and Package (6)
-- ---------------------------------------------------------

CREATE TABLE products (
    product_id TEXT PRIMARY KEY NOT NULL,
    product_code TEXT NOT NULL UNIQUE,
    product_name TEXT NOT NULL,
    description TEXT,
    icon_path TEXT,
    status TEXT NOT NULL DEFAULT 'ACTIVE'
        CHECK (status IN ('ACTIVE','DISABLED','ARCHIVED')),
    created_at INTEGER NOT NULL,
    updated_at INTEGER NOT NULL,

    UNIQUE (product_id, product_code)
);

CREATE TABLE product_enrollments (
    enrollment_id TEXT PRIMARY KEY NOT NULL,
    profile_id TEXT NOT NULL,
    product_id TEXT NOT NULL,
    status TEXT NOT NULL DEFAULT 'ACTIVE'
        CHECK (status IN ('ACTIVE','PAUSED','COMPLETED','WITHDRAWN')),
    enrolled_at INTEGER NOT NULL,
    updated_at INTEGER NOT NULL,

    UNIQUE (profile_id, product_id),
    UNIQUE (enrollment_id, profile_id, product_id),

    FOREIGN KEY (profile_id)
        REFERENCES learning_profiles(profile_id)
        ON DELETE RESTRICT,

    FOREIGN KEY (product_id)
        REFERENCES products(product_id)
        ON DELETE RESTRICT
);

CREATE TABLE packages (
    package_id TEXT PRIMARY KEY NOT NULL,
    product_id TEXT NOT NULL,
    package_code TEXT NOT NULL,
    package_name TEXT NOT NULL,
    description TEXT,
    status TEXT NOT NULL DEFAULT 'ACTIVE'
        CHECK (status IN ('ACTIVE','DISABLED','ARCHIVED')),
    created_at INTEGER NOT NULL,
    updated_at INTEGER NOT NULL,

    UNIQUE (product_id, package_code),
    UNIQUE (package_id, product_id),

    FOREIGN KEY (product_id)
        REFERENCES products(product_id)
        ON DELETE RESTRICT
);

CREATE TABLE package_releases (
    release_id TEXT PRIMARY KEY NOT NULL,
    package_id TEXT NOT NULL,
    product_id TEXT NOT NULL,
    version TEXT NOT NULL,
    schema_version INTEGER NOT NULL,
    min_app_version TEXT,
    manifest_hash TEXT NOT NULL,
    release_notes TEXT,
    status TEXT NOT NULL DEFAULT 'AVAILABLE'
        CHECK (status IN ('AVAILABLE','RETIRED')),
    published_at INTEGER,
    created_at INTEGER NOT NULL,

    UNIQUE (package_id, version),
    UNIQUE (release_id, package_id),
    UNIQUE (release_id, product_id),
    UNIQUE (release_id, package_id, product_id),

    FOREIGN KEY (package_id, product_id)
        REFERENCES packages(package_id, product_id)
        ON DELETE RESTRICT,

    CHECK (schema_version > 0)
);

-- 勘误 6.5：删除 UPDATING；升级永远新建 installation 行，
-- 旧行保持 INSTALLED + is_active=1，直至新版本安装成功后事务内切换。
CREATE TABLE package_installations (
    installation_id TEXT PRIMARY KEY NOT NULL,
    package_id TEXT NOT NULL,
    release_id TEXT NOT NULL,
    install_path TEXT NOT NULL,
    status TEXT NOT NULL
        CHECK (status IN (
            'IMPORTING',
            'DOWNLOADING',
            'VALIDATING',
            'INSTALLING',
            'INSTALLED',
            'FAILED',
            'ROLLED_BACK',
            'UNINSTALLED'
        )),
    is_active INTEGER NOT NULL DEFAULT 0
        CHECK (is_active IN (0,1)),
    installed_at INTEGER,
    last_verified_at INTEGER,
    error_code TEXT,
    error_message TEXT,

    UNIQUE (installation_id, package_id),
    UNIQUE (installation_id, release_id),

    FOREIGN KEY (release_id, package_id)
        REFERENCES package_releases(release_id, package_id)
        ON DELETE RESTRICT,

    CHECK (
        (is_active = 0)
        OR
        (status = 'INSTALLED')
    )
);

-- 每个 Package 只允许一个活动安装版本
CREATE UNIQUE INDEX idx_package_one_active_installation
ON package_installations(package_id)
WHERE is_active = 1;

CREATE TABLE package_files (
    file_id TEXT PRIMARY KEY NOT NULL,
    release_id TEXT NOT NULL,
    relative_path TEXT NOT NULL,
    file_type TEXT NOT NULL
        CHECK (file_type IN (
            'IMAGE','AUDIO','VIDEO','JSON','FONT','OTHER'
        )),
    sha256 TEXT NOT NULL,
    file_size INTEGER NOT NULL,
    required INTEGER NOT NULL DEFAULT 1
        CHECK (required IN (0,1)),
    created_at INTEGER NOT NULL,

    UNIQUE (release_id, relative_path),
    UNIQUE (file_id, release_id),

    FOREIGN KEY (release_id)
        REFERENCES package_releases(release_id)
        ON DELETE RESTRICT,

    CHECK (file_size >= 0),
    CHECK (length(sha256) = 64)
);

-- ---------------------------------------------------------
-- 3. Curriculum and Activity Definitions (6)
-- ---------------------------------------------------------

CREATE TABLE curriculum_definitions (
    curriculum_id TEXT PRIMARY KEY NOT NULL,
    product_id TEXT NOT NULL,
    curriculum_code TEXT NOT NULL,
    curriculum_name TEXT NOT NULL,
    description TEXT,
    created_at INTEGER NOT NULL,

    UNIQUE (product_id, curriculum_code),
    UNIQUE (curriculum_id, product_id),

    FOREIGN KEY (product_id)
        REFERENCES products(product_id)
        ON DELETE RESTRICT
);

CREATE TABLE curriculum_releases (
    curriculum_release_id TEXT PRIMARY KEY NOT NULL,
    curriculum_id TEXT NOT NULL,
    product_id TEXT NOT NULL,
    package_release_id TEXT NOT NULL,
    version TEXT NOT NULL,
    status TEXT NOT NULL DEFAULT 'PUBLISHED'
        CHECK (status IN ('DRAFT','PUBLISHED','RETIRED')),
    created_at INTEGER NOT NULL,
    published_at INTEGER,

    UNIQUE (curriculum_id, version),
    UNIQUE (curriculum_release_id, product_id),
    UNIQUE (curriculum_release_id, package_release_id),

    FOREIGN KEY (curriculum_id, product_id)
        REFERENCES curriculum_definitions(curriculum_id, product_id)
        ON DELETE RESTRICT,

    FOREIGN KEY (package_release_id, product_id)
        REFERENCES package_releases(release_id, product_id)
        ON DELETE RESTRICT
);

CREATE TABLE curriculum_nodes (
    node_id TEXT PRIMARY KEY NOT NULL,
    curriculum_release_id TEXT NOT NULL,
    parent_node_id TEXT,
    node_type TEXT NOT NULL
        CHECK (node_type IN (
            'CURRICULUM','MODULE','UNIT','LESSON','TASK_GROUP'
        )),
    node_code TEXT NOT NULL,
    title TEXT NOT NULL,
    description TEXT,
    sort_order INTEGER NOT NULL DEFAULT 0,
    config_json TEXT NOT NULL DEFAULT '{}',
    created_at INTEGER NOT NULL,

    UNIQUE (curriculum_release_id, node_code),
    UNIQUE (node_id, curriculum_release_id),

    FOREIGN KEY (curriculum_release_id)
        REFERENCES curriculum_releases(curriculum_release_id)
        ON DELETE RESTRICT,

    FOREIGN KEY (parent_node_id, curriculum_release_id)
        REFERENCES curriculum_nodes(node_id, curriculum_release_id)
        ON DELETE RESTRICT,

    CHECK (parent_node_id IS NULL OR parent_node_id <> node_id)
);

CREATE INDEX idx_curriculum_nodes_parent
ON curriculum_nodes(curriculum_release_id, parent_node_id, sort_order);

CREATE TABLE activity_definitions (
    activity_definition_id TEXT PRIMARY KEY NOT NULL,
    package_release_id TEXT NOT NULL,
    activity_code TEXT NOT NULL,
    activity_type TEXT NOT NULL,
    activity_schema_version INTEGER NOT NULL,
    component_version TEXT NOT NULL,
    config_json TEXT NOT NULL DEFAULT '{}',
    input_schema_json TEXT,
    output_schema_json TEXT,
    completion_rule_json TEXT NOT NULL DEFAULT '{}',
    accessibility_json TEXT NOT NULL DEFAULT '{}',
    created_at INTEGER NOT NULL,

    UNIQUE (package_release_id, activity_code),
    UNIQUE (activity_definition_id, package_release_id),

    FOREIGN KEY (package_release_id)
        REFERENCES package_releases(release_id)
        ON DELETE RESTRICT,

    CHECK (activity_schema_version > 0)
);

-- 勘误 6.2（原 2.3.1 §4.1）：补充复合唯一键，
-- 供 task_instances 的 (task_definition_id, curriculum_release_id) 复合外键引用。
CREATE TABLE task_definitions (
    task_definition_id TEXT PRIMARY KEY NOT NULL,
    curriculum_release_id TEXT NOT NULL,
    package_release_id TEXT NOT NULL,
    node_id TEXT NOT NULL,
    task_code TEXT NOT NULL,
    title TEXT NOT NULL,
    description TEXT,
    required INTEGER NOT NULL DEFAULT 1
        CHECK (required IN (0,1)),
    completion_rule_json TEXT NOT NULL DEFAULT '{}',
    estimated_duration_seconds INTEGER,
    sort_order INTEGER NOT NULL DEFAULT 0,
    created_at INTEGER NOT NULL,

    UNIQUE (curriculum_release_id, task_code),
    UNIQUE (task_definition_id, curriculum_release_id),
    UNIQUE (
        task_definition_id,
        curriculum_release_id,
        package_release_id
    ),

    FOREIGN KEY (curriculum_release_id, package_release_id)
        REFERENCES curriculum_releases(
            curriculum_release_id,
            package_release_id
        )
        ON DELETE RESTRICT,

    FOREIGN KEY (node_id, curriculum_release_id)
        REFERENCES curriculum_nodes(node_id, curriculum_release_id)
        ON DELETE RESTRICT,

    CHECK (
        estimated_duration_seconds IS NULL
        OR estimated_duration_seconds >= 0
    )
);

-- 勘误 6.2（原 2.3.1 §8）：三字段复合唯一键，
-- 保证 Session 的 binding/task/activity 指向同一条真实绑定。
CREATE TABLE task_activity_bindings (
    binding_id TEXT PRIMARY KEY NOT NULL,
    task_definition_id TEXT NOT NULL,
    curriculum_release_id TEXT NOT NULL,
    package_release_id TEXT NOT NULL,
    activity_definition_id TEXT NOT NULL,
    sort_order INTEGER NOT NULL DEFAULT 0,
    required INTEGER NOT NULL DEFAULT 1
        CHECK (required IN (0,1)),
    config_override_json TEXT NOT NULL DEFAULT '{}',

    UNIQUE (task_definition_id, activity_definition_id),
    UNIQUE (binding_id, task_definition_id),
    UNIQUE (binding_id, task_definition_id, activity_definition_id),

    FOREIGN KEY (
        task_definition_id,
        curriculum_release_id,
        package_release_id
    )
        REFERENCES task_definitions(
            task_definition_id,
            curriculum_release_id,
            package_release_id
        )
        ON DELETE RESTRICT,

    FOREIGN KEY (
        activity_definition_id,
        package_release_id
    )
        REFERENCES activity_definitions(
            activity_definition_id,
            package_release_id
        )
        ON DELETE RESTRICT
);

-- ---------------------------------------------------------
-- 4. Learning Plans and Execution (6)
-- ---------------------------------------------------------

CREATE TABLE learning_plans (
    learning_plan_id TEXT PRIMARY KEY NOT NULL,
    profile_id TEXT NOT NULL,
    enrollment_id TEXT NOT NULL,
    product_id TEXT NOT NULL,
    curriculum_release_id TEXT NOT NULL,
    plan_name TEXT NOT NULL,
    start_date TEXT NOT NULL,
    end_date TEXT,
    status TEXT NOT NULL DEFAULT 'DRAFT'
        CHECK (status IN (
            'DRAFT','ACTIVE','PAUSED','COMPLETED','CANCELLED'
        )),
    plan_config_json TEXT NOT NULL DEFAULT '{}',
    created_at INTEGER NOT NULL,
    updated_at INTEGER NOT NULL,

    UNIQUE (learning_plan_id, profile_id, curriculum_release_id),
    UNIQUE (learning_plan_id, product_id),

    FOREIGN KEY (enrollment_id, profile_id, product_id)
        REFERENCES product_enrollments(
            enrollment_id,
            profile_id,
            product_id
        )
        ON DELETE RESTRICT,

    FOREIGN KEY (curriculum_release_id, product_id)
        REFERENCES curriculum_releases(
            curriculum_release_id,
            product_id
        )
        ON DELETE RESTRICT,

    CHECK (end_date IS NULL OR end_date >= start_date)
);

CREATE TABLE schedules (
    schedule_id TEXT PRIMARY KEY NOT NULL,
    learning_plan_id TEXT NOT NULL,
    scheduled_date TEXT NOT NULL,
    title TEXT,
    status TEXT NOT NULL DEFAULT 'ACTIVE'
        CHECK (status IN ('ACTIVE','COMPLETED','CANCELLED')),
    sort_order INTEGER NOT NULL DEFAULT 0,
    created_at INTEGER NOT NULL,

    UNIQUE (schedule_id, learning_plan_id),

    FOREIGN KEY (learning_plan_id)
        REFERENCES learning_plans(learning_plan_id)
        ON DELETE RESTRICT
);

CREATE INDEX idx_schedules_plan_date
ON schedules(learning_plan_id, scheduled_date, sort_order);

-- 勘误 6.4：retry_of_task_instance_id 建模重学；
-- 重学 = 新实例指向原实例，原 COMPLETED 实例与结果永不改动。
CREATE TABLE task_instances (
    task_instance_id TEXT PRIMARY KEY NOT NULL,
    profile_id TEXT NOT NULL,
    learning_plan_id TEXT NOT NULL,
    curriculum_release_id TEXT NOT NULL,
    task_definition_id TEXT NOT NULL,
    schedule_id TEXT,
    retry_of_task_instance_id TEXT,
    scheduled_date TEXT NOT NULL,
    status TEXT NOT NULL DEFAULT 'AVAILABLE'
        CHECK (status IN (
            'LOCKED',
            'AVAILABLE',
            'IN_PROGRESS',
            'COMPLETED',
            'SKIPPED',
            'CANCELLED'
        )),
    started_at INTEGER,
    completed_at INTEGER,
    created_at INTEGER NOT NULL,
    updated_at INTEGER NOT NULL,

    UNIQUE (task_instance_id, profile_id),
    UNIQUE (task_instance_id, learning_plan_id),

    FOREIGN KEY (
        learning_plan_id,
        profile_id,
        curriculum_release_id
    )
        REFERENCES learning_plans(
            learning_plan_id,
            profile_id,
            curriculum_release_id
        )
        ON DELETE RESTRICT,

    FOREIGN KEY (
        task_definition_id,
        curriculum_release_id
    )
        REFERENCES task_definitions(
            task_definition_id,
            curriculum_release_id
        )
        ON DELETE RESTRICT,

    FOREIGN KEY (schedule_id, learning_plan_id)
        REFERENCES schedules(schedule_id, learning_plan_id)
        ON DELETE RESTRICT,

    FOREIGN KEY (retry_of_task_instance_id)
        REFERENCES task_instances(task_instance_id)
        ON DELETE RESTRICT,

    CHECK (
        retry_of_task_instance_id IS NULL
        OR retry_of_task_instance_id <> task_instance_id
    ),

    CHECK (
        completed_at IS NULL
        OR status = 'COMPLETED'
    )
);

CREATE INDEX idx_task_instances_profile_date
ON task_instances(profile_id, scheduled_date, status);

CREATE INDEX idx_task_instances_plan_status
ON task_instances(learning_plan_id, status);

CREATE TABLE task_progress (
    task_instance_id TEXT PRIMARY KEY NOT NULL,
    progress_value REAL NOT NULL DEFAULT 0,
    completed_required_count INTEGER NOT NULL DEFAULT 0,
    total_required_count INTEGER NOT NULL DEFAULT 0,
    score REAL,
    total_active_duration_ms INTEGER NOT NULL DEFAULT 0,
    completion_status TEXT NOT NULL DEFAULT 'NOT_STARTED'
        CHECK (completion_status IN (
            'NOT_STARTED','IN_PROGRESS','COMPLETED'
        )),
    completed_at INTEGER,
    updated_at INTEGER NOT NULL,

    FOREIGN KEY (task_instance_id)
        REFERENCES task_instances(task_instance_id)
        ON DELETE RESTRICT,

    CHECK (progress_value >= 0 AND progress_value <= 1),
    CHECK (completed_required_count >= 0),
    CHECK (total_required_count >= 0),
    CHECK (completed_required_count <= total_required_count),
    CHECK (total_active_duration_ms >= 0)
);

-- 勘误 6.2（原 2.3.1 §8）：三字段复合外键取代两个双字段绑定外键。
CREATE TABLE activity_sessions (
    session_id TEXT PRIMARY KEY NOT NULL,
    task_instance_id TEXT NOT NULL,
    binding_id TEXT NOT NULL,
    task_definition_id TEXT NOT NULL,
    activity_definition_id TEXT NOT NULL,
    status TEXT NOT NULL DEFAULT 'CREATED'
        CHECK (status IN (
            'CREATED','RUNNING','PAUSED','COMPLETED','ABORTED'
        )),
    started_at INTEGER,
    paused_at INTEGER,
    last_checkpoint_at INTEGER,
    completed_at INTEGER,
    checkpoint_json TEXT,
    revision INTEGER NOT NULL DEFAULT 0,
    created_at INTEGER NOT NULL,
    updated_at INTEGER NOT NULL,

    UNIQUE (session_id, task_instance_id),
    UNIQUE (session_id, activity_definition_id),

    FOREIGN KEY (task_instance_id)
        REFERENCES task_instances(task_instance_id)
        ON DELETE RESTRICT,

    FOREIGN KEY (
        binding_id,
        task_definition_id,
        activity_definition_id
    )
        REFERENCES task_activity_bindings(
            binding_id,
            task_definition_id,
            activity_definition_id
        )
        ON DELETE RESTRICT,

    CHECK (revision >= 0)
);

CREATE INDEX idx_activity_sessions_task
ON activity_sessions(task_instance_id, status);

-- v2（003）：自由练习没有任务实例与会话，source='FREEPLAY' 时 session_id / task_instance_id 为 NULL
-- （SQLite 复合外键 MATCH SIMPLE 对 NULL 放行）；profile_id 冗余存一份，家长端按孩子查记录不必再 join。
CREATE TABLE activity_results (
    result_id TEXT PRIMARY KEY NOT NULL,
    session_id TEXT UNIQUE,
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
        REFERENCES activity_sessions(session_id, task_instance_id)
        ON DELETE RESTRICT,

    FOREIGN KEY (session_id, activity_definition_id)
        REFERENCES activity_sessions(session_id, activity_definition_id)
        ON DELETE RESTRICT,

    CHECK (active_duration_ms >= 0),
    CHECK (correct_count IS NULL OR correct_count >= 0),
    CHECK (total_count IS NULL OR total_count >= 0),
    CHECK (source IN ('PLAN', 'FREEPLAY')),
    CHECK (
        correct_count IS NULL
        OR total_count IS NULL
        OR correct_count <= total_count
    )
);

-- ---------------------------------------------------------
-- 5. Local Learning Events (1)
-- ---------------------------------------------------------

-- 勘误 6.3：session 复合外键，保证事件 Session 与任务实例同链（同孩子）。
-- 自由播放事件 task_instance_id / session_id 均为 NULL（MATCH SIMPLE 放行）。
CREATE TABLE learning_events (
    event_id TEXT PRIMARY KEY NOT NULL,
    profile_id TEXT NOT NULL,
    event_type TEXT NOT NULL,
    aggregate_type TEXT NOT NULL,
    aggregate_id TEXT NOT NULL,
    task_instance_id TEXT,
    session_id TEXT,
    occurred_at INTEGER NOT NULL,
    recorded_at INTEGER NOT NULL,
    schema_version INTEGER NOT NULL DEFAULT 1,
    payload_json TEXT NOT NULL DEFAULT '{}',

    FOREIGN KEY (profile_id)
        REFERENCES learning_profiles(profile_id)
        ON DELETE RESTRICT,

    FOREIGN KEY (task_instance_id, profile_id)
        REFERENCES task_instances(task_instance_id, profile_id)
        ON DELETE RESTRICT,

    FOREIGN KEY (session_id, task_instance_id)
        REFERENCES activity_sessions(session_id, task_instance_id)
        ON DELETE RESTRICT,

    CHECK (schema_version > 0)
);

CREATE INDEX idx_learning_events_profile_time
ON learning_events(profile_id, occurred_at);

CREATE INDEX idx_learning_events_aggregate
ON learning_events(aggregate_type, aggregate_id);

CREATE INDEX idx_learning_events_task
ON learning_events(task_instance_id);

-- ---------------------------------------------------------
-- 6. System and Backup (3)
-- ---------------------------------------------------------

CREATE TABLE schema_migrations (
    version INTEGER PRIMARY KEY NOT NULL,
    migration_name TEXT NOT NULL,
    checksum TEXT NOT NULL,
    applied_at INTEGER NOT NULL
);

CREATE TABLE backup_records (
    backup_id TEXT PRIMARY KEY NOT NULL,
    backup_type TEXT NOT NULL
        CHECK (backup_type IN ('FULL','LEARNING_DATA')),
    file_uri TEXT NOT NULL,
    format_version INTEGER NOT NULL,
    database_version INTEGER NOT NULL,
    file_size INTEGER,
    checksum TEXT,
    status TEXT NOT NULL
        CHECK (status IN ('CREATING','COMPLETED','FAILED','RESTORED')),
    created_at INTEGER NOT NULL,
    completed_at INTEGER,
    error_message TEXT
);

CREATE TABLE app_installations (
    app_installation_id TEXT PRIMARY KEY NOT NULL,
    first_installed_at INTEGER NOT NULL,
    last_started_at INTEGER,
    app_version TEXT NOT NULL,
    platform_version TEXT,
    created_at INTEGER NOT NULL
);

-- ---------------------------------------------------------
-- 7. Additional Indexes
-- ---------------------------------------------------------

CREATE INDEX idx_children_household_status
ON children(household_id, status);

CREATE INDEX idx_profiles_child_status
ON learning_profiles(child_id, status);

CREATE INDEX idx_enrollments_profile_status
ON product_enrollments(profile_id, status);

CREATE INDEX idx_package_releases_package
ON package_releases(package_id, created_at);

CREATE INDEX idx_package_files_release
ON package_files(release_id);

CREATE INDEX idx_task_definitions_curriculum
ON task_definitions(curriculum_release_id, node_id);

CREATE INDEX idx_bindings_task_order
ON task_activity_bindings(task_definition_id, sort_order);

CREATE INDEX idx_learning_plans_profile_status
ON learning_plans(profile_id, status);

CREATE INDEX idx_activity_results_completed
ON activity_results(completed_at);

-- ---------------------------------------------------------
-- 8. Immutable Learning Facts & Guards
-- ---------------------------------------------------------

CREATE TRIGGER trg_learning_events_no_update
BEFORE UPDATE ON learning_events
BEGIN
    SELECT RAISE(ABORT, 'Learning events are immutable');
END;

CREATE TRIGGER trg_learning_events_no_delete
BEFORE DELETE ON learning_events
BEGIN
    SELECT RAISE(ABORT, 'Learning events cannot be deleted');
END;

CREATE TRIGGER trg_activity_results_no_update
BEFORE UPDATE ON activity_results
BEGIN
    SELECT RAISE(ABORT, 'Activity results are immutable');
END;

CREATE TRIGGER trg_activity_results_no_delete
BEFORE DELETE ON activity_results
BEGIN
    SELECT RAISE(ABORT, 'Activity results cannot be deleted');
END;

-- 勘误 6.2（原 2.3.1 §4.2）：内容字段不可变，status 生命周期允许变更。
CREATE TRIGGER trg_package_release_content_immutable
BEFORE UPDATE ON package_releases
WHEN
    OLD.package_id IS NOT NEW.package_id
    OR OLD.product_id IS NOT NEW.product_id
    OR OLD.version IS NOT NEW.version
    OR OLD.schema_version IS NOT NEW.schema_version
    OR OLD.min_app_version IS NOT NEW.min_app_version
    OR OLD.manifest_hash IS NOT NEW.manifest_hash
    OR OLD.release_notes IS NOT NEW.release_notes
    OR OLD.published_at IS NOT NEW.published_at
    OR OLD.created_at IS NOT NEW.created_at
BEGIN
    SELECT RAISE(ABORT, 'Package release content is immutable');
END;

CREATE TRIGGER trg_package_release_no_delete
BEFORE DELETE ON package_releases
BEGIN
    SELECT RAISE(ABORT, 'Package releases cannot be deleted');
END;

-- v2：自由练习没有会话（source='FREEPLAY'），只有计划任务的结果才要求已完成会话。
CREATE TRIGGER trg_activity_result_requires_completed_session
BEFORE INSERT ON activity_results
WHEN NEW.source = 'PLAN' AND NOT EXISTS (
    SELECT 1
    FROM activity_sessions s
    WHERE s.session_id = NEW.session_id
      AND s.task_instance_id = NEW.task_instance_id
      AND s.activity_definition_id = NEW.activity_definition_id
      AND s.status = 'COMPLETED'
)
BEGIN
    SELECT RAISE(ABORT, 'Activity session must be completed first');
END;

-- 已提交结果的 Session 不得重开（Checkpoint/诊断字段仍可更新）
CREATE TRIGGER trg_completed_session_immutable
BEFORE UPDATE ON activity_sessions
WHEN EXISTS (
    SELECT 1
    FROM activity_results r
    WHERE r.session_id = OLD.session_id
)
AND (
    NEW.status <> OLD.status
    OR NEW.task_instance_id <> OLD.task_instance_id
    OR NEW.activity_definition_id <> OLD.activity_definition_id
)
BEGIN
    SELECT RAISE(ABORT, 'Completed activity session is immutable');
END;

-- ---------------------------------------------------------
-- End of initial schema · 26 tables
-- ---------------------------------------------------------