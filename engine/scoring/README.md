# `:engine:scoring`

**职责**：判分规则注册表与内置规则（exact / set / order / per_blank / numeric / stroke / remote / teacher）。纯逻辑，规则与服务端对齐。

**可以依赖**：core:model

**禁止**：不依赖 Compose 和 designsystem（规则 R4）

规则全文见 `docs/模块设计.md` 2.3；由 `./gradlew checkModuleRules` 强制检查。
