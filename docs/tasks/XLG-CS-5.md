# XLG-CS-5 生词卡与词条页对齐网页 TermStudyCard + StrokeBox

- 里程碑：M23
- 执行：DeepSeek
- 模块：`:interactions:cards`
- 前置：XLG-CS-4

## 目标

规范第 4 节：生词卡四块结构（head：左侧米字格字框 + 右侧大拼音与发音钮、词性全称；sense：释义 + 4:3 配图（有才显示）；examples：「例句」+ 首条例句原文 / 译文 + 独立发音钮；展开更多：其余例句、量词搭配、其他读音义项）。课内生词卡与词条页（PointRoute）都用它。

## 背景与约束

- 开始前先读：`AGENTS.md`、`interactions/cards/README.md`、样板代码（插件看 S-03，组件看 S-01，引擎看 S-02）。
- 颜色、圆角、字号只从 `LocalTokens` 取；界面文案只从 `LocalStrings` 取；不写任何硬编码颜色和中文/印尼文字符串。
- 不新增依赖；不修改任何构建脚本；不修改 `.ds/readonly.txt` 里登记的接口文件。
- 规范：后端 C 端设计红线 `docs/frontend/c-side-design-spec.md`（~/code/learn，origin/main 8a487ad5，用 `git -C ~/code/learn show origin/main:docs/frontend/c-side-design-spec.md` 读），适用范围写明包括原生 App（eChinese）；产品负责人 12-19 定：App 与后端统一。交互语法以网页组件为唯一真源（packages/edu/components/src/views/*.tsx、packages/edu/subjects/zh/web/src/term/*.tsx），只升视觉、不另造交互。冲突时以本规范为准，覆盖 sop/19 的「朱红印章 / 金色下一步」等旧约定。学习者可见文字不得出现工程词、组件名、版本号（规范第 3 节）；文案三语，印尼语 +40% 不截断。
- 网页真源：packages/edu/subjects/zh/web/src/term/term-card-study.tsx、stroke-box.tsx、fields.tsx（git -C ~/code/learn show origin/main:<路径>）。手机端：interactions/cards/.../wordcard/、compositecard/；词条页 feature/practice/.../points/PointEntry.kt。
- ① StrokeBox：≤2 字 64dp、>2 字 28dp 每字一格；外框实线 + 横竖与两条对角共 4 条虚线；只画字，不顶拼音。笔顺动画不做（规范：法务过审后启用）。
- ② 词性显示全称（代词、名词…，三语），不要 noun 这样的缩写。
- ③ 数据：后端字词快照（LearnKnowledge）有的字段都显示；没有的块不占位。
- ③b（XLG-CS-4 评审转来）interactions/cards 的 SentenceCard 句子拼音与课文拼音按规范第 4 节：全小写、字号为汉字 0.55 倍、默认 muted；与 engine/step 的 HanziTextRow 保持一致。
- ④ 截图：课内生词卡（单字、双字、三字以上）三张，词条页一张，句子卡一张。
- ⓪（第 1 轮阻塞的处理，以 ⓪ 为准，覆盖上面与它冲突的条目）本卡缩小范围：只做课内生词卡与句子卡（interactions:cards），词条页（PointRoute）和后端字词的完整字段（配图、量词、搭配、多读音多义项）移到后续卡 XLG-CS-7（Claude 先设计契约）。本卡做：A. StrokeBox（① 原样）放在 interactions/cards/common 下，不放 designsystem；B. 生词卡改成四块结构，只用现有 Word 字段：head（StrokeBox + 右侧大拼音与发音钮、词性全称）→ sense（释义）→ examples（「例句」+ 第一条例句原文 / 译文 + 独立发音钮）→「展开更多」只在例句多于一条时出现，展开显示其余例句；配图、量词、搭配这次不显示、不占位；C. 词性全称：partOfSpeech 是已知英文代码（noun、verb、pronoun、adjective、adverb、measure、numeral、particle、preposition、conjunction、interjection、phrase 等）时按本模块文案表映射成三语全称；不是已知代码（旧数据已是本地化文本）时原样显示；D. ③b 句子卡拼音；E. 文案键放 interactions/cards 现有文案表（WordCardStrings 等），三语齐全。检查只跑 :interactions:cards 的六项（加全量 ./ci.sh test）；截图 4 张：生词卡单字、双字、三字以上各一张、句子卡一张。

## 允许修改的路径

- 允许：`interactions/cards/src/commonMain/kotlin/com/echinese/interactions/cards/**`
- 允许：`interactions/cards/src/commonTest/kotlin/com/echinese/interactions/cards/**`
- 允许：`interactions/cards/src/jvmTest/kotlin/com/echinese/interactions/cards/**`（截图测试，只能放 jvmTest）
- 允许：`interactions/cards/screenshots/XLG-CS-5/**`（截图测试基准图）
- 允许：`interactions/cards/src/commonMain/**`
- 允许：`interactions/cards/src/commonTest/**`
- 允许：`interactions/cards/src/jvmTest/**`
- 禁止：`**/build.gradle.kts`、`settings.gradle.kts`、`gradle/**`、`build-logic/**`、`.ds/**`、其他模块
- 其余路径一律不动。

## 要求

1. ①–④

## 验收标准

- [ ] ./ci.sh 六项 0（:interactions:cards；test 跑全量）
- [ ] 截图 4 张
- [ ] 改动只在「允许修改的路径」内
- [ ] 不新增依赖

## 必须运行的检查

按顺序执行，记录真实退出码；跑不了就写明原因，不要跳过。

1. `./ci.sh rules` → 期望退出码 0
2. `./ci.sh build :interactions:cards` → 期望退出码 0
3. `./ci.sh test :interactions:cards` → 期望退出码 0
4. `./ci.sh lint :interactions:cards` → 期望退出码 0
5. `./ci.sh shot :interactions:cards XLG-CS-5` → 期望退出码 0，截图输出到 `build/shots/XLG-CS-5/`
6. `./ci.sh scope XLG-CS-5` → 期望退出码 0

## 交付物

- 改动文件清单（新增 / 修改 / 删除）
- 每条检查的命令与退出码
- 截图文件路径（UI 任务）
- 未完成项、阻塞原因、需要决策的点；所做的假设

## 额外说明

- 任务书有矛盾或需要越界修改时，停下来报告，不要自行扩大范围。
- 不要提交 git，不要修改其他任务的文件。
