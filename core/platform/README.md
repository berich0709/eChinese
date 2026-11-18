# `:core:platform`

**职责**：平台服务接口与无第三方依赖的实现：音频播放、录音、设备档位、崩溃上报与埋点接口、推送与扫码接口。

**可以依赖**：core:model

**禁止**：不引入第三方 SDK（只能放在 androidApp）

规则全文见 `docs/模块设计.md` 2.3；由 `./gradlew checkModuleRules` 强制检查。
