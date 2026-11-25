# AGENTS.md —— 执行者（DeepSeek）编码规范

> 每张任务卡开工前必须先读本文件。本文件只读，由 Claude 维护。
> 和任务卡冲突时以任务卡为准；任务卡和本文件都没写到的，**停下来报告**，不要自己决定。

---

## 1. 你的角色

- 你是执行者：**只填空，不定规矩**。接口、模块边界、依赖、目录结构都已经定好。
- 只改任务卡「允许修改的路径」里的文件。需要越界时停下来报告。
- 不提交 git，不改构建脚本，不加依赖，不改 `.ds/readonly.txt` 登记的接口文件。

## 2. 工程结构

| 层 | 模块 | 一句话 |
|---|---|---|
| 板块 | `feature:*` | 用户看到的业务（学习、练习、备考、我的、账号、付费） |
| 引擎 | `engine:*` | 把题串起来的规则（课时播放器、考试引擎、判分、步骤接口） |
| 基础能力 | `interactions:*`、`core:designsystem` | 题型插件、题干、组件、token、文案 |
| 数据与平台 | `core:data`、`core:platform`、`core:model` | 协议、仓库、离线、平台服务 |
| 组装 | `shell`、`androidApp` | 注册插件、导航、Android 壳 |

- 目录：`<层>/<模块>/src/commonMain/kotlin/com/echinese/<层>/<模块>/<子包>/…`；单测在 `commonTest`；截图测试在 `jvmTest`。
- 包名：`com.echinese.<层>.<模块>.<子包>`。按领域命名，不按版本命名（不出现 v1 / v2 / legacy / new）；仓库只有一个容器 `Repositories`，页面和引擎只依赖它或它的单个字段（docs/sop/13）。
- 每个插件、每个题干块一个子包，**插件子包之间不互相引用**（interactions 里的 A 插件不能引用 B 插件）。
- `engine:step` 里的公共能力（`stem/text` 的逐字排版、`kit` 的选项卡片等）是给所有插件和题干块复用的，可以引用。
- 每个模块的 `README.md` 写了它负责什么、能依赖谁、禁止什么。

## 3. 设计约束（违反就是验收失败）

1. **跨平台**：正式代码只写在 `commonMain`。不要在 `commonMain` 里用 `java.*`、`android.*`、`System.currentTimeMillis()`；当前时间用注入的 `Clock`；日期显示和「还有 N 天」一律用 `core:designsystem` 的 `i18n/Dates.kt`（按设备时区算日历日），不要自己写日期换算。
2. **低端机流畅**：
   - 一屏只渲染需要的东西；列表用 `LazyColumn` / `LazyRow`；
   - 不做持续动画、大面积模糊、阴影叠加；动效一律走 `core:designsystem` 的动效分级（MotionLevel），不要自己写 `infiniteTransition`；
   - 图片按显示尺寸加载；不在组合函数里做 IO 和重计算（用 `remember` / 在 ViewModel 里算好）。
3. **包体小**：不加依赖。**不用 Material / Material3**（工程里没有这个依赖），只用 `foundation` + 我们自己的组件。
4. **换肤、换语言零改动**：颜色、圆角、字号、间距只从 `LocalTokens` 取；界面文案只从 `LocalStrings` 取（`str("learn.hud.streak")`）。学习内容（汉字、拼音、释义、例句）来自数据，不是界面文案。
   - 每个模块在自己的包里写一张文案表 `object XxxStrings : StringTable`（`prefix` 用模块名，如 `"learn."`），印尼语、英语、中文三份键必须一致；
   - 单测里调用 `XxxStrings.problems()` 断言为空；文案表在 `shell/.../Plugins.kt` 里注册一行。
5. **插件化**：新增题型、节点、题干块只能「新增文件 + 在 `shell/.../Plugins.kt` 加一行注册」，不能修改引擎和页面。

## 4. 写界面

- 组件优先用 `core:designsystem` 里已有的（按钮、卡片、标签、进度、面板、Toast、输入框 `ETextField`、单色图标 `EIcon`）。没有合适的，在报告里说明，不要在业务模块里自造一套。
- 视觉对齐原型：任务卡给了原型页面 id 和参考图 `docs/tasks/assets/<页面id>.png`；原型源文件是 `design/eChinese原型.html`，CSS 类名在任务卡里会提到（例如 `.wchip`、`.fb`），可以直接读源文件里的样式数值。
- 尺寸单位用 dp / sp；原型里的 px 等于 dp。
- 文本组件用 designsystem 提供的文本组件，不直接用 `BasicText` 写死样式。

## 5. 状态与数据

- 界面状态是不可变的 `data class XxxUiState`；事件通过回调函数向上传；**单向数据流**。
- 不要写全局可变单例（旧版的 `object XxxStore` + `mutableStateOf` 是反例）。
- 数据层（`core:data`）不依赖 Compose，对外用 `Flow` / `StateFlow`。
- 协议解析遇到不认识的类型要降级为 `Unknown`，不能崩溃。

## 6. 插件写法

照着样板 **S-03（`single_choice`）** 写：

- 插件只负责自己的界面和作答状态；**不负责**判分、计时、进度、上报、「检查/继续」按钮、反馈浮层（这些由引擎做）。
- 作答结果是结构化数据（例如 `{order:[…]}`），不是分数。
- 作答为空时调用 `host.onResponseChanged(null)`，引擎据此禁用「检查」。
- 学习模式和考试模式用同一个插件，差别只看 `host.mode`。

## 7. 测试

- **单测**（`commonTest`）：逻辑、编码解码往返、边界情况。测试名用中文或英文描述行为都可以。
- **截图测试**（`jvmTest`）：用 `runDesktopComposeUiTest(width = PHONE_WIDTH_PX, height = PHONE_HEIGHT_PX)` + `PhoneFrame { … }`，`captureRoboImage("build/outputs/roborazzi/<名字>.png")`，名字用任务卡验收标准里写的截图名。
- 测试只用 Mock 数据和示例 JSON（`core/model/src/commonTest/resources/`），不联网。

## 8. 禁止事项与门禁

| 禁止 | 由哪个检查拦截 |
|---|---|
| 改动超出任务卡允许路径；改只读接口 | `./ci.sh scope <ID>` |
| 模块间违规依赖 | `./ci.sh rules` |
| 硬编码颜色、硬编码界面文案 | `./ci.sh lint`（L1、L2） |
| 单个文件超过 400 行 | `./ci.sh lint`（L3） |
| 留 `println`、`TODO()` 占位 | `./ci.sh lint`（L4） |
| 包名和目录不一致 | `./ci.sh lint`（L5） |
| `commonMain` 里用 `java.*` / `android.*` | `./ci.sh lint`（L6） |
| 用 Material / Material3 | `./ci.sh lint`（L7） |
| 删除或修改 `Plugins.kt` 已有的注册行 | `./ci.sh scope`（S3） |
| 加依赖、改构建脚本 | `./ci.sh scope`（构建文件都在只读列表里） |
| Release 包超过 10MB | `./ci.sh size` |

## 9. 交付

最终答复按任务卡「交付物」一节的格式：改动文件清单、每条检查的命令和**真实退出码**、截图路径、未完成项和假设。跑不了的检查写「未运行 + 原因」，不要写「应该能过」。
