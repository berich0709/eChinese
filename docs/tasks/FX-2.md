# FX-2 稳定 shell 全部截图测试：等待超时统一 10 秒（高负载下偶发失败）

- 里程碑：M19
- 执行：DeepSeek
- 模块：`:shell`
- 前置：FX-1

## 目标

FX-1 只修了 AppFlowShotTest，12-11 09:50 预检又在 Z1ShotTest.waitForText（5000ms）偶发超时，单独重跑 3/3 通过。shell/src/jvmTest 里还有多处 waitUntil(timeoutMillis = 5_000)。一次统一修好。

## 背景与约束

- 开始前先读：`AGENTS.md`、`shell/README.md`、样板代码（插件看 S-03，组件看 S-01，引擎看 S-02）。
- 颜色、圆角、字号只从 `LocalTokens` 取；界面文案只从 `LocalStrings` 取；不写任何硬编码颜色和中文/印尼文字符串。
- 不新增依赖；不修改任何构建脚本；不修改 `.ds/readonly.txt` 里登记的接口文件。
- 现有短超时：AppFlowShotTest.kt:186、SkinSunsetShotTest.kt:39/55/66、SettingsLanguageShotTest.kt:66/97/101/113、Z1ShotTest.kt:71/143 等（grep -rn "timeoutMillis = " shell/src/jvmTest）。
- ① 在 shell/src/jvmTest 新增一个共享常量文件（如 ShotTestTiming.kt：`internal const val SHOT_WAIT_TIMEOUT_MILLIS = 10_000L`，注释写明：并行构建时 CPU 繁忙，5 秒偶发不够）；所有 waitUntil / waitForText 改用它；AppFlowShotTest 的 WAIT_TIMEOUT_MILLIS 也改为引用它。
- ② 不改被测代码，不删断言，不加 sleep。
- ③ `./gradlew :shell:jvmTest` 连跑 3 次，贴退出码。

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
5. `./ci.sh scope FX-2` → 期望退出码 0

## 交付物

- 改动文件清单（新增 / 修改 / 删除）
- 每条检查的命令与退出码
- 截图文件路径（UI 任务）
- 未完成项、阻塞原因、需要决策的点；所做的假设

## 额外说明

- 任务书有矛盾或需要越界修改时，停下来报告，不要自行扩大范围。
- 不要提交 git，不要修改其他任务的文件。
