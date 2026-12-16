# XLG-CC-6 提示、多选限选、选项反馈

- 里程碑：M22
- 执行：DeepSeek
- 模块：`:engine:lesson`
- 前置：XLG-CC-5

## 目标

CC-0 已把 hints 传进 Step。界面上：学习模式可按需展开提示（考试隐藏）；多选按 selectCount 限选并提示还要选几项；答后显示选项级 feedback。

## 背景与约束

- 开始前先读：`AGENTS.md`、`engine/lesson/README.md`、样板代码（插件看 S-03，组件看 S-01，引擎看 S-02）。
- 颜色、圆角、字号只从 `LocalTokens` 取；界面文案只从 `LocalStrings` 取；不写任何硬编码颜色和中文/印尼文字符串。
- 不新增依赖；不修改任何构建脚本；不修改 `.ds/readonly.txt` 里登记的接口文件。
- 方案：docs/sop/29-组件对齐改造计划.md（必读第 2、3 节）。后端以 ~/code/learn 的 origin/main 为准（本地 main 旧，不要 checkout / pull，用 `git -C ~/code/learn show origin/main:<路径>` 读）：packages/edu/model/src/document.ts（Card :290、Group :302、Question :269、ContentItem :161-186）、packages/edu/specs/src/specs/*.ts（各组件 payload / response / 判分 / scoringPoints 与单测样例）、packages/modules/teaching/web/src/item-view.tsx 与 LessonPlayer.tsx（网页课程播放器）、packages/modules/exam/web/src/ui/ExamQuestionScreen.tsx（考试一屏一题、shared 只显示一次）。关键事实：match 已改成 candidates + rows（提交 150154bf），cloze 加了 bank / mode=bank / example（72b4a4cc），**组件 version 仍是 1，只能按字段识别新旧格式**。客户端转换在 core/data/src/commonMain/kotlin/com/echinese/core/data/learn/（LearnCourseConversion.kt、Learn*Adapter.kt），题型插件在 interactions/objective、interactions/cards，逐计分点上报见 CT-9。测试数据：从后端 specs 的 *.test.ts 样例构造 JSON 夹具放 core/data/src/jvmTest/resources/learn-v5/（不联网）。
- 后端 choice（specs/choice.ts:213、common.ts:53-70）：`selectCount?`、选项 `feedback?: LocalizedText`、`errorTags?`（考生卷去掉 feedback 与正确答案）。
- ① 提示：课时引擎在题目下方显示「提示」按钮（有 hints 时），点一次展开下一条，学习 / 复习模式可用，考试模式不显示；展开提示记一个 learning event（hint_used，含序号）。三语文案。
- ② 多选：适配器把 selectCount 写进 multi_choice payload；插件选满 selectCount 后其余选项不可再选（可取消已选），检查按钮在未选满时显示「还要选 N 项」（三语）并禁用；没有 selectCount 时保持现状。
- ③ 选项反馈：适配器把选项 feedback 透传；已检查后，被选中的选项下方显示其 feedback。
- ②b（第 1 轮阻塞的处理）Claude 已在 engine/step api/StepPlugin.kt 加默认方法 `pendingCheckCount(payload, response): Int?`（只读，已提交）。引擎（LessonScreen / LessonSession）用它决定检查按钮：> 0 时显示「还要选 N 项」并禁用，canCheck 同时受它限制；multi_choice 实现它（selectCount − 已选数），并在未选满时也上报部分作答（不再只暂存草稿）。
- ④ 截图：提示展开、多选还差 1 项、选项反馈各一张；单测覆盖限选与按钮文案。

## 允许修改的路径

- 允许：`engine/lesson/src/commonMain/kotlin/com/echinese/engine/lesson/**`
- 允许：`engine/lesson/src/commonTest/kotlin/com/echinese/engine/lesson/**`
- 允许：`engine/lesson/src/jvmTest/kotlin/com/echinese/engine/lesson/**`（截图测试，只能放 jvmTest）
- 允许：`engine/lesson/screenshots/XLG-CC-6/**`（截图测试基准图）
- 允许：`engine/lesson/src/commonMain/**`
- 允许：`engine/lesson/src/commonMain/kotlin/com/echinese/engine/lesson/LessonSession.kt`
- 允许：`engine/lesson/src/commonTest/**`
- 允许：`engine/lesson/src/jvmTest/**`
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
- [ ] 截图 3 张
- [ ] 改动只在「允许修改的路径」内
- [ ] 不新增依赖

## 必须运行的检查

按顺序执行，记录真实退出码；跑不了就写明原因，不要跳过。

1. `./ci.sh rules` → 期望退出码 0
2. `./ci.sh build :engine:lesson` → 期望退出码 0
3. `./ci.sh test :engine:lesson` → 期望退出码 0
4. `./ci.sh lint :engine:lesson` → 期望退出码 0
5. `./ci.sh shot :engine:lesson XLG-CC-6` → 期望退出码 0，截图输出到 `build/shots/XLG-CC-6/`
6. `./ci.sh scope XLG-CC-6` → 期望退出码 0

## 交付物

- 改动文件清单（新增 / 修改 / 删除）
- 每条检查的命令与退出码
- 截图文件路径（UI 任务）
- 未完成项、阻塞原因、需要决策的点；所做的假设

## 额外说明

- 任务书有矛盾或需要越界修改时，停下来报告，不要自行扩大范围。
- 不要提交 git，不要修改其他任务的文件。
