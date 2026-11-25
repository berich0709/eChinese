# `:core:model`

**职责**：协议模型，按领域分包——`course`（课程、单元、课、环节、题、试卷内容、PlayIds）、`syllabus`（考纲与考点）、`study`（作答、掌握、计划、预计分数、周报）、`play`（播放协议：Lesson / Step / 题干 / 判分规格 / 考试 Paper，引擎与题型插件按它运行）、`account`、`commerce`、`config`、`learning`（学习事件）、`score`、`route`、`ext`、`ai`。纯数据，不含逻辑和界面。

**可以依赖**：不依赖任何模块

**禁止**：不写业务逻辑；不依赖 Compose；不引用平台 API

规则全文见 `docs/模块设计.md` 2.3；由 `./gradlew checkModuleRules` 强制检查。
