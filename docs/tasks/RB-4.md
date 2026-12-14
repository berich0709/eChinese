# RB-4 设置页：未接线的选项先隐藏；接上语速、自动发音、仅 Wi-Fi 下载

- 里程碑：M21
- 执行：DeepSeek
- 模块：`:feature:profile`
- 前置：RB-3

## 目标

修评审 P1-11：设置页不再出现「看起来生效、实际没接」的选项。

## 背景与约束

- 开始前先读：`AGENTS.md`、`feature/profile/README.md`、样板代码（插件看 S-03，组件看 S-01，引擎看 S-02）。
- 颜色、圆角、字号只从 `LocalTokens` 取；界面文案只从 `LocalStrings` 取；不写任何硬编码颜色和中文/印尼文字符串。
- 不新增依赖；不修改任何构建脚本；不修改 `.ds/readonly.txt` 里登记的接口文件。
- 依据：docs/sop/28-代码评审与修复计划.md（必读第 1 节核实结果）。只修卡里列出的问题，不顺手重构；每条修复配回归测试，测试名写明对应评审编号（如 P0-1）。
- 产品决定（12-15）：语速（audioRate）、自动发音（autoplayAudio）、仅 Wi-Fi 下载（wifiOnlyDownload）这次接上；深色模式（darkMode）、字号（fontScale）、繁简（script）、视频清晰度（videoQuality）、复习提醒（reviewReminder）先隐藏（SettingsGroups.kt / SettingsScreen.kt 里不渲染这几行；字段与持久化保留，不删契约）。
- ① 语速：AudioPlayer.play 的 speed 默认取 UserSettings.audioRate（题干音频、字词卡读音、例句；跟读示范也用）；单步的慢速按钮仍按 0.6 覆盖。
- ② 自动发音：autoplayAudio=true 时，字词卡与带音频题干的步骤出现时自动播一次（引擎 / 题干块读取设置，经现有设置仓库或 StepHost 已有能力传入，不新增契约；没有现成通道就在 shell 的课时宿主里处理）。
- ③ 仅 Wi-Fi 下载：wifiOnlyDownload=true 时，MediaPrefetch 的所有预取（含打开课时的本课 / 下一课）都传 wifiOnly=true；false 时按现状。
- ④ 截图：设置页（隐藏后）一张；单测：三项设置各自生效（假 AudioPlayer 记录 speed / 自动播放调用；假 MediaCache 记录 wifiOnly）。

## 允许修改的路径

- 允许：`feature/profile/src/commonMain/kotlin/com/echinese/feature/profile/**`
- 允许：`feature/profile/src/commonTest/kotlin/com/echinese/feature/profile/**`
- 允许：`feature/profile/src/jvmTest/kotlin/com/echinese/feature/profile/**`（截图测试，只能放 jvmTest）
- 允许：`feature/profile/screenshots/RB-4/**`（截图测试基准图）
- 允许：`feature/profile/src/commonMain/**`
- 允许：`feature/profile/src/commonTest/**`
- 允许：`feature/profile/src/jvmTest/**`
- 允许：`shell/src/commonMain/**`
- 允许：`shell/src/commonTest/**`
- 允许：`engine/step/src/commonMain/kotlin/com/echinese/engine/step/stem/**`
- 允许：`engine/step/src/commonTest/**`
- 允许：`interactions/cards/src/commonMain/kotlin/com/echinese/interactions/cards/wordcard/**`
- 允许：`interactions/cards/src/commonTest/**`
- 允许：`engine/lesson/src/commonMain/**`
- 允许：`engine/lesson/src/commonTest/**`
- 禁止：`**/build.gradle.kts`、`settings.gradle.kts`、`gradle/**`、`build-logic/**`、`.ds/**`、其他模块
- 其余路径一律不动。

## 要求

1. ①–④

## 验收标准

- [ ] ./ci.sh 六项 0
- [ ] 截图：设置页
- [ ] 改动只在「允许修改的路径」内
- [ ] 不新增依赖

## 必须运行的检查

按顺序执行，记录真实退出码；跑不了就写明原因，不要跳过。

1. `./ci.sh rules` → 期望退出码 0
2. `./ci.sh build :feature:profile` → 期望退出码 0
3. `./ci.sh test :feature:profile` → 期望退出码 0
4. `./ci.sh lint :feature:profile` → 期望退出码 0
5. `./ci.sh shot :feature:profile RB-4` → 期望退出码 0，截图输出到 `build/shots/RB-4/`
6. `./ci.sh scope RB-4` → 期望退出码 0

## 交付物

- 改动文件清单（新增 / 修改 / 删除）
- 每条检查的命令与退出码
- 截图文件路径（UI 任务）
- 未完成项、阻塞原因、需要决策的点；所做的假设

## 额外说明

- 任务书有矛盾或需要越界修改时，停下来报告，不要自行扩大范围。
- 不要提交 git，不要修改其他任务的文件。
