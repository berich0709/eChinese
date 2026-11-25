# `:feature:learn`

**职责**：学习板块：学习 Tab（预计分数、今天、继续学习、单元与课、首页模块）、课程目录与单元指南、课页、课时宿主（整课 / 环节 / 今日 / 题组 / 复习 / 快速测试都经同一个 LessonEntry 播放）。

**可以依赖**：core:*、engine:lesson

**禁止**：不依赖其他 feature 和 interactions（规则 R1、R7）

规则全文见 `docs/模块设计.md` 2.3；由 `./gradlew checkModuleRules` 强制检查。
