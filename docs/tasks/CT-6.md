# CT-6 修复真机「需要更新 App」：步骤的 version 误用了课程包版本

- 里程碑：M19
- 执行：DeepSeek
- 模块：`:core:data`
- 前置：CT-5

## 目标

真机连本机后端：课程拉到了、能进课，但每一步都显示「需要更新 App / 这种题型需要新版本 App」。原因是转换时把课程包 contentVersion（0.1.0 → 1_000_000）写进了 Item.version，而 Step.version 是题型 payload 版本、插件只支持 1，StepCatalog 判定 unsupported。

## 背景与约束

- 开始前先读：`AGENTS.md`、`core/data/README.md`、样板代码（插件看 S-03，组件看 S-01，引擎看 S-02）。
- 颜色、圆角、字号只从 `LocalTokens` 取；界面文案只从 `LocalStrings` 取；不写任何硬编码颜色和中文/印尼文字符串。
- 不新增依赖；不修改任何构建脚本；不修改 `.ds/readonly.txt` 里登记的接口文件。
- 方案：docs/sop/24-拉取后端内容方案.md（必读第 2、3 节）。后端 ~/code/learn 只读、不改；本地演示内容与 MockContentApi 不改。所有课走同一条管道：选课（级别 × 目的 → courseId）→ 拉课程包 → 转成现有题型插件的步骤 → 现有课时播放器播放 → 上报。题型插件、判分规则、课时页面不重写。契约已由 Claude 加好（只读）：core/data api/Api.kt 的 LearnContentApi / LearnProgressApi；core/model learn/LearnBackend.kt（LearnCatalogCourse / LearnEvent / LearnEventType / LearnEventResult / LearnLessonProgress）；core/model config/AppConfig.kt 的 courseSlots 与 CourseSlots（key / parse）；Repositories.courseForLevel 已改为不退回别的目的；BuildConfig 新键 COURSE_SLOTS（local.properties，例：1/exam=cr_a,2/exam=cr_b）。后端接口细节以后端代码为准：~/code/learn/apps/api/openapi.json、packages/edu/model/src/document.ts（课程文档）、packages/edu/specs/src/specs/*.ts（组件 payload 与判分）、packages/modules/teaching/server/src/delivery/routes.ts、packages/modules/learning/contracts/src/learning.ts。真实数据样例（预发服务器 2026-12-09 拉取）：core/data/src/jvmTest/resources/learn/（catalog.json、pack-*-manifest/entry/knowledge.json，两门课，覆盖 text / image / entry-card / choice(single/multiple/binary) / match / order / cloze / input）。
- 根因证据：engine/step api/StepCatalog.kt:42 `candidate.version > plugin.version -> reasons += ...`；core/data learn/LearnComponentAdapter.kt:40 注释与构造 Item 的 version 参数被赋成课程包版本（LearnCourseContent 的 versionInt）。
- ① `LearnAdapterContext.version` 与所有构造 Item 的地方改用后端组件的 `ComponentInstance.version`（当前都是 1）；注释改成「组件 payload 版本」，不再写「课程包内容版本」。`LearnComponentAdapters.find(type, version)` 也用组件版本。
- ② CourseOutline / CourseLesson 的 version 保持用课程包 contentVersion（semver → Int）不变；CT-3 上报事件用的 contentVersion 必须是 semver 原文，不能被这次改动影响（跑一遍 CT-3 的既有单测确认）。
- ③ 单测：用 core/data/src/jvmTest/resources/learn 的真实样例转换后断言——每个 Item.version 等于该组件在后端文档里的 version（且 1..各插件支持的 maxVersion），不是 1000000；所有步骤的 type 都能被现有插件注册表（shell Plugins.kt 的 StepPlugin 集合）识别。
- ④ 六项门禁，并确认 CT-1..CT-3 既有单测不回归

## 允许修改的路径

- 允许：`core/data/src/commonMain/kotlin/com/echinese/core/data/**`
- 允许：`core/data/src/commonTest/kotlin/com/echinese/core/data/**`
- 允许：`core/data/src/commonMain/kotlin/com/echinese/core/data/learn/**`
- 允许：`core/data/src/commonTest/**`
- 允许：`core/data/src/jvmTest/**`
- 允许：`shell/src/commonTest/**`
- 禁止：`**/build.gradle.kts`、`settings.gradle.kts`、`gradle/**`、`build-logic/**`、`.ds/**`、其他模块
- 其余路径一律不动。

## 要求

1. ①–④

## 验收标准

- [ ] ./ci.sh 六项 0
- [ ] ③ 的断言通过
- [ ] 改动只在「允许修改的路径」内
- [ ] 不新增依赖

## 必须运行的检查

按顺序执行，记录真实退出码；跑不了就写明原因，不要跳过。

1. `./ci.sh rules` → 期望退出码 0
2. `./ci.sh build :core:data` → 期望退出码 0
3. `./ci.sh test :core:data` → 期望退出码 0
4. `./ci.sh lint :core:data` → 期望退出码 0
5. `./ci.sh scope CT-6` → 期望退出码 0

## 交付物

- 改动文件清单（新增 / 修改 / 删除）
- 每条检查的命令与退出码
- 截图文件路径（UI 任务）
- 未完成项、阻塞原因、需要决策的点；所做的假设

## 额外说明

- 任务书有矛盾或需要越界修改时，停下来报告，不要自行扩大范围。
- 不要提交 git，不要修改其他任务的文件。
