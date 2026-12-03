#!/usr/bin/env python3
"""小芽成长资源包工具：build（生成 manifest.files + 校验 + 打 ZIP）/ validate（校验 ZIP）。

用法:
  python tools/package-tool.py build <源目录> <输出zip>
  python tools/package-tool.py validate <zip>

依赖: jsonschema（pip install jsonschema）
校验内容: Schema、SHA-256、路径安全、引用完整性（节点/任务/活动/媒体/答案）。
"""
import sys, json, hashlib, zipfile, tempfile, shutil
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
SCHEMAS = ROOT / "schemas"
MAX_TOTAL = 500 * 1024 * 1024
MAX_FILES = 2000

def load_schema(name):
    return json.loads((SCHEMAS / name).read_text(encoding="utf-8"))

def js_validate(obj, schema, label, errors):
    import jsonschema
    v = jsonschema.Draft7Validator(schema)
    for e in sorted(v.iter_errors(obj), key=str):
        errors.append(f"[Schema] {label}: {'/'.join(map(str, e.path))} {e.message}")

def sha256(p: Path):
    h = hashlib.sha256()
    with open(p, "rb") as f:
        for chunk in iter(lambda: f.read(1 << 20), b""):
            h.update(chunk)
    return h.hexdigest()

def safe_rel(path: str):
    return not (path.startswith("/") or ".." in path.split("/") or "\\" in path or ":" in path)

def collect_files(base: Path):
    files = []
    for p in sorted(base.rglob("*")):
        if not p.is_file():
            continue
        rel = p.relative_to(base).as_posix()
        if rel == "manifest.json":
            continue
        files.append((rel, p))
    return files

def check_platform_spec(base: Path, manifest, errors):
    """平台布局规范：App 的每屏位是固定的，内容只能是这些位里的数据。
    这些上限不是建议，是渲染约束——超了就会溢出/挤压，必须改内容。"""
    MAX_TITLE = 24          # 活动标题：Today 卡片一行
    MAX_OPTION_TEXT = 12    # 选项文字：2×2 网格单格
    MAX_QUESTION_TEXT = 60  # 题干：一屏两行
    CARD_ITEMS = (3, 8)     # 单词卡：一次学 3–8 张
    ROUNDS = (3, 10)        # 听音/看图：一次 3–10 轮
    QUESTIONS = (3, 10)     # 选择题：一次 3–10 题
    OPTIONS = (3, 4)        # 每轮选项：网格正好 3–4 个
    TASKS = (3, 8)          # 一个包 3–8 个任务
    NODES = (1, 6)          # Today 最多 6 个块

    for rel in manifest["activities"]:
        p = base / rel
        if not p.exists():
            continue
        act = json.loads(p.read_text(encoding="utf-8"))
        title = act.get("title") or ""
        if len(title) > MAX_TITLE:
            errors.append(f"[规范] {rel} 标题 {len(title)} 字，超过 {MAX_TITLE}")
        cfg = act.get("config", {})
        kind = act.get("activity_type")

        if kind == "vocabulary_card":
            items = cfg.get("items", [])
            if not (CARD_ITEMS[0] <= len(items) <= CARD_ITEMS[1]):
                errors.append(f"[规范] {rel} 单词卡 {len(items)} 张，应为 {CARD_ITEMS[0]}–{CARD_ITEMS[1]}")
            for it in items:
                if len(it.get("word") or "") > 16:
                    errors.append(f"[规范] {rel} 单词过长: {it.get('word')}")
                if len(it.get("translation") or "") > 16:
                    errors.append(f"[规范] {rel} 释义过长: {it.get('translation')}")

        if kind in ("audio_recognition", "image_choice"):
            rounds = cfg.get("rounds", [])
            if not (ROUNDS[0] <= len(rounds) <= ROUNDS[1]):
                errors.append(f"[规范] {rel} 轮数 {len(rounds)}，应为 {ROUNDS[0]}–{ROUNDS[1]}")
            for r in rounds:
                opts = r.get("options", [])
                if not (OPTIONS[0] <= len(opts) <= OPTIONS[1]):
                    errors.append(f"[规范] {rel} 轮 {r.get('round_id')} 选项 {len(opts)} 个，应为 {OPTIONS[0]}–{OPTIONS[1]}")
                if len(r.get("prompt_text") or "") > MAX_OPTION_TEXT * 2:
                    errors.append(f"[规范] {rel} 轮 {r.get('round_id')} 题干过长")

        if kind == "quiz":
            qs = cfg.get("questions", [])
            if not (QUESTIONS[0] <= len(qs) <= QUESTIONS[1]):
                errors.append(f"[规范] {rel} 题目 {len(qs)} 道，应为 {QUESTIONS[0]}–{QUESTIONS[1]}")
            for q in qs:
                if len(q.get("text") or "") > MAX_QUESTION_TEXT:
                    errors.append(f"[规范] {rel} 题 {q.get('question_id')} 题干 {len(q.get('text') or '')} 字，超过 {MAX_QUESTION_TEXT}")
                for o in q.get("options", []):
                    if len(o.get("text") or "") > MAX_OPTION_TEXT:
                        errors.append(f"[规范] {rel} 题 {q.get('question_id')} 选项文字过长: {o.get('text')}")

    for rel in manifest["curricula"]:
        p = base / rel
        if not p.exists():
            continue
        cur = json.loads(p.read_text(encoding="utf-8"))
        tasks = cur.get("tasks", [])
        nodes = cur.get("nodes", [])
        if not (TASKS[0] <= len(tasks) <= TASKS[1]):
            errors.append(f"[规范] {rel} 任务 {len(tasks)} 个，应为 {TASKS[0]}–{TASKS[1]}")
        if not (NODES[0] <= len(nodes) <= NODES[1]):
            errors.append(f"[规范] {rel} 节点 {len(nodes)} 个，Today 最多 {NODES[1]} 块")
        for t in tasks:
            if len(t.get("title") or "") > MAX_TITLE:
                errors.append(f"[规范] {rel} 任务标题过长: {t.get('title')}")
            if len(t.get("description") or "") > 60:
                errors.append(f"[规范] {rel} 任务描述过长: {t.get('task_code')}")


