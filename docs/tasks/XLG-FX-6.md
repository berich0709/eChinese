# XLG-FX-6 保存并退出课时后系统返回键失灵

- 里程碑：M22
- 执行：DeepSeek
- 模块：`:shell`
- 前置：无

## 目标

用「保存并退出」离开课时后，回到课时详情页，系统返回键完全没反应（连按两次都不动）；左上角返回箭头正常。没进过课时直接在详情页按返回是正常的。

## 背景与约束

- 开始前先读：`AGENTS.md`、`shell/README.md`、样板代码（插件看 S-03，组件看 S-01，引擎看 S-02）。
- 颜色、圆角、字号只从 `LocalTokens` 取；界面文案只从 `LocalStrings` 取；不写任何硬编码颜色和中文/印尼文字符串。
- 不新增依赖；不修改任何构建脚本；不修改 `.ds/readonly.txt` 里登记的接口文件。
- 来源：12-18 真机回归（main c48c8c57，OPPO 3B15BK010MD00000，后端课「HSK 1 · 问候与自我介绍」第 2 课「我是学生」）。
- 复现：学习页点一节已学完的课 → 「从头再上一遍」→ 左上角 ✕ → 「保存并退出」→ 回到详情页 → 按系统返回键：无反应（必现）。
- 机制：MainActivity 的 OnBackPressedCallback → NavState.backOrExit()（shell/.../nav/NavState.kt:102）先调 interceptors.lastOrNull()；课时页 LessonScreen.kt:156 用 InterceptBack 登记拦截器，应在离开组合时 DisposableEffect.onDispose 注销（core/designsystem/.../slot/Slots.kt:63-70）。症状说明课时页的拦截器在离开后仍留在列表里，返回键被交给一个已经不在屏幕上的课时页（showExit 状态改了但没人画）。
- 要求先查明到底是哪条路径没注销（候选：LessonFlowView 里的最后一题静态快照 / 播放器在 AnimatedContent 退出过渡里又组合了一次 / onClose 里 scope.launch { saveResume; nav.back() } 与锁定导航（NavHost.kt:219 locked 时 back 被忽略）的时序 / 其它），在评审记录里写清根因，不要只做兜底。
- ① 修根因，保证页面离开组合后拦截器一定被移除。② 兜底：拦截器登记时绑定所在页面（NavPage key / Route），backOrExit 只交给当前栈顶页面登记的拦截器；不属于栈顶的忽略。若需改 InterceptBack 的实现，本卡放开精确文件 core/designsystem/src/commonMain/kotlin/com/echinese/core/designsystem/slot/Slots.kt，但 BackInterceptors 接口签名与 InterceptBack 的参数不得改（其它调用方：考试 PaperEntry、视频全屏、开通流程页）。
- ③ 测试：NavState 单测（登记 → 页面出栈 → backOrExit 走出栈）；Compose 测试模拟 课时页压栈 → 保存并退出 → 系统返回 回到上一级；考试页、视频全屏返回行为回归不变。
- ④ 真机验收由 Claude 做：上面复现步骤，按返回应回到学习页。

## 允许修改的路径

- 允许：`shell/src/commonMain/kotlin/com/echinese/shell/**`
- 允许：`shell/src/commonTest/kotlin/com/echinese/shell/**`
- 允许：`shell/src/commonMain/**`
- 允许：`shell/src/commonTest/**`
- 允许：`shell/src/jvmTest/**`
- 允许：`core/designsystem/src/commonMain/kotlin/com/echinese/core/designsystem/slot/Slots.kt`
- 允许：`engine/lesson/src/commonMain/kotlin/com/echinese/engine/lesson/ui/**`
- 允许：`engine/lesson/src/commonTest/**`
- 允许：`engine/lesson/src/jvmTest/**`
- 允许：`feature/learn/src/commonMain/kotlin/com/echinese/feature/learn/lesson/**`
- 允许：`feature/learn/src/commonTest/**`
- 允许：`feature/learn/src/jvmTest/**`
- 禁止：`**/build.gradle.kts`、`settings.gradle.kts`、`gradle/**`、`build-logic/**`、`.ds/**`、其他模块
- 其余路径一律不动。

## 要求

1. ①–③

## 验收标准

- [ ] ./ci.sh 六项 0
- [ ] 评审记录写明根因
- [ ] 改动只在「允许修改的路径」内
- [ ] 不新增依赖

## 必须运行的检查

按顺序执行，记录真实退出码；跑不了就写明原因，不要跳过。

1. `./ci.sh rules` → 期望退出码 0
2. `./ci.sh build :shell` → 期望退出码 0
3. `./ci.sh test :shell` → 期望退出码 0
4. `./ci.sh lint :shell` → 期望退出码 0
5. `./ci.sh scope XLG-FX-6` → 期望退出码 0

## 交付物

- 改动文件清单（新增 / 修改 / 删除）
- 每条检查的命令与退出码
- 截图文件路径（UI 任务）
- 未完成项、阻塞原因、需要决策的点；所做的假设

## 额外说明

- 任务书有矛盾或需要越界修改时，停下来报告，不要自行扩大范围。
- 不要提交 git，不要修改其他任务的文件。
