# FX-3 测试里用完的 AppGraph 一律关闭：避免后台协程在全量测试中累积导致偶发超时

- 里程碑：M21
- 执行：DeepSeek
- 模块：`:shell`
- 前置：RB-2

## 目标

12-15 02:16 预检全量测试时 Z1ShotTest.waitForText 在 10 秒仍超时，单独跑和只跑 shell 都通过。测试里新建的 AppGraph 从不 close（RB-1 已提供 close()），appScope 的后台协程（内容刷新、上报、续期）在同一 JVM 里不断累积，负载高时拖慢后面的测试。

## 背景与约束

- 开始前先读：`AGENTS.md`、`shell/README.md`、样板代码（插件看 S-03，组件看 S-01，引擎看 S-02）。
- 颜色、圆角、字号只从 `LocalTokens` 取；界面文案只从 `LocalStrings` 取；不写任何硬编码颜色和中文/印尼文字符串。
- 不新增依赖；不修改任何构建脚本；不修改 `.ds/readonly.txt` 里登记的接口文件。
- 依据：docs/sop/28-代码评审与修复计划.md（必读第 1 节核实结果）。只修卡里列出的问题，不顺手重构；每条修复配回归测试，测试名写明对应评审编号（如 P0-1）。
- ① shell/src/jvmTest、shell/src/commonTest 里所有 new AppGraph(...) 的测试（grep -rln "AppGraph(" 约 30 个文件），在测试结束时调用 graph.close()：截图测试用 try/finally 或 @AfterTest；有共用构造函数（如 demoGraph()、signedInGraph()）的，在构造处登记、统一在 @AfterTest 关闭。
- ② 新增一个测试辅助（如 shell/src/jvmTest 的 GraphScope.kt：`fun <T> withGraph(graph: AppGraph, block: (AppGraph) -> T): T`），减少重复。
- ③ 不改被测代码；不延长超时；不加 sleep。
- ④ 验证：`./gradlew :shell:jvmTest :shell:testDebugUnitTest` 连跑 3 次，以及**全量** `./ci.sh test` 连跑 2 次，贴退出码。

## 允许修改的路径

- 允许：`shell/src/commonMain/kotlin/com/echinese/shell/**`
- 允许：`shell/src/commonTest/kotlin/com/echinese/shell/**`
- 允许：`shell/src/jvmTest/**`
- 允许：`shell/src/commonTest/**`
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
2. `./ci.sh build :shell` → 期望退出码 0
3. `./ci.sh test :shell` → 期望退出码 0
4. `./ci.sh lint :shell` → 期望退出码 0
5. `./ci.sh scope FX-3` → 期望退出码 0

## 交付物

- 改动文件清单（新增 / 修改 / 删除）
- 每条检查的命令与退出码
- 截图文件路径（UI 任务）
- 未完成项、阻塞原因、需要决策的点；所做的假设

## 额外说明

- 任务书有矛盾或需要越界修改时，停下来报告，不要自行扩大范围。
- 不要提交 git，不要修改其他任务的文件。
