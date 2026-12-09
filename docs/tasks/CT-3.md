# CT-3 后端内容管道：学习记录上报与课级进度

- 里程碑：M19
- 执行：DeepSeek
- 模块：`:core:data`
- 前置：CT-2

## 目标

登录账号学后端的课时，开始课、每题作答、完成课会上报到后端；换手机登录后课程表能显示哪些课学过。

## 背景与约束

- 开始前先读：`AGENTS.md`、`core/data/README.md`、样板代码（插件看 S-03，组件看 S-01，引擎看 S-02）。
- 颜色、圆角、字号只从 `LocalTokens` 取；界面文案只从 `LocalStrings` 取；不写任何硬编码颜色和中文/印尼文字符串。
- 不新增依赖；不修改任何构建脚本；不修改 `.ds/readonly.txt` 里登记的接口文件。
- 方案：docs/sop/24-拉取后端内容方案.md（必读第 2、3 节）。后端 ~/code/learn 只读、不改；本地演示内容与 MockContentApi 不改。所有课走同一条管道：选课（级别 × 目的 → courseId）→ 拉课程包 → 转成现有题型插件的步骤 → 现有课时播放器播放 → 上报。题型插件、判分规则、课时页面不重写。契约已由 Claude 加好（只读）：core/data api/Api.kt 的 LearnContentApi / LearnProgressApi；core/model learn/LearnBackend.kt（LearnCatalogCourse / LearnEvent / LearnEventType / LearnEventResult / LearnLessonProgress）；core/model config/AppConfig.kt 的 courseSlots 与 CourseSlots（key / parse）；Repositories.courseForLevel 已改为不退回别的目的；BuildConfig 新键 COURSE_SLOTS（local.properties，例：1/exam=cr_a,2/exam=cr_b）。后端接口细节以后端代码为准：~/code/learn/apps/api/openapi.json、packages/edu/model/src/document.ts（课程文档）、packages/edu/specs/src/specs/*.ts（组件 payload 与判分）、packages/modules/teaching/server/src/delivery/routes.ts、packages/modules/learning/contracts/src/learning.ts。真实数据样例（预发服务器 2026-12-09 拉取）：core/data/src/jvmTest/resources/learn/（catalog.json、pack-*-manifest/entry/knowledge.json，两门课，覆盖 text / image / entry-card / choice(single/multiple/binary) / match / order / cloze / input）。
- ① HTTP：core/data/net 新增 LearnProgressApi 实现：会话 Cookie 与 Origin 的带法完全照 HttpAuthApi（从当前会话取 Cookie；没有登录时抛异常）；409 / 422 解析 problem+json 的 errors[].eventId 放进 rejected；401、网络错误抛异常
- ② 事件来源：AttemptRecorder 收到的引擎事件里，只处理后端课程（courseId 来自选课表 / LearnCourseContent 的索引，id 以 cr_ 开头）。课开始 → lesson_started；每题判分（Q-… 题，后端 q_ id）→ activity_answered（outcome：满分 correct、0 分 incorrect、其余 partial）；课完成 → lesson_completed。讲解卡、字词卡不上报。contentVersion 用这节课所用课程包的版本（semver 原文）；occurredAt 用 UTC ISO（带 Z）；eventId 用随机 UUID
- ③ 队列：事件先落本地（新表或现有 attempt 表的 synced 机制，按 LocalOwner 隔离；游客不入队）。上传时机：登录后、App 回到前台、每节课结束；一批 ≤ 100；accepted + duplicates 删除；rejected 丢弃；异常保留下次重试；队列上限 2000 条，超出丢最旧
- ④ 进度：登录后（及切换账号后）对选课表里的每门课调 progress(courseId)，把 completedAt 合并进本地课程进度（只补「已完成」，不覆盖本地更新的记录），课程表显示正确
- ⑤ 单测：MockEngine 回放 200 / 409 / 422 / 401；事件映射（三类事件、只报后端课、游客不报）；队列重试与丢弃；进度合并

## 允许修改的路径

- 允许：`core/data/src/commonMain/kotlin/com/echinese/core/data/**`
- 允许：`core/data/src/commonTest/kotlin/com/echinese/core/data/**`
- 允许：`core/data/src/commonMain/kotlin/com/echinese/core/data/learn/**`
- 允许：`core/data/src/commonMain/kotlin/com/echinese/core/data/net/**`
- 允许：`core/data/src/commonMain/kotlin/com/echinese/core/data/study/**`
- 允许：`core/data/src/commonMain/sqldelight/**`
- 允许：`core/data/src/commonTest/**`
- 允许：`core/data/src/jvmTest/**`
- 允许：`shell/src/commonMain/kotlin/com/echinese/shell/**`
- 允许：`shell/src/commonTest/**`
- 禁止：`**/build.gradle.kts`、`settings.gradle.kts`、`gradle/**`、`build-logic/**`、`.ds/**`、其他模块
- 其余路径一律不动。

## 要求

1. ①–⑤

## 验收标准

- [ ] ./ci.sh 六项 0
- [ ] 改动只在「允许修改的路径」内
- [ ] 不新增依赖

## 必须运行的检查

按顺序执行，记录真实退出码；跑不了就写明原因，不要跳过。

1. `./ci.sh rules` → 期望退出码 0
2. `./ci.sh build :core:data` → 期望退出码 0
3. `./ci.sh test :core:data` → 期望退出码 0
4. `./ci.sh lint :core:data` → 期望退出码 0
5. `./ci.sh scope CT-3` → 期望退出码 0

## 交付物

- 改动文件清单（新增 / 修改 / 删除）
- 每条检查的命令与退出码
- 截图文件路径（UI 任务）
- 未完成项、阻塞原因、需要决策的点；所做的假设

## 额外说明

- 任务书有矛盾或需要越界修改时，停下来报告，不要自行扩大范围。
- 不要提交 git，不要修改其他任务的文件。
