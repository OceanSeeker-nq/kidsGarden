#!/usr/bin/env python3
"""把外部 Lottie JSON 收进两个 App 的 assets。

  python tools/import-brand-lottie.py <splash.json> <loading.json> [源目录]

做的事：
  1. 校验是不是合法 Lottie（v / w / h / layers）；
  2. 去掉多余空白、浮点保留 4 位（体积能瘦 20–40%，肉眼无差）；
  3. 复制到 app-tablet 与 app-tv 的 assets/lottie/，文件名统一为 splash.json / loading.json。

换动画只跑这一条命令，代码不用改。
"""
import json
import pathlib
import sys

ROOT = pathlib.Path(__file__).resolve().parent.parent
TARGETS = [
    ROOT / "android/app-tablet/src/main/assets/lottie",
    ROOT / "android/app-tv/src/main/assets/lottie",
]
ASPECT_KT = ROOT / "android/brand-ui/src/main/java/com/xiaoya/growth/brand/BrandAspect.kt"


def round_floats(obj, digits=4):
    if isinstance(obj, float):
        return round(obj, digits)
    if isinstance(obj, list):
        return [round_floats(v, digits) for v in obj]
    if isinstance(obj, dict):
        return {k: round_floats(v, digits) for k, v in obj.items()}
    return obj


# 解析器的雷区：图层效果（阴影/模糊，`ef`）和设备相关的混合模式最容易被 lottie-android 跳过或报错，
# 图层名（`nm` / `mn`）只给人看、纯占体积。这几个键删掉，画面基本无差，解析更快、包更小。
DROP_KEYS = {"ef", "nm", "mn"}


def sanitize(obj):
    if isinstance(obj, list):
        return [sanitize(v) for v in obj]
    if isinstance(obj, dict):
        return {k: sanitize(v) for k, v in obj.items() if k not in DROP_KEYS}
    return obj


def load(path: pathlib.Path):
    data = json.loads(path.read_text(encoding="utf-8"))
    for key in ("v", "w", "h", "layers"):
        if key not in data:
            raise SystemExit(f"{path.name} 不像 Lottie：缺少 {key}")
    if not data["layers"]:
        raise SystemExit(f"{path.name} 没有图层")
    return sanitize(round_floats(data))


def main():
    if len(sys.argv) < 3:
        print(__doc__)
        raise SystemExit(2)
    splash_src = pathlib.Path(sys.argv[1])
    loading_src = pathlib.Path(sys.argv[2])
    files = {"splash.json": load(splash_src), "loading.json": load(loading_src)}
    for target in TARGETS:
        target.mkdir(parents=True, exist_ok=True)
        for name, data in files.items():
            path = target / name
            path.write_text(json.dumps(data, ensure_ascii=False, separators=(",", ":")), encoding="utf-8")
            print(f"wrote {path} ({path.stat().st_size / 1024:.1f} KB)")
    for name, data in files.items():
        print(f"{name}: {data['w']}x{data['h']} @{data.get('fr')}fps "
              f"frames {data.get('ip')}..{data.get('op')}")

    # 宽高比写进 Kotlin 常量：UI 只给宽度，高度按比例推，横版动画才不会被压扁
    splash, loading = files["splash.json"], files["loading.json"]
    ASPECT_KT.write_text(
        "package com.xiaoya.growth.brand\n\n"
        "/** 由 tools/import-brand-lottie.py 生成，勿手改；换动画请重跑脚本。 */\n"
        "internal object BrandAspect {\n"
        f"    const val SPLASH = {splash['w'] / splash['h']:.4f}f\n"
        f"    const val LOADING = {loading['w'] / loading['h']:.4f}f\n"
        "}\n",
        encoding="utf-8",
    )
    print(f"wrote {ASPECT_KT}")


if __name__ == "__main__":
    main()
