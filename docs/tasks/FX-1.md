# FX-1 稳定 AppFlowShotTest：等待文字超时 3 秒在高负载下偶发失败

- 里程碑：M19
- 执行：DeepSeek
- 模块：`:shell`
- 前置：无

## 目标

shell 的 AppFlowShotTest.waitForText（第 228 行附近）用 3000ms 超时，机器负载高（并行构建）时已两次偶发 ComposeTimeoutException，单独重跑全部通过。让它在高负载下也稳定。

## 背景与约束

- 开始前先读：`AGENTS.md`、`shell/README.md`、样板代码（插件看 S-03，组件看 S-01，引擎看 S-02）。
- 颜色、圆角、字号只从 `LocalTokens` 取；界面文案只从 `LocalStrings` 取；不写任何硬编码颜色和中文/印尼文字符串。
- 不新增依赖；不修改任何构建脚本；不修改 `.ds/readonly.txt` 里登记的接口文件。
- 证据：2026-12-10 01:32 与 2026-12-11 09:17 两次预检 `:shell:jvmTest` 失败，均为 AppFlowShotTest.waitForText 的 ComposeTimeoutException: Condition still not satisfied after 3000 ms；单独重跑 3/3 通过。
- ① waitForText 的超时改为 10_000ms（用一个具名常量，注释写明原因）；同文件其它 waitUntil 如果也是 3000ms 一并改用该常量。
- ② 不改被测代码，不删断言，不加 sleep。
- ③ 连跑 `./gradlew :shell:jvmTest --tests "*AppFlowShotTest*"` 3 次，贴退出码。

## 允许修改的路径

- 允许：`shell/src/commonMain/kotlin/com/echinese/shell/**`
- 允许：`shell/src/commonTest/kotlin/com/echinese/shell/**`
- 允许：`shell/src/jvmTest/**`
- 禁止：`**/build.gradle.kts`、`settings.gradle.kts`、`gradle/**`、`build-logic/**`、`.ds/**`、其他模块
- 其余路径一律不动。

## 要求

1. ①–③

## 验收标准

- [ ] ./ci.sh 六项 0
- [ ] 改动只在「允许修改的路径」内
- [ ] 不新增依赖

## 必须运行的检查

按顺序执行，记录真实退出码；跑不了就写明原因，不要跳过。

1. `./ci.sh rules` → 期望退出码 0
2. `./ci.sh build :shell` → 期望退出码 0
3. `./ci.sh test :shell` → 期望退出码 0
4. `./ci.sh lint :shell` → 期望退出码 0
5. `./ci.sh scope FX-1` → 期望退出码 0

## 交付物

- 改动文件清单（新增 / 修改 / 删除）
- 每条检查的命令与退出码
- 截图文件路径（UI 任务）
- 未完成项、阻塞原因、需要决策的点；所做的假设

## 额外说明

- 任务书有矛盾或需要越界修改时，停下来报告，不要自行扩大范围。
- 不要提交 git，不要修改其他任务的文件。
