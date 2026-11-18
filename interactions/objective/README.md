# `:interactions:objective`

**职责**：客观题插件：单选、判断、多选、填空、组句、配对（含句库匹配）、部首组字、描红。每个插件一个子包。

**可以依赖**：engine:step（及其传递的 core:model、core:designsystem）

**禁止**：不依赖 data / platform / 其他 interactions（规则 R3）；不写判分逻辑；子包之间不互相引用

规则全文见 `docs/模块设计.md` 2.3；由 `./gradlew checkModuleRules` 强制检查。
