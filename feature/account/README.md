# `:feature:account`

**职责**：账号板块：欢迎/选语言、目标设置、登录（AuthProvider）、游客模式。

**可以依赖**：core:*

**禁止**：不依赖其他 feature（规则 R1）；页面跳转只用 Route

规则全文见 `docs/模块设计.md` 2.3；由 `./gradlew checkModuleRules` 强制检查。
