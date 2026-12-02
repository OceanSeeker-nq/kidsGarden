# 小芽成长 Android 工程

- 打开方式：Android Studio 打开 `android/` 目录，首次 Gradle Sync 由开发机执行（本仓库生成环境不跑构建）。
- 两个可安装 App：`app-tablet`（minSdk 29，横屏）、`app-tv`（minSdk 23，leanback）。
- 模块分层：core → domain → engine/data → feature → feature-tablet/tv → app。
- 所有 `Placeholder.kt` 为骨架占位，按 docs/平台化产品设计2.5-开发规格.md 的 P0/P1 计划替换。
- Room schema 导出目录：core/database/schemas（编码后生成，纳入 Git）。
- 依赖版本统一在 gradle/libs.versions.toml。