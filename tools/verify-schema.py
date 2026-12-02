#!/usr/bin/env python3
"""建库验证：结构 + 约束冒烟测试（开发期快速回归用，正式 DB-001~020 在 Room 测试中实现）。
用法: python tools/verify-schema.py
"""
import sqlite3, sys, pathlib, hashlib

ROOT = pathlib.Path(__file__).resolve().parent.parent
DDL = (ROOT / "database" / "001_initial_schema.sql").read_text(encoding="utf-8")
INIT = (ROOT / "database" / "002_init_settings.sql").read_text(encoding="utf-8")

EXPECTED_TABLES = {
    "app_settings","households","children","learning_profiles",
    "products","product_enrollments","packages","package_releases",
    "package_installations","package_files",
    "curriculum_definitions","curriculum_releases","curriculum_nodes",
    "activity_definitions","task_definitions","task_activity_bindings",
    "learning_plans","schedules","task_instances","task_progress",
    "activity_sessions","activity_results",
    "learning_events","schema_migrations","backup_records","app_installations",
}

def main():
    conn = sqlite3.connect(":memory:")
    conn.executescript(DDL)
    conn.executescript(INIT)
    ok = True

    tables = {r[0] for r in conn.execute(
        "SELECT name FROM sqlite_master WHERE type='table' AND name NOT LIKE 'sqlite_%'")}
    if tables != EXPECTED_TABLES:
        ok = False
        print("FAIL 表集合不符:", tables ^ EXPECTED_TABLES)
    else:
        print(f"PASS 核心表 {len(tables)} 张")

    trig = [r[0] for r in conn.execute("SELECT name FROM sqlite_master WHERE type='trigger'")]
    print(f"PASS 触发器 {len(trig)} 个" if len(trig) == 8 else f"FAIL 触发器数量 {len(trig)} != 8")
    ok &= len(trig) == 8

    for pragma, want in [("foreign_key_check", []), ("integrity_check", [("ok",)])]:
        got = conn.execute(f"PRAGMA {pragma}").fetchall()
        good = got == want
        ok &= good
        print(("PASS " if good else "FAIL ") + pragma, got if not good else "")

    # 冒烟：合法链路
    conn.execute("INSERT INTO households VALUES ('h1','测试家庭','ACTIVE',0,0)")
    conn.execute("INSERT INTO children VALUES ('c1','h1','小芽',NULL,NULL,'ACTIVE',0,0)")
    conn.execute("INSERT INTO learning_profiles VALUES ('p1','c1','Default','{}','{}','ACTIVE',0,0)")
    print("PASS 家庭→孩子→档案 合法插入")

    # 负例：孩子引用不存在的家庭（DB-002）
    try:
        conn.execute("INSERT INTO children VALUES ('c2','hX','孤儿',NULL,NULL,'ACTIVE',0,0)")
        ok = False; print("FAIL DB-002 未被拒绝")
    except sqlite3.IntegrityError:
        print("PASS DB-002 引用不存在家庭被拒绝")

    # 负例：学习事件不可变（DB-009/010 的触发器路径）
    conn.execute("INSERT INTO learning_events VALUES ('e1','p1','CHILD_CREATED','child','c1',NULL,NULL,0,0,1,'{}')")
    for sql, name in [
        ("UPDATE learning_events SET event_type='X' WHERE event_id='e1'", "事件不可 UPDATE"),
        ("DELETE FROM learning_events WHERE event_id='e1'", "事件不可 DELETE"),
    ]:
        try:
            conn.execute(sql); ok = False; print("FAIL", name, "未被拒绝")
        except sqlite3.IntegrityError:
            print("PASS", name)

    # 负例：task_instances 复合外键（勘误 6.2 生效性——引用不存在的定义版本）
    try:
        conn.execute("""INSERT INTO task_instances
            (task_instance_id,profile_id,learning_plan_id,curriculum_release_id,task_definition_id,
             scheduled_date,status,created_at,updated_at)
            VALUES ('ti1','p1','planX','crX','tdX','2026-12-02','AVAILABLE',0,0)""")
        ok = False; print("FAIL 复合外键未拦截")
    except sqlite3.IntegrityError as e:
        if "mismatch" in str(e).lower():
            ok = False; print("FAIL foreign key mismatch（唯一键缺失）:", e)
        else:
            print("PASS 复合外键正常拦截非法引用")

    sha = hashlib.sha256(DDL.encode("utf-8")).hexdigest()
    print("DDL SHA-256:", sha)
    print("RESULT:", "ALL PASS" if ok else "HAS FAILURES")
    sys.exit(0 if ok else 1)

if __name__ == "__main__":
    main()