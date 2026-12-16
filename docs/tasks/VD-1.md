# VD-1 视频播放器加「画面叠加层」插槽：可点字幕在小窗和全屏里都能显示

- 里程碑：M22
- 执行：DeepSeek
- 模块：`:core:designsystem`
- 前置：—

## 目标

视频 Demo（探索 → Demo）要在画面上叠一层**可点的字幕**（每个词可点、上标拼音、下面一行印尼语）。现有 `VideoPlayer` 已经做好了全屏（横屏、隐藏系统栏、全屏层、换 Surface 不断播），但不支持在画面上叠自定义内容，所以 Demo 之前绕开了它，结果全屏不能用。

本卡给 `VideoPlayer` 加一个叠加层插槽，小窗和全屏都画它；不改任何现有调用方的行为。

## 背景与约束

- 开始前先读：`AGENTS.md`、`core/designsystem/README.md`、`docs/sop/26-音视频方案.md`、`components/video/` 下全部文件。
- 颜色、圆角、字号只从 `LocalTokens` 取；不写硬编码颜色和中文/印尼文字符串。
- 不新增依赖；不修改构建脚本；不修改 `.ds/readonly.txt` 里登记的文件。

## 要求

1. `VideoPlayer(...)` 新增可选参数 `overlay: (@Composable BoxScope.(VideoState) -> Unit)? = null`，默认 null 时行为与现在完全一致。
2. `VideoStage` 增加同名参数并在**画面之上、控制条之下**绘制；`VideoPlayer` 的小窗和 `VideoFullscreenContent` 的全屏都传进去（全屏时 overlay 用全屏尺寸）。
3. 叠加层里的点击（例如点字幕里的词）不能触发「点画面显示/隐藏控制条」；叠加层空白处的点击仍按原逻辑交给画面。
4. 新增可选参数 `onFullscreenChange: (Boolean) -> Unit = {}` 已有就复用 `VideoEvent.Fullscreen`，不要重复造事件。
5. 测试：`VideoPlayerTest` 增加两条——overlay 为 null 时组件树与原来一致；传 overlay 时小窗和全屏都能找到 overlay 里的 testTag。`VideoPlayerShotTest` 增加一张带叠加字幕的截图（小窗 + 全屏各一张）。

## 允许修改的路径

- 允许：`core/designsystem/src/commonMain/kotlin/com/echinese/core/designsystem/components/video/**`
- 允许：`core/designsystem/src/jvmTest/kotlin/com/echinese/core/designsystem/components/video/**`
- 禁止：`**/build.gradle.kts`、`settings.gradle.kts`、`gradle/**`、`build-logic/**`、`.ds/**`、其他模块
- 其余路径一律不动。

## 验收标准

- [ ] 现有所有 `VideoPlayer` 调用方无需修改即可编译，截图测试无差异
- [ ] 小窗、全屏都画出 overlay；点 overlay 内可点元素不切换控制条
- [ ] ./ci.sh 六项 0；改动只在允许路径内；不新增依赖

## 必须运行的检查

1. `./ci.sh rules` → 0
2. `./ci.sh build :core:designsystem` → 0
3. `./ci.sh test :core:designsystem` → 0
4. `./ci.sh lint :core:designsystem` → 0
5. `./ci.sh scope VD-1` → 0

## 交付物

- 改动文件清单；每条检查的命令与退出码；截图文件路径
- 未完成项、阻塞原因、所做的假设
