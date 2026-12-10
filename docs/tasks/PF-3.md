# PF-3 课程加载动画：毛笔按笔顺写「学」字（纸墨风格，按动效分级）

- 里程碑：M19
- 执行：DeepSeek
- 模块：`:core:designsystem`
- 前置：PF-1

## 目标

12-10 产品负责人：「课程可以设计个加载动画之类的吧」「可以加一下」。课程真要等（第一次下载新课、网络慢）时，骨架中间用墨色按笔顺写出「学」字，并配一句提示；快的时候（150ms 内）什么都不出，直接淡入内容。

## 背景与约束

- 开始前先读：`AGENTS.md`、`core/designsystem/README.md`、样板代码（插件看 S-03，组件看 S-01，引擎看 S-02）。
- 颜色、圆角、字号只从 `LocalTokens` 取；界面文案只从 `LocalStrings` 取；不写任何硬编码颜色和中文/印尼文字符串。
- 不新增依赖；不修改任何构建脚本；不修改 `.ds/readonly.txt` 里登记的接口文件。
- 设计依据：design/动效规格-v2.md O2「加载 → 内容：保留上一屏或静态骨架（不做闪光扫动），内容 alpha 180」；docs/体感规范.md 低端机约束；动效只能走 MotionSpec.of(LocalMotion.current) 与 MotionLevel，不写 infiniteTransition。
- 现有可复用：core/designsystem components/basic/Skeleton.kt 的 SkeletonBlock（静态骨架）；feature/learn lesson/LessonLoading.kt 的 LessonLoadingReveal（150ms 内不出骨架、到达后淡入）。
- ① 新组件 core/designsystem components/hanzi/InkWriting.kt：`@Composable fun InkWritingLoader(modifier, caption: String?)`。72dp 见方的田字格（线用 colors.line，虚线中线），墨色（colors.ink）按笔顺逐笔描出「学」：每笔沿 median 从起点画到终点（Path + PathMeasure 截取长度，笔宽 7dp、圆头圆角），一笔 140ms、笔间停 40ms，写完整字停 400ms 后淡出重写；**最多写 3 遍**，之后停在写好的字上。用 LaunchedEffect + Animatable 驱动有限次数，不用 infiniteTransition。
- ② 「学」的笔顺数据（Claude 提供，0–100 坐标，按书写顺序；放在组件同文件的 private 常量里）：1 点 [[30,12],[36,22]]；2 点 [[47,9],[51,19]]；3 撇 [[70,6],[61,20]]；4 点 [[18,30],[22,41]]；5 横钩 [[22,32],[80,32],[75,42]]；6 横撇 [[33,48],[64,48],[51,60]]；7 弯钩 [[51,60],[53,90],[45,88]]；8 横 [[15,72],[85,72]]。
- ③ 动效分级：Full 按①；Reduced 整字直接淡入（110ms）不逐笔；Off 直接显示完整字。
- ④ 文案（DesignStrings，三语）：ds.loading.preparing「正在准备课程…」/ Menyiapkan kursus… / Preparing your course…；ds.loading.slow「网络较慢，请稍候」/ Jaringan lambat, mohon tunggu / Slow network, please wait。caption 由调用方决定；组件内部：显示超过 3 秒后在 caption 下方加 ds.loading.slow。
- ⑤ 接入：学习页（StudyHomeScreen）、课程页（CourseLessonScreen）、单元页（UnitGuideScreen）、课时加载（LessonLoadingReveal 的 skeleton 区域）。规则：数据没到时先显示 PF-1 的静态骨架；**等待超过 400ms 仍没到**才在骨架中央叠加 InkWritingLoader（caption = ds.loading.preparing）；内容到达后骨架与写字一起淡出、内容淡入（contentFadeMillis）。超时与失败仍用现有错误态（学习页 CourseLoadFailed）。
- ⑥ 截图测试（jvmTest）：写字进行中第 4 笔、写完整字、Reduced 静态、学习页骨架 + 写字叠加 共 4 张；单测：最多 3 遍后停止（虚拟时间）、400ms 内到达不显示写字、Off 档直接终态。

## 允许修改的路径

- 允许：`core/designsystem/src/commonMain/kotlin/com/echinese/core/designsystem/**`
- 允许：`core/designsystem/src/commonTest/kotlin/com/echinese/core/designsystem/**`
- 允许：`core/designsystem/src/jvmTest/kotlin/com/echinese/core/designsystem/**`（截图测试，只能放 jvmTest）
- 允许：`core/designsystem/screenshots/PF-3/**`（截图测试基准图）
- 允许：`core/designsystem/src/commonMain/kotlin/com/echinese/core/designsystem/components/hanzi/**`
- 允许：`core/designsystem/src/commonMain/kotlin/com/echinese/core/designsystem/i18n/DesignStrings.kt`
- 允许：`core/designsystem/src/commonTest/**`
- 允许：`core/designsystem/src/jvmTest/**`
- 允许：`feature/learn/src/commonMain/**`
- 允许：`feature/learn/src/commonTest/**`
- 允许：`feature/learn/src/jvmTest/**`
- 禁止：`**/build.gradle.kts`、`settings.gradle.kts`、`gradle/**`、`build-logic/**`、`.ds/**`、其他模块
- 其余路径一律不动。

## 要求

1. ①–⑥

## 验收标准

- [ ] ./ci.sh 六项 0
- [ ] 截图 4 张
- [ ] 改动只在「允许修改的路径」内
- [ ] 不新增依赖

## 必须运行的检查

按顺序执行，记录真实退出码；跑不了就写明原因，不要跳过。

1. `./ci.sh rules` → 期望退出码 0
2. `./ci.sh build :core:designsystem` → 期望退出码 0
3. `./ci.sh test :core:designsystem` → 期望退出码 0
4. `./ci.sh lint :core:designsystem` → 期望退出码 0
5. `./ci.sh shot :core:designsystem PF-3` → 期望退出码 0，截图输出到 `build/shots/PF-3/`
6. `./ci.sh scope PF-3` → 期望退出码 0

## 交付物

- 改动文件清单（新增 / 修改 / 删除）
- 每条检查的命令与退出码
- 截图文件路径（UI 任务）
- 未完成项、阻塞原因、需要决策的点；所做的假设

## 额外说明

- 任务书有矛盾或需要越界修改时，停下来报告，不要自行扩大范围。
- 不要提交 git，不要修改其他任务的文件。