def check_references(base: Path, manifest, errors):
    """引用完整性：课程节点/任务/活动/媒体/答案。"""
    file_set = {f["path"] for f in manifest["files"]}
    for f in manifest["files"]:
        if not safe_rel(f["path"]):
            errors.append(f"[路径] 非法路径 {f['path']}")

    activity_codes = {}
    for rel in manifest["activities"]:
        p = base / rel
        if not p.exists():
            errors.append(f"[缺失] 活动文件 {rel}"); continue
        act = json.loads(p.read_text(encoding="utf-8"))
        code = act.get("activity_code")
        if code in activity_codes:
            errors.append(f"[重复] activity_code {code}")
        activity_codes[code] = act
        # 媒体引用存在性
        refs = []
        cfg = act.get("config", {})
        for item in cfg.get("items", []):
            refs += [item.get("image"), item.get("audio")]
        for r in cfg.get("rounds", []):
            refs.append(r.get("audio")); refs.append(r.get("prompt_audio"))
            opts = r.get("options", [])
            refs += [o.get("image") for o in opts]
            ids = {o.get("option_id") for o in opts}
            if r.get("correct_option_id") not in ids:
                errors.append(f"[答案] {rel} round {r.get('round_id')} correct_option_id 不在选项中")
            if len(ids) != len(opts):
                errors.append(f"[重复] {rel} round {r.get('round_id')} option_id 重复")
        for q in cfg.get("questions", []):
            refs += [q.get("image"), q.get("audio")]
            opts = q.get("options", [])
            refs += [o.get("image") for o in opts]
            ids = {o.get("option_id") for o in opts}
            if q.get("correct_option_id") not in ids:
                errors.append(f"[答案] {rel} question {q.get('question_id')} correct_option_id 不在选项中")
        if cfg.get("video"): refs.append(cfg["video"])
        if cfg.get("poster"): refs.append(cfg["poster"])
        if cfg.get("subtitle"): refs.append(cfg["subtitle"])
        for ref in filter(None, refs):
            if ref not in file_set:
                errors.append(f"[引用] {rel} 引用的媒体不在 files 清单: {ref}")

    for rel in manifest["curricula"]:
        p = base / rel
        if not p.exists():
            errors.append(f"[缺失] 课程文件 {rel}"); continue
        cur = json.loads(p.read_text(encoding="utf-8"))
        nodes = cur.get("nodes", [])
        node_codes = {n["node_code"] for n in nodes}
        if len(node_codes) != len(nodes):
            errors.append(f"[重复] {rel} node_code 重复")
        # 父引用 + 无环
        parent = {n["node_code"]: n.get("parent_code") for n in nodes}
        for n in nodes:
            pc = n.get("parent_code")
            if pc is not None and pc not in node_codes:
                errors.append(f"[引用] {rel} 节点 {n['node_code']} 的父节点 {pc} 不存在")
            seen, cur_code = set(), n["node_code"]
            while cur_code is not None:
                if cur_code in seen:
                    errors.append(f"[循环] {rel} 节点树存在环: {cur_code}"); break
                seen.add(cur_code)
                cur_code = parent.get(cur_code)
        task_codes = set()
        for t in cur.get("tasks", []):
            if t["task_code"] in task_codes:
                errors.append(f"[重复] {rel} task_code {t['task_code']}")
            task_codes.add(t["task_code"])
            if t["node_code"] not in node_codes:
                errors.append(f"[引用] {rel} 任务 {t['task_code']} 挂载节点 {t['node_code']} 不存在")
            if not t.get("activities"):
                errors.append(f"[引用] {rel} 任务 {t['task_code']} 未绑定活动")
            for b in t.get("activities", []):
                if b["activity_code"] not in activity_codes:
                    errors.append(f"[引用] {rel} 任务 {t['task_code']} 绑定的活动 {b['activity_code']} 不存在")
        for n in nodes:
            if n.get("cover") and n["cover"] not in file_set:
                errors.append(f"[引用] {rel} 节点封面不在 files 清单: {n['cover']}")
    if manifest.get("icon") and manifest["icon"] not in file_set:
        errors.append(f"[引用] icon 不在 files 清单: {manifest['icon']}")

