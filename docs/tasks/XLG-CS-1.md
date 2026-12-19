# XLG-CS-1 皮肤对齐后端：语义色、5 套亮色皮肤 + 暗色、印章风格

- 里程碑：M23
- 执行：DeepSeek
- 模块：`:core:designsystem`
- 前置：无

## 目标

按后端规范第 5 节重做皮肤：状态语义（绿 = 正确 / 完成，红 = 错误，琥珀金 = 部分得分 / 提示 / 计时警示）；默认皮肤改为「景德青花」，另有宋瓷霁青、暮山紫靛、暖宣纸墨（= 现在的 paper）、活力珊瑚橘 4 套可选，暗色独立；皮肤带 sealStyle。

## 背景与约束

- 开始前先读：`AGENTS.md`、`core/designsystem/README.md`、样板代码（插件看 S-03，组件看 S-01，引擎看 S-02）。
- 颜色、圆角、字号只从 `LocalTokens` 取；界面文案只从 `LocalStrings` 取；不写任何硬编码颜色和中文/印尼文字符串。
- 不新增依赖；不修改任何构建脚本；不修改 `.ds/readonly.txt` 里登记的接口文件。
- 规范：后端 C 端设计红线 `docs/frontend/c-side-design-spec.md`（~/code/learn，origin/main 8a487ad5，用 `git -C ~/code/learn show origin/main:docs/frontend/c-side-design-spec.md` 读），适用范围写明包括原生 App（eChinese）；产品负责人 12-19 定：App 与后端统一。交互语法以网页组件为唯一真源（packages/edu/components/src/views/*.tsx、packages/edu/subjects/zh/web/src/term/*.tsx），只升视觉、不另造交互。冲突时以本规范为准，覆盖 sop/19 的「朱红印章 / 金色下一步」等旧约定。学习者可见文字不得出现工程词、组件名、版本号（规范第 3 节）；文案三语，印尼语 +40% 不截断。
- 契约（本卡放开精确文件）：core/designsystem/.../tokens/Tokens.kt 的 Palette 新增 `exam` 已有不动；新增 `seal: Color`（课成 / 通过印章色，默认取 ok）、`sealFail: Color`（未通过印章，默认取 bad）、`lip: Color`（立体底边，默认取 brandDark）；Tokens 新增 `sealStyle: SealStyle = SealStyle.JadeGold`（enum JadeGold / CarvedInk，放 tokens 包）。全部带默认值，服务端皮肤 SkinSpec 可按字段名覆盖（Skins.withColor 补这 3 个键）。
- 契约（本卡放开精确文件 core/model/src/commonMain/kotlin/com/echinese/core/model/config/AppConfig.kt，只改 skins / defaultSkin 两个默认值与注释）：skins = porcelain、celadon、indigo、paper、coral，defaultSkin = porcelain；dark 不在列表里，由深色模式开关切换。默认值变了，相关单测（如 DbSettingsRepositoryTest 期望 paper 的几条）按新默认改。DbSettingsRepository 的旧皮肤迁移（OLD_SKINS → MIGRATED_SKIN）改为 jade / sky / batik → porcelain；paper 用户保留 paper，不强迁。
- ① Skins.kt：新增 porcelain（景德青花：brand #2E5382、lip/brandDark #1F3B5F、brandSoft #EEF3F9、bg #F9F8F5、gold #D9922B、exam #1B2A41）、celadon（宋瓷霁青 #2C6975 / #1E4D57 / bg #F9FAF8 / exam #1A333B）、indigo（暮山紫靛 #52589C / #3B407A / bg #FAF9F7 / exam #24284A）、paper 保留并改 sealStyle = CarvedInk、exam #1E2F42、coral（活力珊瑚橘 #FF5733 / #D43818 / bg #FFFBF8 / exam #1E293B）、dark（深青花暗夜：bg #0F172A、brand #5C8BC2、exam #0B1120，ink 等文字色反转）。未给的色（card、ink、muted、line、soft 色）按各皮肤主色推一套，与主色同色相的低饱和中性色，写在注释里。Skins.default = porcelain；all 顺序 porcelain、celadon、indigo、paper、coral、dark。旧 id jade / sky / batik 映射到 porcelain（resolve 时），不再出现在列表。
- ② 所有皮肤 ok 一律绿色系（规范：绿 = 正确 / 完成），bad 红色系，gold 琥珀金；paper 皮肤 ok 现为墨绿可保留，但 bad 朱红只用于错误。
- ③ 暗色模式独立于亮色皮肤：设置里「深色模式」开关（设置页已有未接线项，见 sop/28 RB-4）这次接上：开 → dark，关 → 用户选的亮色皮肤；跟随系统为默认。
- ④ 截图：6 套皮肤各一张（组件画廊页或学习页 + 一道选择题），放 build/outputs/roborazzi/skin_<id>.png；单测：Skins.resolve 旧 id 映射、SkinSpec 覆盖新字段、每套皮肤 ok/bad/gold 的色相区间断言（绿 / 红 / 琥珀）。

## 允许修改的路径

- 允许：`core/designsystem/src/commonMain/kotlin/com/echinese/core/designsystem/**`
- 允许：`core/designsystem/src/commonTest/kotlin/com/echinese/core/designsystem/**`
- 允许：`core/designsystem/src/commonMain/kotlin/com/echinese/core/designsystem/tokens/**`
- 允许：`core/designsystem/src/commonTest/**`
- 允许：`core/designsystem/src/jvmTest/**`
- 允许：`feature/profile/src/commonMain/**`
- 允许：`feature/profile/src/commonTest/**`
- 允许：`feature/profile/src/jvmTest/**`
- 允许：`core/data/src/commonMain/kotlin/com/echinese/core/data/settings/**`
- 允许：`core/data/src/commonTest/**`
- 允许：`core/data/src/jvmTest/**`
- 允许：`core/model/src/commonMain/kotlin/com/echinese/core/model/config/AppConfig.kt`
- 允许：`shell/src/commonMain/kotlin/com/echinese/shell/App.kt`
- 允许：`shell/src/commonMain/kotlin/com/echinese/shell/AppGraph.kt`
- 禁止：`**/build.gradle.kts`、`settings.gradle.kts`、`gradle/**`、`build-logic/**`、`.ds/**`、其他模块
- 其余路径一律不动。

## 要求

1. ①–④

## 验收标准

- [ ] ./ci.sh 六项 0
- [ ] 截图 6 张
- [ ] 改动只在「允许修改的路径」内
- [ ] 不新增依赖

## 必须运行的检查

按顺序执行，记录真实退出码；跑不了就写明原因，不要跳过。

1. `./ci.sh rules` → 期望退出码 0
2. `./ci.sh build :core:designsystem` → 期望退出码 0
3. `./ci.sh test :core:designsystem` → 期望退出码 0
4. `./ci.sh lint :core:designsystem` → 期望退出码 0
5. `./ci.sh scope XLG-CS-1` → 期望退出码 0

## 交付物

- 改动文件清单（新增 / 修改 / 删除）
- 每条检查的命令与退出码
- 截图文件路径（UI 任务）
- 未完成项、阻塞原因、需要决策的点；所做的假设

## 额外说明

- 任务书有矛盾或需要越界修改时，停下来报告，不要自行扩大范围。
- 不要提交 git，不要修改其他任务的文件。
