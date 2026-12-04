#!/usr/bin/env python3
"""生成品牌 Lottie 动画（纯 JSON，不用视频/GIF）：

  assets/lottie/splash.json   启动页：三圈扩散 + 中间小芽圆点呼吸
  assets/lottie/loading.json  加载中：三颗小绿点依次起落

输出到 app-tablet 与 app-tv 两个包的 assets/lottie/。
想换成 LottieFiles 上的动画时，直接把下载的 json 覆盖同名文件即可，代码不用改。

用法：python tools/make-brand-lottie.py
"""
import json
import pathlib

ROOT = pathlib.Path(__file__).resolve().parent.parent
TARGETS = [
    ROOT / "android/app-tablet/src/main/assets/lottie",
    ROOT / "android/app-tv/src/main/assets/lottie",
]

W = H = 240          # 画布 240x240，显示时按屏幕短边等比缩放
FR = 60
SPROUT = [0.486, 0.702, 0.259, 1]   # #7CB342
MINT = [0.725, 0.965, 0.792, 1]     # #B9F6CA

# 关键帧缓动：进快出慢，读起来就是「弹一下」
I = {"x": [0.35], "y": [1.0]}
O = {"x": [0.65], "y": [0.0]}


def transform():
    return {
        "ty": "tr", "p": {"a": 0, "k": [0, 0]}, "a": {"a": 0, "k": [0, 0]},
        "s": {"a": 0, "k": [100, 100]}, "r": {"a": 0, "k": 0}, "o": {"a": 0, "k": 100},
        "sk": {"a": 0, "k": 0}, "sa": {"a": 0, "k": 0}, "nm": "tr",
    }


def ellipse(d):
    return {"ty": "el", "d": 1, "s": {"a": 0, "k": [d, d]}, "p": {"a": 0, "k": [0, 0]}, "nm": "e"}


def fill(color):
    return {"ty": "fl", "c": {"a": 0, "k": color}, "o": {"a": 0, "k": 100}, "r": 1, "bm": 0, "nm": "f"}


def stroke(color, width):
    return {"ty": "st", "c": {"a": 0, "k": color}, "o": {"a": 0, "k": 100},
            "w": {"a": 0, "k": width}, "lc": 2, "lj": 2, "bm": 0, "nm": "s"}


def group(items, name="g"):
    return {"ty": "gr", "it": items + [transform()], "nm": name, "np": len(items) + 1, "cix": 2, "bm": 0}


def layer(index, name, ks, shapes, op):
    return {
        "ddd": 0, "ind": index, "ty": 4, "nm": name, "sr": 1, "ks": ks, "ao": 0,
        "shapes": shapes, "ip": 0, "op": op, "st": 0, "bm": 0,
    }


def kf(t, s):
    """一个带缓动的关键帧。"""
    return {"t": t, "s": s, "i": I, "o": O}


def doc(op, name, layers):
    return {"v": "5.7.4", "fr": FR, "ip": 0, "op": op, "w": W, "h": H, "nm": name, "ddd": 0,
            "assets": [], "layers": layers}


def ring_ks(start, end, scale_from, scale_to, op_from, op_to):
    return {
        "o": {"a": 1, "k": [kf(start, [op_from]), {"t": end, "s": [op_to]}]},
        "r": {"a": 0, "k": 0},
        "p": {"a": 0, "k": [W / 2, H / 2, 0]},
        "a": {"a": 0, "k": [0, 0, 0]},
        "s": {"a": 1, "k": [
            kf(start, [scale_from, scale_from, 100]),
            {"t": end, "s": [scale_to, scale_to, 100]},
        ]},
    }


def splash():
    op = 90
    layers = []
    # 三圈从中心扩散并淡出，错开 20 帧 → 一直有「生长」的呼吸感
    for i, delay in enumerate((0, 20, 40)):
        end = min(delay + 60, op)
        layers.append(layer(10 - i, f"ring{i + 1}", ring_ks(delay, end, 30, 100, 55, 0),
                            [group([ellipse(200), stroke(MINT, 6)], "ringGroup")], op))
    # 中间的小绿芽圆点：轻微胀缩
    ks = {
        "o": {"a": 0, "k": 100},
        "r": {"a": 0, "k": 0},
        "p": {"a": 0, "k": [W / 2, H / 2, 0]},
        "a": {"a": 0, "k": [0, 0, 0]},
        "s": {"a": 1, "k": [
            kf(0, [92, 92, 100]),
            kf(45, [102, 102, 100]),
            {"t": 90, "s": [92, 92, 100]},
        ]},
    }
    layers.append(layer(1, "bud", ks, [group([ellipse(96), fill(SPROUT)], "budGroup")], op))
    # 高光小点，让圆点像个发光的小芽
    ks2 = {
        "o": {"a": 0, "k": 90}, "r": {"a": 0, "k": 0},
        "p": {"a": 0, "k": [W / 2 - 14, H / 2 - 16, 0]}, "a": {"a": 0, "k": [0, 0, 0]},
        "s": {"a": 0, "k": [100, 100, 100]},
    }
    layers.append(layer(0, "budDot", ks2, [group([ellipse(26), fill([1, 1, 1, 1])], "dot")], op))
    return doc(op, "splash", layers)


def loading():
    op = 60
    layers = []
    for i, x in enumerate((72, 120, 168)):
        ks = {
            "o": {"a": 1, "k": [kf(0, [55]), kf(30, [100]), {"t": 60, "s": [55]}]},
            "r": {"a": 0, "k": 0},
            "p": {"a": 1, "k": [
                kf(0, [x, H / 2 - 12, 0]),
                kf(30, [x, H / 2 + 12, 0]),
                {"t": 60, "s": [x, H / 2 - 12, 0]},
            ]},
            "a": {"a": 0, "k": [0, 0, 0]},
            "s": {"a": 1, "k": [
                kf(0, [82, 82, 100]),
                kf(30, [118, 118, 100]),
                {"t": 60, "s": [82, 82, 100]},
            ]},
        }
        layers.append(layer(10 - i, f"dot{i + 1}", ks,
                            [group([ellipse(44), fill(SPROUT)], "dotGroup")], op))
    return doc(op, "loading", layers)


def validate(data, name):
    assert data["v"], "缺少 lottie 版本"
    assert data["layers"], f"{name} 没有图层"
    for lyr in data["layers"]:
        assert lyr["ty"] == 4 and lyr["shapes"], f"{name} 图层结构不完整"
        for grp in lyr["shapes"]:
            assert grp["ty"] == "gr" and grp["it"], f"{name} 形状组结构不完整"


def main():
    files = {"splash.json": splash(), "loading.json": loading()}
    for name, data in files.items():
        validate(data, name)
    for target in TARGETS:
        target.mkdir(parents=True, exist_ok=True)
        for name, data in files.items():
            path = target / name
            path.write_text(json.dumps(data, ensure_ascii=False, separators=(",", ":")), encoding="utf-8")
            print(f"wrote {path} ({path.stat().st_size} bytes)")


if __name__ == "__main__":
    main()
