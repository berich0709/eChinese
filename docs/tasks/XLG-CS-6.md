# XLG-CS-6 学习页改版（标杆屏）：学习目的路线 + 一门课的路线图 + 当前课气泡

- 里程碑：M23
- 执行：DeepSeek
- 模块：`:feature:learn`
- 前置：XLG-CS-2

## 目标

学习页从一张列表改成一门课的路线图。按后端规范第 2 节「先定调后铺量」，本卡只做学习页这一屏作为标杆，经产品确认后再铺其它页面。不做游戏化（无星星、积分、目标环）。

## 背景与约束

- 开始前先读：`AGENTS.md`、`feature/learn/README.md`、样板代码（插件看 S-03，组件看 S-01，引擎看 S-02）。
- 颜色、圆角、字号只从 `LocalTokens` 取；界面文案只从 `LocalStrings` 取；不写任何硬编码颜色和中文/印尼文字符串。
- 不新增依赖；不修改任何构建脚本；不修改 `.ds/readonly.txt` 里登记的接口文件。
- 规范：后端 C 端设计红线 `docs/frontend/c-side-design-spec.md`（~/code/learn，origin/main 8a487ad5，用 `git -C ~/code/learn show origin/main:docs/frontend/c-side-design-spec.md` 读），适用范围写明包括原生 App（eChinese）；产品负责人 12-19 定：App 与后端统一。交互语法以网页组件为唯一真源（packages/edu/components/src/views/*.tsx、packages/edu/subjects/zh/web/src/term/*.tsx），只升视觉、不另造交互。冲突时以本规范为准，覆盖 sop/19 的「朱红印章 / 金色下一步」等旧约定。学习者可见文字不得出现工程词、组件名、版本号（规范第 3 节）；文案三语，印尼语 +40% 不截断。
- 设计草图：~/Desktop/学习页改版草图.html（Claude 12-18 按后端数据重画，四个画面 + 每个元素的数据出处表）。后端只有「一门课」的结构（outline：单元 → 课时；课时 goals、entries、sections；进度 startedAt / completedAt），没有学习路径、课程系列、单元测验、课程封面、课时得分。
- ① 结构：顶部「课程名 ▾」+ 连续天数（现有）；按单元分段，每单元一条横幅（单元标题、课数、本单元生词数 = 各课 entries 合计），横幅色按单元序号轮换书封四色（tokens 的 cover*）；单元下是之字形路线，一课一个圆钮（带立体底边 lip，规范第 2 节 3px）。课时直接挂在课程下（没有单元）时不画横幅，路线照常。
- ② 圆钮：显示本课第一个生词的字（宋体）；没有生词取课名第一个字。状态色按语义：学完 = ok 绿 + 下方「M 月 d 日学完」；当前 = gold 琥珀金（不是红色）；没学 = 灰（lock）。
- ③ 当前课气泡（多邻国式，自动展开在当前钮下方）：第几课、学到哪个环节（本机断点，sections 标题）、学习目标（goals，最多 2 条）、生词（entries 前 4 个 + 「+N」）、主按钮「继续上课 / 开始上课」。断点 stepIndex = 0 时按「开始上课」（并修 FX-8 评审 C1：课时详情页 stepIndex = 0 不显示「从第 1 题继续」）。
- ④ 整门课学完：顶部一张总结卡：课成绿方章（XLG-CS-2 的 Seal）+ 学完日期 + 单元数 / 课数 / 生词数 + 「学完你能」（课程 goals）+ 推荐下一门（用现有 courseForLevel(level + 1, 目的)，没有就不显示）+「换一门课 · 课程目录」。
- ⑤ 删掉「单元测验未开放」（后端没有单元测验）。「问老师」模块保留在最后。
- ⑤b（12-19 产品负责人：「还是没有路线之类的，以及开始前也没有人群选择」）学习目的路线放在学习页最上面：一行「学习目的标签 ▾」（考级 / 留学、职场、日常生活，取 Goal.purposes 主目的），点开就是现有的学习目的面板（feature/account 的 PurposeEntry / PurposeScreen，复用，不另做），保存后学习页按新目的换课。下面一条横向路线：该目的下的全部课程按级别排开（repos.courses.courses() 过滤 track = 主目的或通用、按 level 排序；课程来源是选课表 AppConfig.courseSlots），每门一个小节点「HSK 1」「HSK 2」…：学完的绿、当前的琥珀金、没开始的灰，点节点切换当前课程（写 Goal / settings.currentCourseId，沿用课程目录切课的逻辑）。
- ⑤c 主目的下没有任何课程时：见 ⓪E（以 ⓪E 为准）。三语文案。
- ⑤d 首次启动的人群选择（欢迎 → 登录 → 学习目的 → 定级）已有，本卡不改流程；只确认学习页显示的目的与 Goal 一致。
- ⑥ 背景：一张很淡的水墨山矢量（单个 ImageVector，透明度 ≤ 0.1，随皮肤主色），不加动画。长课程用 LazyColumn，低端机流畅。
- ⓪（第 1 轮阻塞的处理，Claude 已改契约并提交）A. core:model Course.kt：CourseOutline.goals、LessonOutline.goals（List<LocalizedText>，默认空）。在 core/data/.../learn/LearnCourseConversion.kt 的 toCourseOutline / toOutline 里按后端顺序填充（CourseDocument.goals、LessonDocument.goals 的 text），LEARN_CONVERSION_REV 加 1。B. 生词用 LessonOutline.newPointIds（就是后端 entries 投影，去重可接受），文字经 repos.syllabus.pointsByIds 取（FX-8 已支持后端字词）。单元生词数 = 各课 newPointIds 去重合计。C. 学习目的面板：契约新增 Route.PurposeRoute（data object）。在 feature:profile 注册一个 ScreenEntry（sheet = true）显示现有的 MePurposeSheet 问卷（不另画），保存写回 Goal.purposes 后 nav.back()；我的页的「学习目的」行也改为 nav.go(Route.PurposeRoute)，删掉原来页内弹出的那份。shell/Plugins.kt 加一行注册。学习页的目的标签与「换学习目的」都 nav.go(Route.PurposeRoute)。D. 点路线节点切课：写 settings.currentCourseId。学习页取当前课程：currentCourseId 有值且该课 track 等于主目的或为空 → 用它；否则 courseForLevel(goal.level, 主目的)。换目的后旧 currentCourseId 不属于新路线时自然被忽略，不需要清。E. 主目的没有课程时（⑤c 改）：不改 Goal；路线行改显示考级路线并在上方一行提示「职场课程正在准备，先学考级课程」（目的名按实际），只给一个按钮「换学习目的」。课程内容按考级课显示。」
- ⑦ 截图：正在学、单元学完、整门学完三张（porcelain 皮肤）+ paper 皮肤正在学一张 + 职场目的无课程一张；单测覆盖：钮上的字取法、单元生词合计、断点 0 的按钮文案、按目的取路线课程与排序。

## 允许修改的路径

- 允许：`feature/learn/src/commonMain/kotlin/com/echinese/feature/learn/**`
- 允许：`feature/learn/src/commonTest/kotlin/com/echinese/feature/learn/**`
- 允许：`feature/learn/src/jvmTest/kotlin/com/echinese/feature/learn/**`（截图测试，只能放 jvmTest）
- 允许：`feature/learn/screenshots/XLG-CS-6/**`（截图测试基准图）
- 允许：`feature/learn/src/commonMain/**`
- 允许：`feature/learn/src/commonTest/**`
- 允许：`feature/learn/src/jvmTest/**`
- 允许：`feature/profile/src/commonMain/**`
- 允许：`feature/profile/src/commonTest/**`
- 允许：`feature/profile/src/jvmTest/**`
- 允许：`core/data/src/commonMain/kotlin/com/echinese/core/data/learn/**`
- 允许：`core/data/src/commonTest/**`
- 允许：`core/data/src/jvmTest/**`
- 允许：`shell/src/commonMain/kotlin/com/echinese/shell/Plugins.kt`
- 允许：`shell/src/jvmTest/**`
- 允许：`core/designsystem/src/commonMain/kotlin/com/echinese/core/designsystem/icons/**`
- 禁止：`**/build.gradle.kts`、`settings.gradle.kts`、`gradle/**`、`build-logic/**`、`.ds/**`、其他模块
- 其余路径一律不动。

## 要求

1. ①–⑦

## 验收标准

- [ ] ./ci.sh 六项 0（test 必须跑全量 ./ci.sh test，不只 :feature:learn）
- [ ] 截图 5 张
- [ ] 改动只在「允许修改的路径」内
- [ ] 不新增依赖

## 必须运行的检查

按顺序执行，记录真实退出码；跑不了就写明原因，不要跳过。

1. `./ci.sh rules` → 期望退出码 0
2. `./ci.sh build :feature:learn` → 期望退出码 0
3. `./ci.sh test :feature:learn` → 期望退出码 0
4. `./ci.sh lint :feature:learn` → 期望退出码 0
5. `./ci.sh shot :feature:learn XLG-CS-6` → 期望退出码 0，截图输出到 `build/shots/XLG-CS-6/`
6. `./ci.sh scope XLG-CS-6` → 期望退出码 0

## 交付物

- 改动文件清单（新增 / 修改 / 删除）
- 每条检查的命令与退出码
- 截图文件路径（UI 任务）
- 未完成项、阻塞原因、需要决策的点；所做的假设

## 额外说明

- 任务书有矛盾或需要越界修改时，停下来报告，不要自行扩大范围。
- 不要提交 git，不要修改其他任务的文件。