def validate_dir(base: Path, check_hash=True):
    errors = []
    mp = base / "manifest.json"
    if not mp.exists():
        return ["[缺失] manifest.json"]
    manifest = json.loads(mp.read_text(encoding="utf-8"))
    js_validate(manifest, load_schema("manifest.schema.json"), "manifest.json", errors)
    for rel in manifest.get("curricula", []):
        p = base / rel
        if p.exists():
            js_validate(json.loads(p.read_text(encoding="utf-8")), load_schema("curriculum.schema.json"), rel, errors)
    for rel in manifest.get("activities", []):
        p = base / rel
        if p.exists():
            js_validate(json.loads(p.read_text(encoding="utf-8")), load_schema("activity.schema.json"), rel, errors)

    declared = {f["path"]: f for f in manifest.get("files", [])}
    actual = dict(collect_files(base))
    if len(actual) > MAX_FILES:
        errors.append(f"[限制] 文件数 {len(actual)} 超过 {MAX_FILES}")
    total = sum(p.stat().st_size for p in actual.values())
    if total > MAX_TOTAL:
        errors.append(f"[限制] 总大小 {total} 超过上限")
    for rel in actual:
        if rel not in declared:
            errors.append(f"[清单] 文件未登记: {rel}")
    for rel, f in declared.items():
        p = base / rel
        if not p.exists():
            errors.append(f"[缺失] 清单文件不存在: {rel}"); continue
        if p.stat().st_size != f["size"]:
            errors.append(f"[大小] {rel} 与清单不符")
        if check_hash and sha256(p) != f["sha256"]:
            errors.append(f"[哈希] {rel} SHA-256 不符")
    check_references(base, manifest, errors)
    check_platform_spec(base, manifest, errors)
    return errors

def build(src: Path, out: Path):
    manifest = json.loads((src / "manifest.json").read_text(encoding="utf-8"))
    files = []
    for rel, p in collect_files(src):
        files.append({"path": rel, "sha256": sha256(p), "size": p.stat().st_size, "required": True})
    manifest["files"] = files
    (src / "manifest.json").write_text(json.dumps(manifest, ensure_ascii=False, indent=2) + "\n", encoding="utf-8")
    errors = validate_dir(src)
    if errors:
        print("BUILD FAILED:")
        print("\n".join(errors)); sys.exit(1)
    out.parent.mkdir(parents=True, exist_ok=True)
    with zipfile.ZipFile(out, "w", zipfile.ZIP_DEFLATED) as z:
        z.write(src / "manifest.json", "manifest.json")
        for rel, p in collect_files(src):
            z.write(p, rel)
    print(f"BUILD OK: {out} ({out.stat().st_size} bytes, {len(files)+1} files)")

def validate_zip(zp: Path):
    with tempfile.TemporaryDirectory() as td:
        base = Path(td)
        with zipfile.ZipFile(zp) as z:
            for info in z.infolist():
                if not safe_rel(info.filename):
                    print(f"VALIDATE FAILED: 路径穿越 {info.filename}"); sys.exit(1)
            z.extractall(base)
        errors = validate_dir(base)
        if errors:
            print("VALIDATE FAILED:")
            print("\n".join(errors)); sys.exit(1)
    print(f"VALIDATE OK: {zp}")

if __name__ == "__main__":
    if len(sys.argv) < 3:
        print(__doc__); sys.exit(2)
    mode = sys.argv[1]
    if mode == "build" and len(sys.argv) == 4:
        build(Path(sys.argv[2]), Path(sys.argv[3]))
    elif mode == "validate":
        validate_zip(Path(sys.argv[2]))
    else:
        print(__doc__); sys.exit(2)