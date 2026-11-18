# `:interactions:speaking`

**职责**：口语插件：跟读录音（服务端 AI 判分，待出分）。

**可以依赖**：engine:step

**禁止**：同 interactions:objective；录音只能通过 StepHost.recorder()

规则全文见 `docs/模块设计.md` 2.3；由 `./gradlew checkModuleRules` 强制检查。
