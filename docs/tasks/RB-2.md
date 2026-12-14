# RB-2 发布模式由构建决定：release 默认真实模式；测试替身不进正式包

- 里程碑：M21
- 执行：DeepSeek
- 模块：`:androidApp`
- 前置：RB-1

## 目标

修评审 P0-2、P0-3：正式包不再固定演示模式、不再发放全部权益；扫码、埋点不再用测试替身。

## 背景与约束

- 开始前先读：`AGENTS.md`、`androidApp/README.md`、样板代码（插件看 S-03，组件看 S-01，引擎看 S-02）。
- 颜色、圆角、字号只从 `LocalTokens` 取；界面文案只从 `LocalStrings` 取；不写任何硬编码颜色和中文/印尼文字符串。
- 不新增依赖；不修改任何构建脚本；不修改 `.ds/readonly.txt` 里登记的接口文件。
- 依据：docs/sop/28-代码评审与修复计划.md（必读第 1 节核实结果）。只修卡里列出的问题，不顺手重构；每条修复配回归测试，测试名写明对应评审编号（如 P0-1）。
- P0-2：MainActivity.kt:130 写死 mode = DataSourceMode.Demo；Demo 模式注入演示考试目标（AppGraph.kt:121–126）并发放 ALL_SCOPE 权益（AppGraph.kt:236–241）。P0-3：MainActivity.kt:115 fakePlatform().copy(...) 漏了 scanner、analytics，落到 FakeScanner（固定返回演示链接）和 RecordingAnalytics（内存 List 永不清理）。
- ① BuildConfig 新键 DATA_MODE（local.properties 或环境变量；取值 demo / real）。**构建脚本由 Claude 改**（build-logic 已加，见下），本卡只读取 BuildConfig.DATA_MODE：debug 默认 demo、release 默认 real；值不认识按 real。MainActivity / EchineseApp 按它传 DataSourceMode。
- ② Real 模式下：不注入演示目标、不发放 ALL_SCOPE（权益为空 = 现状的 MockEntitlementRepository()）。**注意产品决定「演示阶段全部内容开放」**：权益拦截本身还没接入（评审 P1-17，随付费排期），所以 Real 模式下用户实际体验不变，只是不再发放演示权益。
- ③ 新增 androidApp/platform 的 DisabledScanner（start 返回「暂不支持」结果，扫码页据此显示「暂不支持扫码」三语提示，不返回任何链接）与 NoopAnalytics（丢弃事件，不占内存）；生产壳不再从 fakePlatform() 起步，PlatformServices 的每个字段都显式给出生产实现。core:platform 的 fake 包只给测试用。
- ④ 单测：release 配置解析为 real；Real 模式无 dev-all 权益、无演示目标；生产 PlatformServices 里没有 Fake* 类型（反射检查类名）。

## 允许修改的路径

- 允许：`androidApp/src/main/kotlin/com/echinese/app/**`
- 允许：`androidApp/src/test/kotlin/com/echinese/app/**`
- 允许：`androidApp/src/main/**`
- 允许：`androidApp/src/test/**`
- 允许：`shell/src/commonMain/**`
- 允许：`shell/src/commonTest/**`
- 允许：`feature/practice/src/commonMain/kotlin/com/echinese/feature/practice/scan/**`
- 允许：`shell/src/commonMain/kotlin/com/echinese/shell/scan/**`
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
2. `./ci.sh build :androidApp` → 期望退出码 0
3. `./ci.sh test :androidApp` → 期望退出码 0
4. `./ci.sh lint :androidApp` → 期望退出码 0
5. `./ci.sh scope RB-2` → 期望退出码 0

## 交付物

- 改动文件清单（新增 / 修改 / 删除）
- 每条检查的命令与退出码
- 截图文件路径（UI 任务）
- 未完成项、阻塞原因、需要决策的点；所做的假设

## 额外说明

- 任务书有矛盾或需要越界修改时，停下来报告，不要自行扩大范围。
- 不要提交 git，不要修改其他任务的文件。
