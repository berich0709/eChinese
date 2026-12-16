# XLG-CC-2 新版填空：共享词库 bank、可复用、示例空、每空计分

- 里程碑：M22
- 执行：DeepSeek
- 模块：`:interactions:objective`
- 前置：XLG-CC-1

## 目标

后端 cloze 加了 bank / mode=bank / example（72b4a4cc），手机端遇到 mode=bank 会出错或跳过。实现新版填空。

## 背景与约束

- 开始前先读：`AGENTS.md`、`interactions/objective/README.md`、样板代码（插件看 S-03，组件看 S-01，引擎看 S-02）。
- 颜色、圆角、字号只从 `LocalTokens` 取；界面文案只从 `LocalStrings` 取；不写任何硬编码颜色和中文/印尼文字符串。
- 不新增依赖；不修改任何构建脚本；不修改 `.ds/readonly.txt` 里登记的接口文件。
- 方案：docs/sop/29-组件对齐改造计划.md（必读第 2、3 节）。后端以 ~/code/learn 的 origin/main 为准（本地 main 旧，不要 checkout / pull，用 `git -C ~/code/learn show origin/main:<路径>` 读）：packages/edu/model/src/document.ts（Card :290、Group :302、Question :269、ContentItem :161-186）、packages/edu/specs/src/specs/*.ts（各组件 payload / response / 判分 / scoringPoints 与单测样例）、packages/modules/teaching/web/src/item-view.tsx 与 LessonPlayer.tsx（网页课程播放器）、packages/modules/exam/web/src/ui/ExamQuestionScreen.tsx（考试一屏一题、shared 只显示一次）。关键事实：match 已改成 candidates + rows（提交 150154bf），cloze 加了 bank / mode=bank / example（72b4a4cc），**组件 version 仍是 1，只能按字段识别新旧格式**。客户端转换在 core/data/src/commonMain/kotlin/com/echinese/core/data/learn/（LearnCourseConversion.kt、Learn*Adapter.kt），题型插件在 interactions/objective、interactions/cards，逐计分点上报见 CT-9。测试数据：从后端 specs 的 *.test.ts 样例构造 JSON 夹具放 core/data/src/jvmTest/resources/learn-v5/（不联网）。
- 后端（origin/main packages/edu/specs/src/specs/cloze.ts:76-130、:285）：payload `{optionsLanguage, stem（{{bl_x}} 标空位）, bank?: ContentItem[]（≤12）, blanks: [{id: bl_…, mode: input|select|bank, example?: true, …}]}`；response `{blanks: {id: string}}`；每空一个计分点，示例空不计分。以后端代码为准核对 bank 空的答案字段名与是否可复用。
- ① 适配器（LearnClozeAdapter.kt）：bank 作为题级共享词库；mode=bank 的空从词库选；select 空保留各自候选；input 空保留打字；示例空预填答案。
- ② 插件（interactions/objective/fillblank/）：词库区共享，候选**可复用**（已用次数角标），填入不再从池中移除；示例空扁平、预填、不可操作；select 空的候选与 bank 分开显示（只在点中该空时显示它自己的候选）。现有演示题（候选不可复用）行为不变：用 payload 开关区分。
- ③ 判分与上报：每空一个点（pointId = 空 id），示例空不计；后端 cloze.test.ts 样例对照。
- ④ 截图：词库复用、示例空、select 空展开各一张。

## 允许修改的路径

- 允许：`interactions/objective/src/commonMain/kotlin/com/echinese/interactions/objective/**`
- 允许：`interactions/objective/src/commonTest/kotlin/com/echinese/interactions/objective/**`
- 允许：`interactions/objective/src/jvmTest/kotlin/com/echinese/interactions/objective/**`（截图测试，只能放 jvmTest）
- 允许：`interactions/objective/screenshots/XLG-CC-2/**`（截图测试基准图）
- 允许：`interactions/objective/src/commonMain/kotlin/com/echinese/interactions/objective/fillblank/**`
- 允许：`interactions/objective/src/commonTest/**`
- 允许：`interactions/objective/src/jvmTest/**`
- 允许：`core/data/src/commonMain/kotlin/com/echinese/core/data/learn/**`
- 允许：`core/data/src/commonTest/**`
- 允许：`core/data/src/jvmTest/**`
- 允许：`engine/scoring/src/commonMain/kotlin/com/echinese/engine/scoring/rules/**`
- 允许：`engine/scoring/src/commonTest/**`
- 禁止：`**/build.gradle.kts`、`settings.gradle.kts`、`gradle/**`、`build-logic/**`、`.ds/**`、其他模块
- 其余路径一律不动。

## 要求

1. ①–④

## 验收标准

- [ ] ./ci.sh 六项 0
- [ ] 截图 3 张
- [ ] 对照测试列出样例数
- [ ] 改动只在「允许修改的路径」内
- [ ] 不新增依赖

## 必须运行的检查

按顺序执行，记录真实退出码；跑不了就写明原因，不要跳过。

1. `./ci.sh rules` → 期望退出码 0
2. `./ci.sh build :interactions:objective` → 期望退出码 0
3. `./ci.sh test :interactions:objective` → 期望退出码 0
4. `./ci.sh lint :interactions:objective` → 期望退出码 0
5. `./ci.sh shot :interactions:objective XLG-CC-2` → 期望退出码 0，截图输出到 `build/shots/XLG-CC-2/`
6. `./ci.sh scope XLG-CC-2` → 期望退出码 0

## 交付物

- 改动文件清单（新增 / 修改 / 删除）
- 每条检查的命令与退出码
- 截图文件路径（UI 任务）
- 未完成项、阻塞原因、需要决策的点；所做的假设

## 额外说明

- 任务书有矛盾或需要越界修改时，停下来报告，不要自行扩大范围。
- 不要提交 git，不要修改其他任务的文件。
