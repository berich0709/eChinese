# RB-3 数据正确性：已完成不回退；per_blank 满分；排序题忽略标点；空步骤不崩

- 里程碑：M21
- 执行：DeepSeek
- 模块：`:core:data`
- 前置：RB-2

## 目标

修评审 P0-7、P1-9、P1-10、P1-16。

## 背景与约束

- 开始前先读：`AGENTS.md`、`core/data/README.md`、样板代码（插件看 S-03，组件看 S-01，引擎看 S-02）。
- 颜色、圆角、字号只从 `LocalTokens` 取；界面文案只从 `LocalStrings` 取；不写任何硬编码颜色和中文/印尼文字符串。
- 不新增依赖；不修改任何构建脚本；不修改 `.ds/readonly.txt` 里登记的接口文件。
- 依据：docs/sop/28-代码评审与修复计划.md（必读第 1 节核实结果）。只修卡里列出的问题，不顺手重构；每条修复配回归测试，测试名写明对应评审编号（如 P0-1）。
- ① P0-7：core/data study/LessonProgressMerge.kt 合并远端完成只写 state=DONE、completedAt，不补 sectionsDone；之后 LocalStudyRepository.kt:128–156 的 completeSection 按 sectionsDone 重算状态，把 DONE 打回 IN_PROGRESS、completedAt 置空。改为 DONE 单调：已完成的课再完成任意环节，state 仍 DONE、completedAt 保持最早的完成时间（可以更新 sectionsDone / stars）。测试：远端合并 DONE → 本地完成一个环节 → 仍 DONE、completedAt 不变；周报 / 连续天数不受影响。
- ② P1-9：engine/scoring PerBlankRule.kt:61 作答时 Graded.max 恒为 1，而 engine/exam DefaultExamSession.kt:274–281 未作答时 max 按空数，分部归一后「答错」与「留空」分母不同。统一约定：per_blank 的 max = 空数（score = 答对空数，部分得分按此）。同步检查课时引擎与上报（CT-9 的 points）不受影响；测试：同一题「全错」与「留空」在分部总分里分母一致。
- ③ P1-10：OrderRule.kt:41–45 先丢弃作答里规范化为空的元素，又用 actual.size != raw.size 判非法，导致带被忽略标点 / 空格的正确作答得 0。按原任务卡：规范化后为空的元素两侧（作答与标准答案）都丢弃，再比较。补反向测试：作答带被忽略的标点 / 空格 → 判对。
- ④ P1-16：engine/lesson LessonSession.kt:108–111 构造时 resolve(0)，空步骤列表 IndexOutOfBounds。在 LessonSession 入口拦截：空列表 → 会话直接进入「本课暂无可学内容」态（三语文案，提供返回），并上报一次解析问题；课时宿主（feature/learn）显示该空态。测试：空步骤不崩溃、显示空态。

## 允许修改的路径

- 允许：`core/data/src/commonMain/kotlin/com/echinese/core/data/**`
- 允许：`core/data/src/commonTest/kotlin/com/echinese/core/data/**`
- 允许：`core/data/src/commonMain/kotlin/com/echinese/core/data/study/**`
- 允许：`core/data/src/commonTest/**`
- 允许：`core/data/src/jvmTest/**`
- 允许：`engine/scoring/src/commonMain/**`
- 允许：`engine/scoring/src/commonTest/**`
- 允许：`engine/exam/src/commonMain/**`
- 允许：`engine/exam/src/commonTest/**`
- 允许：`engine/lesson/src/commonMain/**`
- 允许：`engine/lesson/src/commonTest/**`
- 允许：`engine/lesson/src/jvmTest/**`
- 允许：`feature/learn/src/commonMain/**`
- 允许：`feature/learn/src/commonTest/**`
- 禁止：`**/build.gradle.kts`、`settings.gradle.kts`、`gradle/**`、`build-logic/**`、`.ds/**`、其他模块
- 其余路径一律不动。

## 要求

1. ①–④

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
5. `./ci.sh scope RB-3` → 期望退出码 0

## 交付物

- 改动文件清单（新增 / 修改 / 删除）
- 每条检查的命令与退出码
- 截图文件路径（UI 任务）
- 未完成项、阻塞原因、需要决策的点；所做的假设

## 额外说明

- 任务书有矛盾或需要越界修改时，停下来报告，不要自行扩大范围。
- 不要提交 git，不要修改其他任务的文件。
