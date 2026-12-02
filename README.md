# kidsGarden · 小芽成长

儿童教育平台：Kotlin 原生双 App（Android 平板 + Android TV），资源与软件分离，完全本地化，无后端。

## 目录结构

```
kidsGarden/
├── docs/            设计文档（有效基线 2.4 + 开发规格 2.5）、工作台账、资源需求清单、UI 参考图
│   ├── archive/     已归档旧版（1.0/2.0/2.1/2.2），不得作为开发依据
│   └── ui-reference/  已确认的 UI 概念图
├── database/        SQLite DDL（001 建表 26 表 + 触发器，002 初始化）—— 唯一建库来源
├── schemas/         内容包 JSON Schema（manifest/curriculum/activity/completion_rule/result/checkpoint）
├── content/         课程内容包源文件（english-basic 1.0.0 / 1.1.0）
├── packages-dist/   打包产物 ZIP（gitignore，可用工具重建）
├── tools/           verify-schema.py（DDL 验证）、package-tool.py（打包/校验）
└── android/         Kotlin 多模块工程（app-tablet / app-tv + 21 个共享模块）
```

## 常用命令（轻量，可在本机跑）

```powershell
python tools/verify-schema.py                     # 验证 DDL（内存 SQLite）
python tools/package-tool.py build content/english-basic/1.0.0 packages-dist/english-basic-1.0.0.zip
python tools/package-tool.py validate packages-dist/english-basic-1.0.0.zip
```

Android 构建/模拟器不在本仓库生成环境执行，由开发机 Android Studio 打开 `android/` 进行。

## 文档入口

- 产品契约：`docs/平台化产品设计2.4.md`
- 开发规格：`docs/平台化产品设计2.5-开发规格.md`
- 进度台账：`docs/工作台账.md`
- 索引与冲突裁决：`docs/README.md`

## 云端打包（GitHub Actions，本机零构建）

推送到 `main` 自动构建两个 debug APK，产物发布到 **`res` 分支**（仅保留最新一次）：

- 平板：https://github.com/OceanSeeker-nq/kidsGarden/raw/res/apk/app-tablet-debug.apk
- TV：https://github.com/OceanSeeker-nq/kidsGarden/raw/res/apk/app-tv-debug.apk

也可在仓库 Actions 页下载 `kidsGarden-apks` 产物。debug 签名可直接安装；TV 端需允许安装未知来源应用。

## Git 约定

- 提交信息：`<模块>: <做了什么>`，如 `database: 合并 2.4 勘误后的 26 表 DDL`。
- 内容包源文件（content/）与 Schema、DDL 变更需同步更新台账。
- packages-dist/ 与构建产物不入库。