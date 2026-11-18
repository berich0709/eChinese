# `:core:data`

**职责**：仓库接口的实现：本地数据库、内容缓存、学习事件与同步队列、下载管理、设置；每个仓库都有 Mock 实现。

**可以依赖**：core:model、core:platform

**禁止**：不依赖 Compose；不依赖 engine / feature

规则全文见 `docs/模块设计.md` 2.3；由 `./gradlew checkModuleRules` 强制检查。
