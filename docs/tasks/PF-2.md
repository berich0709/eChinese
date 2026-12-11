# PF-2 第一次打开不用先下载：读安装包里的课程，后台更新；首次流程里提前加载

- 里程碑：M19
- 执行：DeepSeek
- 模块：`:core:data`
- 前置：PF-1

## 目标

12-10 产品负责人：「没有哪个 App 开始进入就是要下载的」。第一次打开 App（或清数据后）进学习页，课程直接从安装包读出，立即显示；网络只在后台检查新版本；用户在首次流程里选完级别 / 目的，后台就开始准备那门课。

## 背景与约束

- 开始前先读：`AGENTS.md`、`core/data/README.md`、样板代码（插件看 S-03，组件看 S-01，引擎看 S-02）。
- 颜色、圆角、字号只从 `LocalTokens` 取；界面文案只从 `LocalStrings` 取；不写任何硬编码颜色和中文/印尼文字符串。
- 不新增依赖；不修改任何构建脚本；不修改 `.ds/readonly.txt` 里登记的接口文件。
- 方案：docs/sop/24-拉取后端内容方案.md（必读第 2、3 节）。后端 ~/code/learn 只读、不改；本地演示内容与 MockContentApi 不改。所有课走同一条管道：选课（级别 × 目的 → courseId）→ 拉课程包 → 转成现有题型插件的步骤 → 现有课时播放器播放 → 上报。题型插件、判分规则、课时页面不重写。契约已由 Claude 加好（只读）：core/data api/Api.kt 的 LearnContentApi / LearnProgressApi；core/model learn/LearnBackend.kt（LearnCatalogCourse / LearnEvent / LearnEventType / LearnEventResult / LearnLessonProgress）；core/model config/AppConfig.kt 的 courseSlots 与 CourseSlots（key / parse）；Repositories.courseForLevel 已改为不退回别的目的；BuildConfig 新键 COURSE_SLOTS（local.properties，例：1/exam=cr_a,2/exam=cr_b）。后端接口细节以后端代码为准：~/code/learn/apps/api/openapi.json、packages/edu/model/src/document.ts（课程文档）、packages/edu/specs/src/specs/*.ts（组件 payload 与判分）、packages/modules/teaching/server/src/delivery/routes.ts、packages/modules/learning/contracts/src/learning.ts。真实数据样例（预发服务器 2026-12-09 拉取）：core/data/src/jvmTest/resources/learn/（catalog.json、pack-*-manifest/entry/knowledge.json，两门课，覆盖 text / image / entry-card / choice(single/multiple/binary) / match / order / cloze / input）。
- Claude 已做（只读）：tools/content/bundle.py（构建时把选课表里的课打进 androidApp/src/main/assets/learn-bundle/：catalog.json、<packId>@<contentVersion>/manifest.json、entry.json、knowledge.json、index.json；androidApp preBuild 自动执行）；契约 core/data api/Api.kt 的 fun interface LearnBundle { fun read(path): String? }。
- ① core/data learn：新增 BundledLearnContentApi（实现 LearnContentApi，读 LearnBundle；catalog / catalogCourse / manifest / entry / knowledge 从包里读；mediaUrl 照常拼服务器地址）。
- ② LearnCourseContent 取数顺序：内存 → content_blob 缓存 → 安装包 → 网络。有前三者之一就立即返回，同时在后台（appScope）问网络有没有新版本（catalog 的 contentHash 不同才下载新包），新包写进 content_blob，下次读取 / 观察者拿到新内容。安装包里的版本比缓存旧时用缓存。网络失败不影响已显示的内容。
- ③ 安装包读取要在 IO 线程，不阻塞主线程；首屏只读需要的那门课（不要一次解析全部课）。
- ④ 首次流程预热：shell 在学习目标（goal）的级别 / 目的确定或变化时，后台调用一次 courseForLevel + outline（不等结果、不阻塞导航），让走到学习页时内容已在内存。
- ⑤ androidApp：MainActivity 把 LearnBundle { path -> assets 读取（不存在返回 null）} 传进 AppGraph（新增参数，默认 null）；AppGraph 有 bundle 时给 LearnCourseContent。
- ⑦（sop/25 更新时机）后台检查新版本只在：冷启动；回到前台且距上次检查 ≥ 30 分钟；登录 / 切换账号后。新版本下载完**下一次进入页面**才显示，不在当前屏幕跳变；**正在上的课用旧版本学完**（课时会话持有自己那份 CourseLesson，不被替换），上报带旧 contentVersion。新包的结构版本不支持（manifest.contentSchemaVersion ≠ 1 或 schemaVersion ≠ 4）时继续用旧版本。下载的新包哈希 / 解析失败：丢弃，继续用当前版本。
- ⑥ 单测（jvmTest 用 resources/learn 下的真实样例当安装包）：无缓存 + 网络每个请求延迟 10 秒（虚拟时间）→ courseForLevel 与 outline 在 100ms 内从安装包返回；网络上有新版本 → 后台下载后下次读取是新版本；网络失败 → 仍返回安装包内容；EchinesePerf 日志里标出命中「bundle」。

## 允许修改的路径

- 允许：`core/data/src/commonMain/kotlin/com/echinese/core/data/**`
- 允许：`core/data/src/commonTest/kotlin/com/echinese/core/data/**`
- 允许：`core/data/src/commonMain/kotlin/com/echinese/core/data/learn/**`
- 允许：`core/data/src/commonMain/kotlin/com/echinese/core/data/content/**`
- 允许：`core/data/src/commonTest/**`
- 允许：`core/data/src/jvmTest/**`
- 允许：`shell/src/commonMain/kotlin/com/echinese/shell/**`
- 允许：`shell/src/commonTest/**`
- 允许：`androidApp/src/main/kotlin/**`
- 禁止：`**/build.gradle.kts`、`settings.gradle.kts`、`gradle/**`、`build-logic/**`、`.ds/**`、其他模块
- 其余路径一律不动。

## 要求

1. ①–⑥

## 验收标准

- [ ] ./ci.sh 六项 0
- [ ] ⑥ 单测全部通过
- [ ] 改动只在「允许修改的路径」内
- [ ] 不新增依赖

## 必须运行的检查

按顺序执行，记录真实退出码；跑不了就写明原因，不要跳过。

1. `./ci.sh rules` → 期望退出码 0
2. `./ci.sh build :core:data` → 期望退出码 0
3. `./ci.sh test :core:data` → 期望退出码 0
4. `./ci.sh lint :core:data` → 期望退出码 0
5. `./ci.sh scope PF-2` → 期望退出码 0

## 交付物

- 改动文件清单（新增 / 修改 / 删除）
- 每条检查的命令与退出码
- 截图文件路径（UI 任务）
- 未完成项、阻塞原因、需要决策的点；所做的假设

## 额外说明

- 任务书有矛盾或需要越界修改时，停下来报告，不要自行扩大范围。
- 不要提交 git，不要修改其他任务的文件。
