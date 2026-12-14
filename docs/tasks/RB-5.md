# RB-5 考试：草稿持久化、交卷失败可重试、按时钟计时、开考预检

- 里程碑：M21
- 执行：DeepSeek
- 模块：`:feature:exam`
- 前置：RB-4

## 目标

修评审 P0-4、P0-5、P1-15：退出考试不丢作答（与文案一致）；交卷写库失败不丢成绩；计时不受卡顿 / 后台影响；含不支持题型的试卷不开考。

## 背景与约束

- 开始前先读：`AGENTS.md`、`feature/exam/README.md`、样板代码（插件看 S-03，组件看 S-01，引擎看 S-02）。
- 颜色、圆角、字号只从 `LocalTokens` 取；界面文案只从 `LocalStrings` 取；不写任何硬编码颜色和中文/印尼文字符串。
- 不新增依赖；不修改任何构建脚本；不修改 `.ds/readonly.txt` 里登记的接口文件。
- 依据：docs/sop/28-代码评审与修复计划.md（必读第 1 节核实结果）。只修卡里列出的问题，不顺手重构；每条修复配回归测试，测试名写明对应评审编号（如 P0-1）。
- ① P0-4：feature/exam run/PaperEntry.kt:104 的 ExamSession 只在 remember 里，:180 ConfirmKind.Exit 直接 nav.back()；ExamStrings.kt:279「已作答的部分会保存，计时不会停」。实现草稿：作答、当前位置、开考时刻（墙钟）按 owner 存本机 kv（每份试卷一份，交卷后删除）；重新进入同一试卷时恢复作答与位置，剩余时间 = 时限 − (现在 − 开考时刻)，已超时则直接自动交卷。Activity 重建同样恢复。练习模式（exit_practice「练习进度不会保存」）保持不存。
- ② P0-5：PaperEntry.kt:116–147 submitPaperResult 返回 false 只置 resultFailed。改为：显示「成绩保存失败」+「重试」（三语）；同时把成绩写进本地待提交（kv），下次打开备考页自动补写并提示。
- ③ P1-15：DefaultExamSession.kt:182–196 只扣传入的 elapsedSec。改为基于注入的 Clock 记录截止时间（deadline），每次 tick 用 deadline − now 现算剩余；主线程卡顿、切后台都不影响。
- ④ P1-15：ExamRuntime.kt:30 开考前调用 StepResolver.preflight / FallbackPolicy.forExam；有不支持的题型时 open 返回预检失败，宿主显示「这份试卷需要新版 App」并不开考。
- ⑥（评审补充，第 1 轮阻塞的处理）契约 Claude 已加（只读）：engine/exam runtime/ExamRuntime.kt 的 `preflight(paper): List<Resolution.Unsupported>`（宿主先调它，非空就不 open，显示预检失败态）；core/data api/Repositories.kt 的 StudyRepository 默认方法 paperDraft / putPaperDraft / pendingPaperResults / putPendingPaperResult（JSON 由考试板块自己定义；LocalStudyRepository 在 core/data study 里实现，存 kv、按 owner 分开）。三语文案：exam.preflight.title「这份试卷需要新版 App」/ Ujian ini memerlukan versi aplikasi terbaru / This test needs a newer app version；exam.result.save_failed「成绩保存失败」/ Gagal menyimpan nilai / Couldn't save your score；exam.result.retry「重试」/ Coba lagi / Retry。截图名：exam_preflight_failed、exam_result_save_failed。
- ⑤ 测试：退出后重进恢复作答与剩余时间；超时后重进自动交卷；交卷写库失败显示重试且待提交被补写；时钟前进 10 分钟（不 tick）后剩余时间正确；含未注册题型的试卷被拦。截图：交卷失败态、预检失败态。

## 允许修改的路径

- 允许：`feature/exam/src/commonMain/kotlin/com/echinese/feature/exam/**`
- 允许：`feature/exam/src/commonTest/kotlin/com/echinese/feature/exam/**`
- 允许：`feature/exam/src/jvmTest/kotlin/com/echinese/feature/exam/**`（截图测试，只能放 jvmTest）
- 允许：`feature/exam/screenshots/RB-5/**`（截图测试基准图）
- 允许：`feature/exam/src/commonMain/**`
- 允许：`feature/exam/src/commonTest/**`
- 允许：`feature/exam/src/jvmTest/**`
- 允许：`engine/exam/src/commonMain/**`
- 允许：`engine/exam/src/commonTest/**`
- 允许：`core/data/src/commonMain/kotlin/com/echinese/core/data/study/**`
- 允许：`core/data/src/commonTest/**`
- 禁止：`**/build.gradle.kts`、`settings.gradle.kts`、`gradle/**`、`build-logic/**`、`.ds/**`、其他模块
- 其余路径一律不动。

## 要求

1. ①–⑤

## 验收标准

- [ ] ./ci.sh 六项 0
- [ ] 截图 2 张
- [ ] 改动只在「允许修改的路径」内
- [ ] 不新增依赖

## 必须运行的检查

按顺序执行，记录真实退出码；跑不了就写明原因，不要跳过。

1. `./ci.sh rules` → 期望退出码 0
2. `./ci.sh build :feature:exam` → 期望退出码 0
3. `./ci.sh test :feature:exam` → 期望退出码 0
4. `./ci.sh lint :feature:exam` → 期望退出码 0
5. `./ci.sh shot :feature:exam RB-5` → 期望退出码 0，截图输出到 `build/shots/RB-5/`
6. `./ci.sh scope RB-5` → 期望退出码 0

## 交付物

- 改动文件清单（新增 / 修改 / 删除）
- 每条检查的命令与退出码
- 截图文件路径（UI 任务）
- 未完成项、阻塞原因、需要决策的点；所做的假设

## 额外说明

- 任务书有矛盾或需要越界修改时，停下来报告，不要自行扩大范围。
- 不要提交 git，不要修改其他任务的文件。
