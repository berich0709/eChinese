# CT-9 对接后端 v5：课程包 v5 / 课程文档 v2 / 字词快照 v2 / 作答事件 v2（逐计分点）

- 里程碑：M19
- 执行：DeepSeek
- 模块：`:core:data`
- 前置：MD-2

## 目标

预发后端 2026-12-13 升级（提交 b59baa79、ca911c7c、769f8c94，ADR 0023）：现在 App 打不开预发上的课（清单 schemaVersion 5 / contentSchemaVersion 2 被拒），作答上报整批 422。改完后预发上的两门课能拉取、播放，作答按逐计分点上报成功。

## 背景与约束

- 开始前先读：`AGENTS.md`、`core/data/README.md`、样板代码（插件看 S-03，组件看 S-01，引擎看 S-02）。
- 颜色、圆角、字号只从 `LocalTokens` 取；界面文案只从 `LocalStrings` 取；不写任何硬编码颜色和中文/印尼文字符串。
- 不新增依赖；不修改任何构建脚本；不修改 `.ds/readonly.txt` 里登记的接口文件。
- 方案：docs/sop/24-拉取后端内容方案.md（必读第 2、3 节）。后端 ~/code/learn 只读、不改；本地演示内容与 MockContentApi 不改。所有课走同一条管道：选课（级别 × 目的 → courseId）→ 拉课程包 → 转成现有题型插件的步骤 → 现有课时播放器播放 → 上报。题型插件、判分规则、课时页面不重写。契约已由 Claude 加好（只读）：core/data api/Api.kt 的 LearnContentApi / LearnProgressApi；core/model learn/LearnBackend.kt（LearnCatalogCourse / LearnEvent / LearnEventType / LearnEventResult / LearnLessonProgress）；core/model config/AppConfig.kt 的 courseSlots 与 CourseSlots（key / parse）；Repositories.courseForLevel 已改为不退回别的目的；BuildConfig 新键 COURSE_SLOTS（local.properties，例：1/exam=cr_a,2/exam=cr_b）。后端接口细节以后端代码为准：~/code/learn/apps/api/openapi.json、packages/edu/model/src/document.ts（课程文档）、packages/edu/specs/src/specs/*.ts（组件 payload 与判分）、packages/modules/teaching/server/src/delivery/routes.ts、packages/modules/learning/contracts/src/learning.ts。真实数据样例（预发服务器 2026-12-09 拉取）：core/data/src/jvmTest/resources/learn/（catalog.json、pack-*-manifest/entry/knowledge.json，两门课，覆盖 text / image / entry-card / choice(single/multiple/binary) / match / order / cloze / input）。
- **后端参考实现与契约都在 ~/code/learn 的 origin/main 上（本地 main 停在 12-01，不要 checkout / pull，用 `git -C ~/code/learn show origin/main:<路径>` 读）**：packages/modules/teaching/contracts/src/content-pack.ts（v5 清单，:34、:75-106、:151-156、:250-325）、packages/modules/teaching/contracts/src/knowledge-pack.ts（字词快照 v2，:19、:26-48、:93-108）、packages/edu/model/src/document.ts（课程文档 v2，:15、:269-284、:453-461）、packages/edu/model/src/id.ts（新前缀 pp / pt）、packages/edu/specs/src/specs/*.ts（各组件 scoringPoints，match 判分变化 match.ts:228-277、:342-343）、packages/modules/learning/contracts/src/learning.ts（事件 v2，:18-19、:81-111）、packages/modules/learning/server/src/learning/service.ts:333-350（point_not_found 校验）。**Web 学习端是完整参考实现**：apps/learner/src/data/content.ts（:285-320 清单校验与 artifacts、:365-442 hash 校验、:488-496 id 一致性、:552-587 旧缓存）、learning-events.ts:157-173、learning-outbox.ts:12-23、:228-256；teaching/web/src/LessonPlayer.tsx:566-583（判分时传 instanceId）。注意 origin/main 上 docs/modules/teaching/publishing.md 等几份文档还没跟上代码，**以代码为准**。
- 预发 v5 真实样例（Claude 12-14 拉取，hash 已核对）：core/data/src/jvmTest/resources/learn-v5/（catalog.json、pack-*-manifest / entry / knowledge.json）。旧 v4 样例在 resources/learn/，后端已不再下发，测试迁到 v5 后删除 v4 样例。
- 契约（Claude 已加，只读）：core/model learn/LearnBackend.kt 的 LearnEvent.points: List<LearnScorePoint>、durationMs、LearnScorePoint(pointId, outcome, score, maxScore)、LearnEventOutcome；旧 outcome 字段保留但不再发送。
- ① 清单 v5：manifest 解析按 v5（schemaVersion=5、contentSchemaVersion=2、kind、visibility、documentId、artifacts[{role,path,hash,bytes}]、media[].durationMs 可选；去掉 entryHash / knowledge / courseId）。supportsLearnClient 改为 5 / 2，并且只接受 kind=course && visibility=public、artifacts 里必须有 entry、只能有 entry / knowledge；documentId == entry.id == catalog courseId。entry / knowledge 的期望 hash 从 artifacts[role].hash 取；有没有 knowledge 看 artifacts 有没有 role=knowledge。URL 不变。
- ② 课程文档 v2：顶层 kind="course"、contentSchemaVersion=2；Question 允许 targets（忽略）、hints 缺省为空；ID 前缀识别新增 pp / pt。不需要兼容 v1 文档。
- ③ 字词快照 v2：schemaVersion=2，条目新增 translations: {locale: {seq, texts: {unitId: string}}}。entry-card → word_card 转换时，释义按界面语言取 translations（id / en；缺失回退中文 gloss）——这是印尼用户第一次能看到母语释义。
- ④ 旧缓存：content_blob 里 v4 清单 / v1 文档 / v1 字词快照一律视为不支持，丢弃后重新拉取；LEARN_CONVERSION_REV 加 1。安装包（tools/content/bundle.py 已支持 v5，Claude 已改）里的内容同样按 v5 读。
- ⑤ 作答事件 v2：activity_answered 发 schemaVersion=2，payload = {questionId, points[1..64], durationMs?}，不再发 outcome；lesson_started / lesson_completed 仍是 schemaVersion=1。points 的 pointId 必须与后端一致，否则整批 422 point_not_found：choice / input / order 一个点 = 作答组件实例 id（question.answer.id，ci_…）；cloze 每个空位 bl_…；match 每个左项 ct_…。每点 score ≤ maxScore；单点组件分值规则不变。实现方式自定（例如适配器把后端点 id 写进 scoring spec，上报时由判分结果逐点映射），但要与后端 scoringPoints 逐条对照测试。
- ⑥ match 判分同步新规则：整题 maxScore = left.length；有左项没有对应 pair → 视为不合法题目（降级跳过）；partialCredit=none 时逐行点仍如实记录对错，整题 score 全对或 0。用后端 match.ts 的单测样例对照。
- ⑦ 上报队列迁移：learn_event 表里旧格式（没有 points）的 activity_answered 直接丢弃（不要换内容重发同一个 eventId，会 409）；没有判分结果或 points 为空的作答不入队。
- ⑧ 可选（做了更好）：durationMs = 本题从出现到提交的用时（不含切后台时间），上限 24 小时。
- ⑨ 单测：v5 样例解析与转换（两门课全部步骤）；hash 校验失败报错；kind / visibility / 缺 entry / documentId 不一致 各被拒；旧 v4 缓存被丢弃；字词译文按语言取；每种组件的 points 与后端 scoringPoints 对照；match 新判分；队列丢弃旧事件；MockEngine 回放 422 point_not_found 时按 errors 剔除。

## 允许修改的路径

- 允许：`core/data/src/commonMain/kotlin/com/echinese/core/data/**`
- 允许：`core/data/src/commonTest/kotlin/com/echinese/core/data/**`
- 允许：`core/data/src/commonMain/kotlin/com/echinese/core/data/learn/**`
- 允许：`core/data/src/commonMain/kotlin/com/echinese/core/data/net/**`
- 允许：`core/data/src/commonMain/kotlin/com/echinese/core/data/content/**`
- 允许：`core/data/src/commonMain/kotlin/com/echinese/core/data/study/**`
- 允许：`core/data/src/commonMain/sqldelight/**`
- 允许：`core/data/src/commonTest/**`
- 允许：`core/data/src/jvmTest/**`
- 允许：`engine/scoring/src/commonMain/kotlin/com/echinese/engine/scoring/rules/**`
- 允许：`engine/scoring/src/commonTest/**`
- 允许：`shell/src/commonMain/kotlin/com/echinese/shell/**`
- 允许：`shell/src/commonTest/**`
- 禁止：`**/build.gradle.kts`、`settings.gradle.kts`、`gradle/**`、`build-logic/**`、`.ds/**`、其他模块
- 其余路径一律不动。

## 要求

1. ①–⑦、⑨；⑧ 可选

## 验收标准

- [ ] ./ci.sh 六项 0（test 必须全量）
- [ ] 报告列出每种组件的 points 对照结果
- [ ] 改动只在「允许修改的路径」内
- [ ] 不新增依赖

## 必须运行的检查

按顺序执行，记录真实退出码；跑不了就写明原因，不要跳过。

1. `./ci.sh rules` → 期望退出码 0
2. `./ci.sh build :core:data` → 期望退出码 0
3. `./ci.sh test :core:data` → 期望退出码 0
4. `./ci.sh lint :core:data` → 期望退出码 0
5. `./ci.sh scope CT-9` → 期望退出码 0

## 交付物

- 改动文件清单（新增 / 修改 / 删除）
- 每条检查的命令与退出码
- 截图文件路径（UI 任务）
- 未完成项、阻塞原因、需要决策的点；所做的假设

## 额外说明

- 任务书有矛盾或需要越界修改时，停下来报告，不要自行扩大范围。
- 不要提交 git，不要修改其他任务的文件。
