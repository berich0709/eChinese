# `:engine:exam`

**职责**：考试引擎：分部、题组、计时策略、翻页策略、答题卡、交卷、成绩。

**可以依赖**：engine:step、engine:scoring、core:data、core:designsystem

**禁止**：不认识任何具体题型插件（规则 R2）

规则全文见 `docs/模块设计.md` 2.3；由 `./gradlew checkModuleRules` 强制检查。
