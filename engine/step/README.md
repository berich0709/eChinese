# `:engine:step`

**职责**：★ 步骤插件接口（StepPlugin / StepHost / StepUiState / StepMode）、注册表、题干块渲染（含点字查词）、选项渲染器、降级插件。

**可以依赖**：core:model、core:designsystem、core:platform

**禁止**：不依赖 interactions / feature；接口文件只读（见 .ds/readonly.txt）

规则全文见 `docs/模块设计.md` 2.3；由 `./gradlew checkModuleRules` 强制检查。
