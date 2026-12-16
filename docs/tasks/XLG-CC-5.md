# XLG-CC-5 图文音选项：选项 / 词块 / 候选显示文 + 图 + 音，播放与选中分区；排序原位留影

- 里程碑：M22
- 执行：DeepSeek
- 模块：`:interactions:objective`
- 前置：XLG-CC-4

## 目标

后端 ContentItem 可同时带 text、imageId、audioId（document.ts:161-186）。现在选项只出文字或只出图、音频丢弃、整卡一个点击区；排序题选走的词块从池里消失导致重排。

## 背景与约束

- 开始前先读：`AGENTS.md`、`interactions/objective/README.md`、样板代码（插件看 S-03，组件看 S-01，引擎看 S-02）。
- 颜色、圆角、字号只从 `LocalTokens` 取；界面文案只从 `LocalStrings` 取；不写任何硬编码颜色和中文/印尼文字符串。
- 不新增依赖；不修改任何构建脚本；不修改 `.ds/readonly.txt` 里登记的接口文件。
- 方案：docs/sop/29-组件对齐改造计划.md（必读第 2、3 节）。后端以 ~/code/learn 的 origin/main 为准（本地 main 旧，不要 checkout / pull，用 `git -C ~/code/learn show origin/main:<路径>` 读）：packages/edu/model/src/document.ts（Card :290、Group :302、Question :269、ContentItem :161-186）、packages/edu/specs/src/specs/*.ts（各组件 payload / response / 判分 / scoringPoints 与单测样例）、packages/modules/teaching/web/src/item-view.tsx 与 LessonPlayer.tsx（网页课程播放器）、packages/modules/exam/web/src/ui/ExamQuestionScreen.tsx（考试一屏一题、shared 只显示一次）。关键事实：match 已改成 candidates + rows（提交 150154bf），cloze 加了 bank / mode=bank / example（72b4a4cc），**组件 version 仍是 1，只能按字段识别新旧格式**。客户端转换在 core/data/src/commonMain/kotlin/com/echinese/core/data/learn/（LearnCourseConversion.kt、Learn*Adapter.kt），题型插件在 interactions/objective、interactions/cards，逐计分点上报见 CT-9。测试数据：从后端 specs 的 *.test.ts 样例构造 JSON 夹具放 core/data/src/jvmTest/resources/learn-v5/（不联网）。
- ① 适配器（choice / order / match / cloze bank）把 ContentItem 原样转进 payload：text、image（媒体 URL）、audio（媒体 URL）、imageAlt（可能缺失，只作答后可见，不能当必有字段）。
- ② engine/step 的 kit 新增多模态选项内容组件（文字 + 可选图片 + 可选音频）：有音频时左侧一个播放圆钮（独立点击区，点它只播放、不选中），中间细竖线，右侧主体点选；只有图片时图片为主体。single_choice、multi_choice、reorder 词块、match 候选 / 行、fill_blank 词库都用它。若需要改 engine/step/api 的渲染器注册（只读），在报告里写明，由 Claude 处理。
- ③ 排序（reorder）：已选词块在池中原位留下同尺寸虚线空影，不重排；点答案区的词块飞回原位。
- ③b（CC-1 评审）新版配对：shuffleCandidates 按后端缺省语义打乱候选（种子 = 题 id，同一题顺序稳定）；已用次数角标只统计用户作答，示例行不计；纯图 / 纯音频的候选与行不再按缺字段跳过（多模态渲染后放开）。
- ④ 截图：图文音单选、带音词块排序（含空影）、带图配对候选各一张；单测：点播放区不改变作答。

## 允许修改的路径

- 允许：`interactions/objective/src/commonMain/kotlin/com/echinese/interactions/objective/**`
- 允许：`interactions/objective/src/commonTest/kotlin/com/echinese/interactions/objective/**`
- 允许：`interactions/objective/src/jvmTest/kotlin/com/echinese/interactions/objective/**`（截图测试，只能放 jvmTest）
- 允许：`interactions/objective/screenshots/XLG-CC-5/**`（截图测试基准图）
- 允许：`interactions/objective/src/commonMain/**`
- 允许：`engine/scoring/src/commonMain/kotlin/com/echinese/engine/scoring/rules/**`
- 允许：`engine/scoring/src/commonTest/**`
- 允许：`interactions/objective/src/commonTest/**`
- 允许：`interactions/objective/src/jvmTest/**`
- 允许：`engine/step/src/commonMain/kotlin/com/echinese/engine/step/kit/**`
- 允许：`engine/step/src/commonTest/**`
- 允许：`engine/step/src/jvmTest/**`
- 允许：`core/data/src/commonMain/kotlin/com/echinese/core/data/learn/**`
- 允许：`core/data/src/commonTest/**`
- 允许：`core/data/src/jvmTest/**`
- 禁止：`**/build.gradle.kts`、`settings.gradle.kts`、`gradle/**`、`build-logic/**`、`.ds/**`、其他模块
- 其余路径一律不动。

## 要求

1. ①–④

## 验收标准

- [ ] ./ci.sh 六项 0
- [ ] 截图 3 张
- [ ] 改动只在「允许修改的路径」内
- [ ] 不新增依赖

## 必须运行的检查

按顺序执行，记录真实退出码；跑不了就写明原因，不要跳过。

1. `./ci.sh rules` → 期望退出码 0
2. `./ci.sh build :interactions:objective` → 期望退出码 0
3. `./ci.sh test :interactions:objective` → 期望退出码 0
4. `./ci.sh lint :interactions:objective` → 期望退出码 0
5. `./ci.sh shot :interactions:objective XLG-CC-5` → 期望退出码 0，截图输出到 `build/shots/XLG-CC-5/`
6. `./ci.sh scope XLG-CC-5` → 期望退出码 0

## 交付物

- 改动文件清单（新增 / 修改 / 删除）
- 每条检查的命令与退出码
- 截图文件路径（UI 任务）
- 未完成项、阻塞原因、需要决策的点；所做的假设

## 额外说明

- 任务书有矛盾或需要越界修改时，停下来报告，不要自行扩大范围。
- 不要提交 git，不要修改其他任务的文件。
