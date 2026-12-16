# XLG-CC-0 契约：题目提示 hints、课内题组（共享材料）

- 里程碑：M22
- 执行：DeepSeek
- 模块：`:core:data`
- 前置：XLG-FX-5

## 目标

为后续卡补数据契约：Item / Step 增加 hints；Step 增加题组信息（同一 Group 的小题共享 shared 材料）。本卡只做契约与转换透传，不做界面。

## 背景与约束

- 开始前先读：`AGENTS.md`、`core/data/README.md`、样板代码（插件看 S-03，组件看 S-01，引擎看 S-02）。
- 颜色、圆角、字号只从 `LocalTokens` 取；界面文案只从 `LocalStrings` 取；不写任何硬编码颜色和中文/印尼文字符串。
- 不新增依赖；不修改任何构建脚本；不修改 `.ds/readonly.txt` 里登记的接口文件。
- 方案：docs/sop/29-组件对齐改造计划.md（必读第 2、3 节）。后端以 ~/code/learn 的 origin/main 为准（本地 main 旧，不要 checkout / pull，用 `git -C ~/code/learn show origin/main:<路径>` 读）：packages/edu/model/src/document.ts（Card :290、Group :302、Question :269、ContentItem :161-186）、packages/edu/specs/src/specs/*.ts（各组件 payload / response / 判分 / scoringPoints 与单测样例）、packages/modules/teaching/web/src/item-view.tsx 与 LessonPlayer.tsx（网页课程播放器）、packages/modules/exam/web/src/ui/ExamQuestionScreen.tsx（考试一屏一题、shared 只显示一次）。关键事实：match 已改成 candidates + rows（提交 150154bf），cloze 加了 bank / mode=bank / example（72b4a4cc），**组件 version 仍是 1，只能按字段识别新旧格式**。客户端转换在 core/data/src/commonMain/kotlin/com/echinese/core/data/learn/（LearnCourseConversion.kt、Learn*Adapter.kt），题型插件在 interactions/objective、interactions/cards，逐计分点上报见 CT-9。测试数据：从后端 specs 的 *.test.ts 样例构造 JSON 夹具放 core/data/src/jvmTest/resources/learn-v5/（不联网）。
- Claude 设计（本卡由执行者实现，以下精确文件本卡放开修改）：core/model/src/commonMain/kotlin/com/echinese/core/model/play/Lesson.kt、core/model/src/commonMain/kotlin/com/echinese/core/model/course/Course.kt。
- ① Step 加 `val hints: List<LocalizedText> = emptyList()`、`val group: StepGroup? = null`；新增 `@Serializable data class StepGroup(val id: String, val shared: List<StemBlock> = emptyList(), val index: Int = 0, val count: Int = 1)`（放 Lesson.kt，与 Step 同包）。Item 加同名 hints 与 group，Item.toStep() 透传。全部默认值，旧数据 / 演示内容不受影响；序列化兼容（ignoreUnknownKeys 已开）。
- ② 转换：LearnCourseConversion 不再把 hints 丢掉（LearnCourseConversion.kt:169 的注释与丢弃逻辑删除），传进 Item.hints；Group 展开时每道小题带 StepGroup(id=gr_…, shared=共享材料转换后的题干块, index, count)，**同时停止把 shared 复制进每题 stem**（:183）——在 CC-4 题组界面完成前，课时引擎临时把 group.shared 拼在题干前面显示，保证界面行为不变（这一步放在引擎的题干拼装处，CC-4 再替换成固定区域）。
- ②b（FX-5 评审 C2）题目材料（materials / shared / stem.content）里不认识的组件也走 FX-5 的跳过汇总与上报（原因 unknown-type 等），不再静默丢弃。
- ③ 测试：hints 与 group 的序列化往返；后端样例转换后 hints 非空、同组小题 group.id 相同且 shared 只有一份；演示内容回归不变。

## 允许修改的路径

- 允许：`core/data/src/commonMain/kotlin/com/echinese/core/data/**`
- 允许：`core/data/src/commonTest/kotlin/com/echinese/core/data/**`
- 允许：`core/model/src/commonMain/kotlin/com/echinese/core/model/play/Lesson.kt`
- 允许：`core/model/src/commonMain/kotlin/com/echinese/core/model/course/Course.kt`
- 允许：`core/model/src/commonTest/**`
- 允许：`core/data/src/commonMain/kotlin/com/echinese/core/data/learn/**`
- 允许：`core/data/src/commonTest/**`
- 允许：`core/data/src/jvmTest/**`
- 允许：`engine/lesson/src/commonMain/kotlin/com/echinese/engine/lesson/ui/**`
- 允许：`engine/lesson/src/commonTest/**`
- 禁止：`**/build.gradle.kts`、`settings.gradle.kts`、`gradle/**`、`build-logic/**`、`.ds/**`、其他模块
- 其余路径一律不动。

## 要求

1. ①–③

## 验收标准

- [ ] ./ci.sh 六项 0
- [ ] 改动只在「允许修改的路径」内
- [ ] 不新增依赖

## 必须运行的检查

按顺序执行，记录真实退出码；跑不了就写明原因，不要跳过。

1. `./ci.sh rules` → 期望退出码 0
2. `./ci.sh build :core:data` → 期望退出码 0
3. `./ci.sh test :core:data` → 期望退出码 0
4. `./ci.sh lint :core:data` → 期望退出码 0
5. `./ci.sh scope XLG-CC-0` → 期望退出码 0

## 交付物

- 改动文件清单（新增 / 修改 / 删除）
- 每条检查的命令与退出码
- 截图文件路径（UI 任务）
- 未完成项、阻塞原因、需要决策的点；所做的假设

## 额外说明

- 任务书有矛盾或需要越界修改时，停下来报告，不要自行扩大范围。
- 不要提交 git，不要修改其他任务的文件。
