# XLG-CS-2 印章与完成态：课成绿方章、通过绿圆章、未通过朱砂圆章；当前位置改琥珀金

- 里程碑：M23
- 执行：DeepSeek
- 模块：`:core:designsystem`
- 前置：XLG-CS-1

## 目标

规范第 5、6、8 节：完成 / 通过必须是绿色，严禁用红色。课时完成页的朱红「完」改为翠绿方章「课成」；考试交卷按及格线盖绿圆章「通过」或朱砂圆章「未通过」；定级结果页同理。凡用朱红表示「当前 / 进行中」的地方改琥珀金。

## 背景与约束

- 开始前先读：`AGENTS.md`、`core/designsystem/README.md`、样板代码（插件看 S-03，组件看 S-01，引擎看 S-02）。
- 颜色、圆角、字号只从 `LocalTokens` 取；界面文案只从 `LocalStrings` 取；不写任何硬编码颜色和中文/印尼文字符串。
- 不新增依赖；不修改任何构建脚本；不修改 `.ds/readonly.txt` 里登记的接口文件。
- 规范：后端 C 端设计红线 `docs/frontend/c-side-design-spec.md`（~/code/learn，origin/main 8a487ad5，用 `git -C ~/code/learn show origin/main:docs/frontend/c-side-design-spec.md` 读），适用范围写明包括原生 App（eChinese）；产品负责人 12-19 定：App 与后端统一。交互语法以网页组件为唯一真源（packages/edu/components/src/views/*.tsx、packages/edu/subjects/zh/web/src/term/*.tsx），只升视觉、不另造交互。冲突时以本规范为准，覆盖 sop/19 的「朱红印章 / 金色下一步」等旧约定。学习者可见文字不得出现工程词、组件名、版本号（规范第 3 节）；文案三语，印尼语 +40% 不截断。
- 现状：core/designsystem/.../components/seal/Seal.kt 只有朱红方章（colors.bad）；使用处 engine/lesson/.../ui/done/LessonDoneScreen.kt、feature/account/.../onboard/PlacementResultScreen.kt、PlacementResultCards.kt、PlacementZeroResult.kt。
- ① Seal 组件改为 `Seal(text, shape = Square | Round, tone = Pass | Fail, size)`：Pass 用 colors.seal，Fail 用 colors.sealFail；按 tokens.sealStyle 画两种静态矢量样式：JadeGold（立体底边 + 金色描边 + 四角回纹）、CarvedInk（微残边刀刻 + 宣纸底纹）。规范里的 Lottie 动画、粒子、扫光这次不做（包体与低端机），只做静态矢量；MotionLevel 非 Off 时可加一次 200ms 落章缩放。
- ② 课时完成页：「课成」绿方章（印尼语 / 英语文案按三语表，英文 LESSON DONE）。定级结果页：用 Pass 方章。考试成绩页（feature/exam 的结果页）：有及格线时按结果盖「通过 / 未通过」圆章，未通过不带任何庆祝动效。
- ③ 全仓搜朱红表示「当前 / 进行中 / 下一步」的用法（colors.bad / flame 用作非错误语义），改用 gold；错误仍是 bad。列出改动清单写进报告。
- ④ 截图：课成、通过、未通过各一张（porcelain 与 paper 两套皮肤），单测覆盖 Seal 的 tone → 颜色。

## 允许修改的路径

- 允许：`core/designsystem/src/commonMain/kotlin/com/echinese/core/designsystem/**`
- 允许：`core/designsystem/src/commonTest/kotlin/com/echinese/core/designsystem/**`
- 允许：`core/designsystem/src/jvmTest/kotlin/com/echinese/core/designsystem/**`（截图测试，只能放 jvmTest）
- 允许：`core/designsystem/screenshots/XLG-CS-2/**`（截图测试基准图）
- 允许：`core/designsystem/src/commonMain/kotlin/com/echinese/core/designsystem/components/**`
- 允许：`core/designsystem/src/commonTest/**`
- 允许：`core/designsystem/src/jvmTest/**`
- 允许：`engine/lesson/src/commonMain/kotlin/com/echinese/engine/lesson/ui/**`
- 允许：`engine/lesson/src/commonMain/kotlin/com/echinese/engine/lesson/LessonStrings.kt`
- 允许：`engine/lesson/src/jvmTest/**`
- 允许：`feature/account/src/commonMain/**`
- 允许：`feature/account/src/jvmTest/**`
- 允许：`feature/exam/src/commonMain/**`
- 允许：`feature/exam/src/jvmTest/**`
- 允许：`feature/learn/src/commonMain/**`
- 允许：`feature/learn/src/jvmTest/**`
- 允许：`feature/practice/src/commonMain/**`
- 禁止：`**/build.gradle.kts`、`settings.gradle.kts`、`gradle/**`、`build-logic/**`、`.ds/**`、其他模块
- 其余路径一律不动。

## 要求

1. ①–④

## 验收标准

- [ ] ./ci.sh 六项 0
- [ ] 截图 6 张
- [ ] 改动只在「允许修改的路径」内
- [ ] 不新增依赖

## 必须运行的检查

按顺序执行，记录真实退出码；跑不了就写明原因，不要跳过。

1. `./ci.sh rules` → 期望退出码 0
2. `./ci.sh build :core:designsystem` → 期望退出码 0
3. `./ci.sh test :core:designsystem` → 期望退出码 0
4. `./ci.sh lint :core:designsystem` → 期望退出码 0
5. `./ci.sh shot :core:designsystem XLG-CS-2` → 期望退出码 0，截图输出到 `build/shots/XLG-CS-2/`
6. `./ci.sh scope XLG-CS-2` → 期望退出码 0

## 交付物

- 改动文件清单（新增 / 修改 / 删除）
- 每条检查的命令与退出码
- 截图文件路径（UI 任务）
- 未完成项、阻塞原因、需要决策的点；所做的假设

## 额外说明

- 任务书有矛盾或需要越界修改时，停下来报告，不要自行扩大范围。
- 不要提交 git，不要修改其他任务的文件。
