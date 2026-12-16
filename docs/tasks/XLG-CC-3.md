# XLG-CC-3 组合讲解卡：一张 Card 一屏显示全部组件

- 里程碑：M22
- 执行：DeepSeek
- 模块：`:interactions:cards`
- 前置：XLG-CC-2

## 目标

现在一张讲解卡被拆成一个组件一步（LearnCourseConversion.kt:124-149）。改为一张卡一步，一屏按顺序显示全部组件 + 一个继续，与后端网页一致（item-view.tsx:364-390）。

## 背景与约束

- 开始前先读：`AGENTS.md`、`interactions/cards/README.md`、样板代码（插件看 S-03，组件看 S-01，引擎看 S-02）。
- 颜色、圆角、字号只从 `LocalTokens` 取；界面文案只从 `LocalStrings` 取；不写任何硬编码颜色和中文/印尼文字符串。
- 不新增依赖；不修改任何构建脚本；不修改 `.ds/readonly.txt` 里登记的接口文件。
- 方案：docs/sop/29-组件对齐改造计划.md（必读第 2、3 节）。后端以 ~/code/learn 的 origin/main 为准（本地 main 旧，不要 checkout / pull，用 `git -C ~/code/learn show origin/main:<路径>` 读）：packages/edu/model/src/document.ts（Card :290、Group :302、Question :269、ContentItem :161-186）、packages/edu/specs/src/specs/*.ts（各组件 payload / response / 判分 / scoringPoints 与单测样例）、packages/modules/teaching/web/src/item-view.tsx 与 LessonPlayer.tsx（网页课程播放器）、packages/modules/exam/web/src/ui/ExamQuestionScreen.tsx（考试一屏一题、shared 只显示一次）。关键事实：match 已改成 candidates + rows（提交 150154bf），cloze 加了 bank / mode=bank / example（72b4a4cc），**组件 version 仍是 1，只能按字段识别新旧格式**。客户端转换在 core/data/src/commonMain/kotlin/com/echinese/core/data/learn/（LearnCourseConversion.kt、Learn*Adapter.kt），题型插件在 interactions/objective、interactions/cards，逐计分点上报见 CT-9。测试数据：从后端 specs 的 *.test.ts 样例构造 JSON 夹具放 core/data/src/jvmTest/resources/learn-v5/（不联网）。
- ① 新插件 interactions/cards/compositecard/（type = composite_card，answerable = false）：payload `{blocks: [{kind: text|image|audio|video|entry, data: …}]}`，按顺序纵向显示：text 用讲解文字样式，image / audio 复用 engine:step 现有题干块，video 用 designsystem 的 VideoPlayer，entry 复用字词卡的展示（字词卡插件的展示部分抽成可复用组件放 interactions/cards 内，插件之间不互相引用：放在 cards 模块的公共包里）。shell/Plugins.kt 注册一行。
- ② 转换：cardItems 一张 Card 产出一个 composite_card 步骤（id = cd_…）；只含一个组件的卡也走 composite_card。媒体预取（LearnMediaUrls）照常能取到卡里的图片 / 音频 / 视频。
- ②b（评审补充）feature:learn 的 LessonWords.kt 只从 word_card 步骤取「本课学到的词」：改为同时读取 composite_card 里的 entry 块（字词卡），完成页的本课生词不丢。补单测。
- ③ 截图：文字 + 字词卡 + 图片混排一张、含视频一张；单测：后端样例转换后步数 = 卡数 + 题数。

## 允许修改的路径

- 允许：`interactions/cards/src/commonMain/kotlin/com/echinese/interactions/cards/**`
- 允许：`interactions/cards/src/commonTest/kotlin/com/echinese/interactions/cards/**`
- 允许：`interactions/cards/src/jvmTest/kotlin/com/echinese/interactions/cards/**`（截图测试，只能放 jvmTest）
- 允许：`interactions/cards/screenshots/XLG-CC-3/**`（截图测试基准图）
- 允许：`interactions/cards/src/commonMain/**`
- 允许：`interactions/cards/src/commonTest/**`
- 允许：`interactions/cards/src/jvmTest/**`
- 允许：`core/data/src/commonMain/kotlin/com/echinese/core/data/learn/**`
- 允许：`core/data/src/commonTest/**`
- 允许：`core/data/src/jvmTest/**`
- 允许：`shell/src/commonMain/kotlin/com/echinese/shell/Plugins.kt`
- 允许：`shell/src/commonTest/**`
- 允许：`feature/learn/src/commonMain/kotlin/com/echinese/feature/learn/lesson/LessonWords.kt`
- 允许：`feature/learn/src/commonTest/**`
- 禁止：`**/build.gradle.kts`、`settings.gradle.kts`、`gradle/**`、`build-logic/**`、`.ds/**`、其他模块
- 其余路径一律不动。

## 要求

1. ①–③

## 验收标准

- [ ] ./ci.sh 六项 0
- [ ] 截图 2 张
- [ ] 改动只在「允许修改的路径」内
- [ ] 不新增依赖

## 必须运行的检查

按顺序执行，记录真实退出码；跑不了就写明原因，不要跳过。

1. `./ci.sh rules` → 期望退出码 0
2. `./ci.sh build :interactions:cards` → 期望退出码 0
3. `./ci.sh test :interactions:cards` → 期望退出码 0
4. `./ci.sh lint :interactions:cards` → 期望退出码 0
5. `./ci.sh shot :interactions:cards XLG-CC-3` → 期望退出码 0，截图输出到 `build/shots/XLG-CC-3/`
6. `./ci.sh scope XLG-CC-3` → 期望退出码 0

## 交付物

- 改动文件清单（新增 / 修改 / 删除）
- 每条检查的命令与退出码
- 截图文件路径（UI 任务）
- 未完成项、阻塞原因、需要决策的点；所做的假设

## 额外说明

- 任务书有矛盾或需要越界修改时，停下来报告，不要自行扩大范围。
- 不要提交 git，不要修改其他任务的文件。
