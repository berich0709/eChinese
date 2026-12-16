# VD-2 视频 Demo 页改用 VideoPlayer：可点字幕、全屏、印尼语词卡（对齐 HTML 原型）

- 里程碑：M22
- 执行：DeepSeek
- 模块：`:feature:practice`
- 前置：VD-1

## 目标

探索 → Demo 页（`Route.VideoDemoRoute`）改为基于 `VideoPlayer`（VD-1 的 overlay 插槽）实现，全屏可用；界面和讲解内容对齐 HTML 原型 `design/video-demo/index.html`（用浏览器打开对照）。

**注意**：当前 `discover/VideoDemoEntry.kt`、`VideoDemoModel.kt`、`VideoDemoContent.kt` 是改到一半的版本，`VideoDemoScreen.kt` 还是旧版，`:feature:practice` 现在编译不过（`VideoDemoFullscreen` 未定义、旧 Screen 引用了已删除的 `speaker` / `occurrences` / `demoSpeakerKey` / `openSheet` 等）。本卡负责收口，让它重新编译通过。

## 背景与约束

- 开始前先读：`AGENTS.md`、`feature/practice/README.md`、`design/video-demo/README.md`、HTML 原型源码（交互以原型为准）。
- 内容数据：`VideoDemoJson.kt` 是生成文件（`design/video-demo/build/enrich.py` → `app.py`），**不要手改**。字段：句子 `zh/id/tokens/cards/cs/structure/grammar{pattern,gloss,zh,id,examples[]}`；词典 `py/hsk/pos/id/noteId/tipId/colloc[]{zh,py,id}/examples[]{zh,py,id}/note/en`；总结 `zh/id/words/grammarDetail[]{pattern,gloss,example}`。`VideoDemoContent.kt` 已能解析 examples / noteId / grammarDetail，需补 `tipId`、`colloc`。
- 颜色、字号只从 `LocalTokens` 取；界面文案只从 `LocalStrings` 取（`DiscoverStrings`，三语齐全）；不写硬编码中文/印尼文。
- 不新增依赖；不改构建脚本。

## 要求

1. **播放器**：`VideoDemoEntry` 删除自建 session 和 `VideoDemoFullscreen`，改用 `VideoPlayer(source, overlay = { state -> 可点字幕 }, onEvent = …)`；用 `VideoEvent.Progress` / 状态驱动当前句、当前小句。全屏、横屏、隐藏系统栏全部由 `VideoPlayer` 负责。
2. **字幕层（overlay）**：只显示当前小句；每个词上标拼音（可关），重点词金色；下面一行印尼语翻译（可关）。点词：暂停 + 打开词卡。全屏时同样可点。
3. **页面下方**：只保留字幕即可——**不再显示整段句子列表和说话人标签**；底部三个按钮「讲解这句话 / 总结一下视频 / 生词本」打开底部面板（全屏横屏时面板从右侧出）。
4. **词卡**（底部面板）：词 + 拼音（🔊 朗读）+ HSK + 词性；印尼语释义；印尼语「Cara pakai」（noteId）；蓝色提示框「Tips untuk penutur Indonesia」（tipId）；「Kolokasi umum」（colloc：中文 / 拼音 / 印尼语）；「Contoh kalimat」（examples：中文 + 🔊 / 拼音 / 印尼语）；最后小字中文说明（note）和英文。讲解语言为中文时，用法改显示 note。**不显示「视频里出现几次」**。☆ 收藏进生词本。
5. **讲解这句话**：带拼音原句（可点词）、翻译、句子结构、语法点（印尼语说明 + 中文小字 + 2 条拼音例句）、重点词列表（每条一行印尼语用法）。
6. **总结**：印尼语摘要（讲解语言中文时显示中文）、重点词（可点）、6 个重点句型（gloss + 一条拼音例句）。
7. 删除不再使用的文案 key（`discover.demo.speaker.*`、`discover.demo.occurrences` 等），补新 key（Cara pakai、Kolokasi umum、Contoh kalimat、Tips untuk penutur Indonesia）三语。
8. 测试：更新 `VideoDemoModelTest`（解析 tipId / colloc / examples；点词暂停；单句循环；倍速）；新增 `VideoDemoShotTest` 三张截图：字幕层、词卡（「终于」）、讲解面板。

## 允许修改的路径

- 允许：`feature/practice/src/commonMain/kotlin/com/echinese/feature/practice/discover/VideoDemo*.kt`（`VideoDemoJson.kt` 除外）
- 允许：`feature/practice/src/commonMain/kotlin/com/echinese/feature/practice/discover/DiscoverStrings.kt`
- 允许：`feature/practice/src/commonTest/kotlin/com/echinese/feature/practice/discover/VideoDemo*`
- 允许：`feature/practice/src/jvmTest/kotlin/com/echinese/feature/practice/discover/VideoDemo*`
- 禁止：`VideoDemoJson.kt`、`**/build.gradle.kts`、`settings.gradle.kts`、`gradle/**`、`build-logic/**`、`.ds/**`、其他模块
- 其余路径一律不动。

## 验收标准

- [ ] `:feature:practice`、`:shell`、`:androidApp` 编译通过
- [ ] 真机：Demo 页点 ⛶ 横屏全屏，字幕可点、词卡可开、返回键退出全屏且不断播
- [ ] 词卡内容与 HTML 原型一致（对照「终于」「影响」「排队」三个词）
- [ ] ./ci.sh 六项 0；改动只在允许路径内；不新增依赖

## 必须运行的检查

1. `./ci.sh rules` → 0
2. `./ci.sh build :feature:practice` → 0
3. `./ci.sh test :feature:practice` → 0
4. `./ci.sh lint :feature:practice` → 0
5. `./ci.sh scope VD-2` → 0

## 交付物

- 改动文件清单；每条检查的命令与退出码；截图文件路径
- 未完成项、阻塞原因、所做的假设
