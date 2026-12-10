# PF-1 点「学习」白屏很久：页面先画本地框架，缓存先显示，网络只在后台校验

- 里程碑：M19
- 执行：DeepSeek
- 模块：`:feature:learn`
- 前置：CT-7

## 目标

12-10 产品负责人真机反馈：点学习页白屏很久才有画面。页面框架是本地的，必须立刻显示；有缓存时内容也立刻显示；网络只用来在后台更新。

## 背景与约束

- 开始前先读：`AGENTS.md`、`feature/learn/README.md`、样板代码（插件看 S-03，组件看 S-01，引擎看 S-02）。
- 颜色、圆角、字号只从 `LocalTokens` 取；界面文案只从 `LocalStrings` 取；不写任何硬编码颜色和中文/印尼文字符串。
- 不新增依赖；不修改任何构建脚本；不修改 `.ds/readonly.txt` 里登记的接口文件。
- 根因（Claude 已查实）：
- A. feature/learn study/StudyHomeScreen.kt:78 `!state.loaded -> Unit`：数据没齐时整屏什么都不画（同样写法：lessonpage/CourseLessonScreen.kt:62、catalog/UnitGuideScreen.kt:64）。
- B. study/StudyTab.kt:41 `remember(repos, clock) { StudyHomeModel(...) }` 在 Tab 内容里：每次切回学习 Tab 模型重建，state 回到初始 StudyHomeUiState()（loaded=false），又白屏一次。
- C. core/data content/ContentRepositories.kt:194/223 的 outline / lesson 缓存：冷启动读到 content_blob 后先带 knownVersion 调接口校验，**校验完才返回**——网络在显示路径上。
- D. core/data learn/LearnCourseContent.kt：所有方法共用一把 Mutex（access.withLock），网络请求（catalog、catalogCourse 哈希校验、manifest / entry 下载）在锁里做；其它页面触发的长任务（indexAllItems 转换全部课、进度同步）会让学习页排队。
- ① 学习页立刻有画面：!loaded 时画本地框架（顶部课程标题位 + 「今天这一课」卡片骨架 + 课程表 3 行骨架，骨架用 designsystem 现有颜色 token，不加动画或用 MotionLevel 分级）；CourseLessonScreen、UnitGuideScreen 同样处理。
- ② 学习 Tab 的模型提到 Tab 外（随 graph / 导航宿主存活，或用 rememberSaveable + 在模型里缓存上一次状态），切回学习 Tab 立刻显示上一次的内容，再静默刷新。
- ③ 缓存先显示：CachedCourseRepository 的 outline / lesson 有缓存（内存或 content_blob）时**立即返回缓存**，同时在后台协程（appScope）带 knownVersion 校验；版本变了更新缓存并让下次读取 / 观察者拿到新值。没有缓存时才等网络。保持现有「网络失败退回缓存」语义。
- ④ LearnCourseContent：网络请求移出全局锁（锁只保护内存表的读写）；catalogCourse 哈希校验在后台做、不阻塞已有缓存的读取；按课程分锁或用 single-flight（同一个 courseId 的并发加载合并成一次），不同课程、不同页面互不排队。
- ⑤ 调试包打一行耗时日志（Log 标签 EchinesePerf，release 不打）：学习页从进入到出现框架、到出现内容各多少毫秒；outline / lesson 取数是命中内存 / 命中本地缓存 / 走网络、各多少毫秒。
- ⑥ 单测：假远端每个请求延迟 10 秒（虚拟时间）+ 已有本地缓存 → StudyHomeModel 在 100ms（虚拟时间）内给出含课程的状态；无缓存时先给 loaded=false 的框架态；同一课程并发 5 次 outline 只发 1 次网络；切 Tab 重进时立即拿到上一次状态。截图：学习页骨架态一张。

## 允许修改的路径

- 允许：`feature/learn/src/commonMain/kotlin/com/echinese/feature/learn/**`
- 允许：`feature/learn/src/commonTest/kotlin/com/echinese/feature/learn/**`
- 允许：`feature/learn/src/jvmTest/kotlin/com/echinese/feature/learn/**`（截图测试，只能放 jvmTest）
- 允许：`feature/learn/screenshots/PF-1/**`（截图测试基准图）
- 允许：`feature/learn/src/commonMain/**`
- 允许：`feature/learn/src/commonTest/**`
- 允许：`feature/learn/src/jvmTest/**`
- 允许：`core/data/src/commonMain/kotlin/com/echinese/core/data/content/**`
- 允许：`core/data/src/commonMain/kotlin/com/echinese/core/data/learn/**`
- 允许：`core/data/src/commonTest/**`
- 允许：`core/data/src/jvmTest/**`
- 允许：`shell/src/commonMain/kotlin/com/echinese/shell/**`
- 允许：`shell/src/commonTest/**`
- 允许：`androidApp/src/main/**`
- 禁止：`**/build.gradle.kts`、`settings.gradle.kts`、`gradle/**`、`build-logic/**`、`.ds/**`、其他模块
- 其余路径一律不动。

## 要求

1. ①–⑥

## 验收标准

- [ ] ./ci.sh 六项 0
- [ ] 截图：学习页骨架态
- [ ] ⑥ 的单测全部通过
- [ ] 改动只在「允许修改的路径」内
- [ ] 不新增依赖

## 必须运行的检查

按顺序执行，记录真实退出码；跑不了就写明原因，不要跳过。

1. `./ci.sh rules` → 期望退出码 0
2. `./ci.sh build :feature:learn` → 期望退出码 0
3. `./ci.sh test :feature:learn` → 期望退出码 0
4. `./ci.sh lint :feature:learn` → 期望退出码 0
5. `./ci.sh shot :feature:learn PF-1` → 期望退出码 0，截图输出到 `build/shots/PF-1/`
6. `./ci.sh scope PF-1` → 期望退出码 0

## 交付物

- 改动文件清单（新增 / 修改 / 删除）
- 每条检查的命令与退出码
- 截图文件路径（UI 任务）
- 未完成项、阻塞原因、需要决策的点；所做的假设

## 额外说明

- 任务书有矛盾或需要越界修改时，停下来报告，不要自行扩大范围。
- 不要提交 git，不要修改其他任务的文件。
