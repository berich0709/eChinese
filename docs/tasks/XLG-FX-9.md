# XLG-FX-9 查课时页离开后是否组合泄漏（返回拦截器长期未释放）

- 里程碑：M22
- 执行：DeepSeek
- 模块：`:shell`
- 前置：XLG-FX-8

## 目标

XLG-FX-6 评审 C1：修复前真机上保存并退出后等 3 秒以上、连按两次返回都失灵，说明课时页的 InterceptBack 登记（即课时页组合）离开后长期未释放，与 FX-6 报告的「只在约 320ms 退出过渡里残留」不符。FX-6 的页面绑定让用户看不到问题，但泄漏若存在，每上一节课就多留一份课时页（播放器、音频、状态）。

## 背景与约束

- 开始前先读：`AGENTS.md`、`shell/README.md`、样板代码（插件看 S-03，组件看 S-01，引擎看 S-02）。
- 颜色、圆角、字号只从 `LocalTokens` 取；界面文案只从 `LocalStrings` 取；不写任何硬编码颜色和中文/印尼文字符串。
- 不新增依赖；不修改任何构建脚本；不修改 `.ds/readonly.txt` 里登记的接口文件。
- 来源：12-18 真机回归（main c48c8c57，OPPO 3B15BK010MD00000，后端课「HSK 1 · 问候与自我介绍」第 2 课「我是学生」）。
- ① debug 包可观测：NavState 每次登记 / 注销 / backOrExit 时打 `EchinesePerf: back registrations=N pages=[tab/route…]`（只在 debug，用现有日志 / 埋点通道，不加依赖）。
- ② 用 ① 在 JVM Compose 测试里挂真实的 LessonEntry（Demo 数据即可）走：课时页 → ✕ → 保存并退出 → 推进 3 秒时钟，断言课时页登记已注销、课时页组合已离开（可在测试里用 DisposableEffect 探针）。再测：学完一节走完成页 → 继续；错题订正中途退出。
- ③ 若 ② 发现不释放：查明原因（候选：AnimatedContent 退出过渡未结束 / 完成页最后一题快照 / LessonLoadingReveal / 协程作用域持有）并修复，单测锁定。若 ② 全部释放：在报告里写明，真机由 Claude 用 ① 的日志核对。
- ④ 不改 FX-6 的页面绑定逻辑。

## 允许修改的路径

- 允许：`shell/src/commonMain/kotlin/com/echinese/shell/**`
- 允许：`shell/src/commonTest/kotlin/com/echinese/shell/**`
- 允许：`shell/src/commonMain/**`
- 允许：`shell/src/commonTest/**`
- 允许：`shell/src/jvmTest/**`
- 允许：`engine/lesson/src/commonMain/kotlin/com/echinese/engine/lesson/ui/**`
- 允许：`engine/lesson/src/jvmTest/**`
- 允许：`feature/learn/src/commonMain/kotlin/com/echinese/feature/learn/lesson/**`
- 允许：`feature/learn/src/commonTest/**`
- 允许：`feature/learn/src/jvmTest/**`
- 禁止：`**/build.gradle.kts`、`settings.gradle.kts`、`gradle/**`、`build-logic/**`、`.ds/**`、其他模块
- 其余路径一律不动。

## 要求

1. ①–④

## 验收标准

- [ ] ./ci.sh 六项 0
- [ ] 报告写明是否泄漏及证据
- [ ] 改动只在「允许修改的路径」内
- [ ] 不新增依赖

## 必须运行的检查

按顺序执行，记录真实退出码；跑不了就写明原因，不要跳过。

1. `./ci.sh rules` → 期望退出码 0
2. `./ci.sh build :shell` → 期望退出码 0
3. `./ci.sh test :shell` → 期望退出码 0
4. `./ci.sh lint :shell` → 期望退出码 0
5. `./ci.sh scope XLG-FX-9` → 期望退出码 0

## 交付物

- 改动文件清单（新增 / 修改 / 删除）
- 每条检查的命令与退出码
- 截图文件路径（UI 任务）
- 未完成项、阻塞原因、需要决策的点；所做的假设

## 额外说明

- 任务书有矛盾或需要越界修改时，停下来报告，不要自行扩大范围。
- 不要提交 git，不要修改其他任务的文件。
