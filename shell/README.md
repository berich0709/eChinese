# `:shell`

**职责**：组装：注册所有插件（Plugins.kt）、依赖图、导航宿主、Tab 栏、深度链接与扫码路由。唯一可以同时引用 interactions 和 feature 的模块。

**可以依赖**：全部 core / engine / interactions / feature

**禁止**：不写业务界面；只做组装

规则全文见 `docs/模块设计.md` 2.3；由 `./gradlew checkModuleRules` 强制检查。
