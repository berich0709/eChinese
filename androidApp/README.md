# `:androidApp`

**职责**：Android 壳：Application、单 Activity、第三方 SDK 的实现（Google 登录、崩溃上报等）。

**可以依赖**：shell、core:*

**禁止**：不写业务代码

规则全文见 `docs/模块设计.md` 2.3；由 `./gradlew checkModuleRules` 强制检查。
