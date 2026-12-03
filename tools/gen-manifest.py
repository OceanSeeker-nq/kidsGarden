#!/usr/bin/env python3
"""重建资源包 manifest.json 的 files 数组（sha256 + size）。

用法: python tools/gen-manifest.py content/builtin/math-counting/1.0.0
保留 manifest 里其他字段（包名、版本、curricula、activities 等），只重算 files。
"""
import hashlib
import json
import os
import sys

pkg = os.path.abspath(sys.argv[1])
manifest_path = os.path.join(pkg, "manifest.json")
with open(manifest_path, "r", encoding="utf-8") as f:
    manifest = json.load(f)

files = []
for root, _, names in os.walk(pkg):
    for name in sorted(names):
        full = os.path.join(root, name)
        rel = os.path.relpath(full, pkg).replace(os.sep, "/")
        if rel == "manifest.json":
            continue
        with open(full, "rb") as fh:
            data = fh.read()
        files.append({
            "path": rel,
            "sha256": hashlib.sha256(data).hexdigest(),
            "size": len(data),
            "required": True,
        })

files.sort(key=lambda x: x["path"])
manifest["files"] = files
with open(manifest_path, "w", encoding="utf-8", newline="\n") as f:
    json.dump(manifest, f, ensure_ascii=False, indent=2)
    f.write("\n")

print(f"{manifest_path}: {len(files)} files")
for item in files:
    print(f"  {item['path']} {item['size']}")
