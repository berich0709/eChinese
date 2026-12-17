# XLG-FX-7 多选题句子选项改列表排版

- 里程碑：M22
- 执行：DeepSeek
- 模块：`:interactions:objective`
- 前置：XLG-FX-6

## 目标

后端 choice 多选一律转成 3 列大字方块（LearnChoiceAdapter.kt:98 写死 columns=3），句子选项「我是学生。」被折成「我是学 / 生。」，右上角勾选框压在字上。按选项内容选排版：短的用方块网格，句子用列表。

## 背景与约束

- 开始前先读：`AGENTS.md`、`interactions/objective/README.md`、样板代码（插件看 S-03，组件看 S-01，引擎看 S-02）。
- 颜色、圆角、字号只从 `LocalTokens` 取；界面文案只从 `LocalStrings` 取；不写任何硬编码颜色和中文/印尼文字符串。
- 不新增依赖；不修改任何构建脚本；不修改 `.ds/readonly.txt` 里登记的接口文件。
- 来源：12-18 真机回归（main c48c8c57，OPPO 3B15BK010MD00000，后端课「HSK 1 · 问候与自我介绍」第 2 课「我是学生」）。
- 方案：docs/sop/29-组件对齐改造计划.md（必读第 2、3 节）。后端以 ~/code/learn 的 origin/main 为准（本地 main 旧，不要 checkout / pull，用 `git -C ~/code/learn show origin/main:<路径>` 读）：packages/edu/model/src/document.ts（Card :290、Group :302、Question :269、ContentItem :161-186）、packages/edu/specs/src/specs/*.ts（各组件 payload / response / 判分 / scoringPoints 与单测样例）、packages/modules/teaching/web/src/item-view.tsx 与 LessonPlayer.tsx（网页课程播放器）、packages/modules/exam/web/src/ui/ExamQuestionScreen.tsx（考试一屏一题、shared 只显示一次）。关键事实：match 已改成 candidates + rows（提交 150154bf），cloze 加了 bank / mode=bank / example（72b4a4cc），**组件 version 仍是 1，只能按字段识别新旧格式**。客户端转换在 core/data/src/commonMain/kotlin/com/echinese/core/data/learn/（LearnCourseConversion.kt、Learn*Adapter.kt），题型插件在 interactions/objective、interactions/cards，逐计分点上报见 CT-9。测试数据：从后端 specs 的 *.test.ts 样例构造 JSON 夹具放 core/data/src/jvmTest/resources/learn-v5/（不联网）。
- 现状：multi_choice 插件只有网格（MultiChoicePayload.columns 只认 2 / 3，MultiChoicePlugin.kt:93-140）；单选的适配器已用 layout=list（LearnChoiceAdapter.kt:69），可参照单选插件的列表样式，保持两者视觉一致（同一套 OptionCard、选中态、判后对错色）。
- ① multi_choice payload 增加 `layout: grid | list`（缺省 grid，演示内容不变）；list 时一行一个选项，左侧勾选框、右侧内容（文字左对齐、可换行；图 / 音按 CC-5 的多模态规则），勾选框不压内容。
- ② 适配器按选项内容决定：所有选项都是纯文字且去掉标点后 ≤ 2 个字 → grid 3 列；≤ 4 个字 → grid 2 列；否则（含句子、含图或音频）→ list。单选也用同一函数（现在单选固定 list，短词单选改成网格可选，按同一规则）。
- ③ selectCount 限选、「还要选 N 项」、选项 feedback（CC-6）在 list 与 grid 下都工作。
- ④ 截图：句子多选（本课这题：我是学生。/ 他是老师。/ 我学生是。/ 是我老师。）未选、选 1 项、判后三张；短词多选网格一张。单测覆盖排版选择函数。

## 允许修改的路径

- 允许：`interactions/objective/src/commonMain/kotlin/com/echinese/interactions/objective/**`
- 允许：`interactions/objective/src/commonTest/kotlin/com/echinese/interactions/objective/**`
- 允许：`interactions/objective/src/jvmTest/kotlin/com/echinese/interactions/objective/**`（截图测试，只能放 jvmTest）
- 允许：`interactions/objective/screenshots/XLG-FX-7/**`（截图测试基准图）
- 允许：`interactions/objective/src/commonMain/**`
- 允许：`interactions/objective/src/commonTest/**`
- 允许：`interactions/objective/src/jvmTest/**`
- 允许：`core/data/src/commonMain/kotlin/com/echinese/core/data/learn/**`
- 允许：`core/data/src/commonTest/**`
- 允许：`core/data/src/jvmTest/**`
- 禁止：`**/build.gradle.kts`、`settings.gradle.kts`、`gradle/**`、`build-logic/**`、`.ds/**`、其他模块
- 其余路径一律不动。

## 要求

1. ①–④

## 验收标准

- [ ] ./ci.sh 六项 0
- [ ] 截图 4 张
- [ ] 改动只在「允许修改的路径」内
- [ ] 不新增依赖

## 必须运行的检查

按顺序执行，记录真实退出码；跑不了就写明原因，不要跳过。

1. `./ci.sh rules` → 期望退出码 0
2. `./ci.sh build :interactions:objective` → 期望退出码 0
3. `./ci.sh test :interactions:objective` → 期望退出码 0
4. `./ci.sh lint :interactions:objective` → 期望退出码 0
5. `./ci.sh shot :interactions:objective XLG-FX-7` → 期望退出码 0，截图输出到 `build/shots/XLG-FX-7/`
6. `./ci.sh scope XLG-FX-7` → 期望退出码 0

## 交付物

- 改动文件清单（新增 / 修改 / 删除）
- 每条检查的命令与退出码
- 截图文件路径（UI 任务）
- 未完成项、阻塞原因、需要决策的点；所做的假设

## 额外说明

- 任务书有矛盾或需要越界修改时，停下来报告，不要自行扩大范围。
- 不要提交 git，不要修改其他任务的文件。
