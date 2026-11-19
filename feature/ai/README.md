# `:feature:ai`

**职责**：AI 老师板块：AI 老师 Tab（自由问答、情景对话入口、快捷动作）、对话页（`Route.AiChatRoute`）、学习页「AI 今日建议」首页模块。

**可以依赖**：core:*

**禁止**：依赖其他 feature、engine、interactions；直接调用任何模型 API（一律通过 core:data 的 `AiService`，密钥不进客户端）。

规则全文见 `docs/模块设计.md` 2.3；由 `./gradlew checkModuleRules` 强制检查。
