# XLG-CC-4 课内题组：共享材料固定在上方，切题音频不重播

- 里程碑：M22
- 执行：DeepSeek
- 模块：`:engine:lesson`
- 前置：XLG-CC-3

## 目标

CC-0 已给 Step 加了 group（共享材料只一份）。课时引擎按题组显示：shared 固定在上方（可折叠），切换同组小题只换下方题目区，共享音频不重播、不打断（这是比后端网页更好的体验，产品已同意按此做）。

## 背景与约束

- 开始前先读：`AGENTS.md`、`engine/lesson/README.md`、样板代码（插件看 S-03，组件看 S-01，引擎看 S-02）。
- 颜色、圆角、字号只从 `LocalTokens` 取；界面文案只从 `LocalStrings` 取；不写任何硬编码颜色和中文/印尼文字符串。
- 不新增依赖；不修改任何构建脚本；不修改 `.ds/readonly.txt` 里登记的接口文件。
- 方案：docs/sop/29-组件对齐改造计划.md（必读第 2、3 节）。后端以 ~/code/learn 的 origin/main 为准（本地 main 旧，不要 checkout / pull，用 `git -C ~/code/learn show origin/main:<路径>` 读）：packages/edu/model/src/document.ts（Card :290、Group :302、Question :269、ContentItem :161-186）、packages/edu/specs/src/specs/*.ts（各组件 payload / response / 判分 / scoringPoints 与单测样例）、packages/modules/teaching/web/src/item-view.tsx 与 LessonPlayer.tsx（网页课程播放器）、packages/modules/exam/web/src/ui/ExamQuestionScreen.tsx（考试一屏一题、shared 只显示一次）。关键事实：match 已改成 candidates + rows（提交 150154bf），cloze 加了 bank / mode=bank / example（72b4a4cc），**组件 version 仍是 1，只能按字段识别新旧格式**。客户端转换在 core/data/src/commonMain/kotlin/com/echinese/core/data/learn/（LearnCourseConversion.kt、Learn*Adapter.kt），题型插件在 interactions/objective、interactions/cards，逐计分点上报见 CT-9。测试数据：从后端 specs 的 *.test.ts 样例构造 JSON 夹具放 core/data/src/jvmTest/resources/learn-v5/（不联网）。
- 参考后端考试端 ExamQuestionScreen.tsx（shared 只显示一次）。本卡放开 engine/lesson 的 LessonSession.kt（只读精确路径）。
- ① 课时界面：当前步骤有 group 时，上方显示共享材料区（标题「共同材料 · 第 i / n 题」三语），默认展开，可折叠到一行；同组相邻步骤切换时共享区不重组（key 用 group.id），其中的音频播放器状态保持；离开该组（下一步 group 不同或为空）时共享区换掉 / 收起。
- ② 去掉 CC-0 里「临时把 shared 拼进题干」的过渡逻辑。
- ③ 考试 / 复习模式同样适用（StepMode 不区分）。
- ③b（CC-0 评审 C1）feature:learn 的完成页快照 LessonSnapshot.kt 与答题纸 AnswerSheet.kt 目前只渲染 step.stem，不显示 group.shared：回看题组小题时在题干上方显示共享材料（同组只显示一次或每题折叠显示，选简单一致的方式）。
- ④ 截图：题组第 1 题、第 2 题（共享区不变）、折叠态；单测 / 宿主测试：同组切题共享区节点不重建（用测试 tag 断言同一实例）。

## 允许修改的路径

- 允许：`engine/lesson/src/commonMain/kotlin/com/echinese/engine/lesson/**`
- 允许：`engine/lesson/src/commonTest/kotlin/com/echinese/engine/lesson/**`
- 允许：`engine/lesson/src/jvmTest/kotlin/com/echinese/engine/lesson/**`（截图测试，只能放 jvmTest）
- 允许：`engine/lesson/screenshots/XLG-CC-4/**`（截图测试基准图）
- 允许：`engine/lesson/src/commonMain/**`
- 允许：`engine/lesson/src/commonMain/kotlin/com/echinese/engine/lesson/LessonSession.kt`
- 允许：`engine/lesson/src/commonTest/**`
- 允许：`engine/lesson/src/jvmTest/**`
- 允许：`feature/learn/src/commonMain/**`
- 允许：`feature/learn/src/commonTest/**`
- 允许：`feature/learn/src/jvmTest/**`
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
5. `./ci.sh shot :engine:lesson XLG-CC-4` → 期望退出码 0，截图输出到 `build/shots/XLG-CC-4/`
6. `./ci.sh scope XLG-CC-4` → 期望退出码 0

## 交付物

- 改动文件清单（新增 / 修改 / 删除）
- 每条检查的命令与退出码
- 截图文件路径（UI 任务）
- 未完成项、阻塞原因、需要决策的点；所做的假设

## 额外说明

- 任务书有矛盾或需要越界修改时，停下来报告，不要自行扩大范围。
- 不要提交 git，不要修改其他任务的文件。
