# CT-1 后端内容管道：拉取、缓存、选课表、课程结构转换、讲解与选择题适配

- 里程碑：M19
- 执行：DeepSeek
- 模块：`:core:data`
- 前置：无

## 目标

配置了服务器地址时，学习页按「HSK 级别 × 学习目的」查选课表拿到后端课程，能打开课程大纲并播放其中的讲解卡、字词卡和选择题（单选 / 多选 / 判断）；其他组件本卡先走现有降级。

## 背景与约束

- 开始前先读：`AGENTS.md`、`core/data/README.md`、样板代码（插件看 S-03，组件看 S-01，引擎看 S-02）。
- 颜色、圆角、字号只从 `LocalTokens` 取；界面文案只从 `LocalStrings` 取；不写任何硬编码颜色和中文/印尼文字符串。
- 不新增依赖；不修改任何构建脚本；不修改 `.ds/readonly.txt` 里登记的接口文件。
- 方案：docs/sop/24-拉取后端内容方案.md（必读第 2、3 节）。后端 ~/code/learn 只读、不改；本地演示内容与 MockContentApi 不改。所有课走同一条管道：选课（级别 × 目的 → courseId）→ 拉课程包 → 转成现有题型插件的步骤 → 现有课时播放器播放 → 上报。题型插件、判分规则、课时页面不重写。契约已由 Claude 加好（只读）：core/data api/Api.kt 的 LearnContentApi / LearnProgressApi；core/model learn/LearnBackend.kt（LearnCatalogCourse / LearnEvent / LearnEventType / LearnEventResult / LearnLessonProgress）；core/model config/AppConfig.kt 的 courseSlots 与 CourseSlots（key / parse）；Repositories.courseForLevel 已改为不退回别的目的；BuildConfig 新键 COURSE_SLOTS（local.properties，例：1/exam=cr_a,2/exam=cr_b）。后端接口细节以后端代码为准：~/code/learn/apps/api/openapi.json、packages/edu/model/src/document.ts（课程文档）、packages/edu/specs/src/specs/*.ts（组件 payload 与判分）、packages/modules/teaching/server/src/delivery/routes.ts、packages/modules/learning/contracts/src/learning.ts。真实数据样例（预发服务器 2026-12-09 拉取）：core/data/src/jvmTest/resources/learn/（catalog.json、pack-*-manifest/entry/knowledge.json，两门课，覆盖 text / image / entry-card / choice(single/multiple/binary) / match / order / cloze / input）。
- ① HTTP：在 core/data/net 新增 LearnContentApi 实现（复用 apiClient(config, defaultApiEngine()) 的写法与工厂风格，如 createLearnContentApi(config)）；catalog 翻完 cursor；entry 校验 sha256 = manifest.entryHash，不一致抛异常；mediaUrl 拼 {baseUrl}/v1/delivery/packs/{packId}/versions/{v}/media/{assetId}
- ② 后端课程文档解析模型放 core/data 内部（新包 com.echinese.core.data.learn，internal）：CourseDocument → outline（Unit 可选：没有单元的课按顺序归成一个单元）→ Lesson → Section → Card / Question / Group → ComponentInstance{id,type,version,payload: JsonObject}。未知字段忽略（ignoreUnknownKeys）
- ③ 课程来源：新类 LearnCourseContent（实现现有 ContentApi，内部用 LearnContentApi）。courses()：读选课表 courseSlots（AppConfig 远程值与 BuildConfig COURSE_SLOTS 合并，本地值优先，便于测试包挂课），每个格子产出一个 CourseSummary(id=courseId, level, track=目的, title=后端标题)；同一 courseId 可出现在多个格子。course(courseId)→CourseOutline；lesson(lessonId)→CourseLesson；items(ids)。levels / points / papers / paper / questionTypes / packageManifest 后端没有：委托给构造时传入的另一个 ContentApi（壳传现有 MockContentApi，考纲 / 试卷继续用本地数据）
- ④ 版本：**Item.version 是题型 payload 的版本，不是课程包版本**——必须用后端组件自己的 ComponentInstance.version（当前都是 1），否则引擎按 unsupported 把每一步降级成「需要更新 App」（1_000_000 > 插件支持版本 1）。CourseOutline / CourseLesson 的 version 才用课程包 contentVersion（semver 转 Int：major*1_000_000 + minor*1_000 + patch）；contentVersion 原文另外保存，上报事件时用它。缓存：课程包按「packId@contentVersion」不可变，存 content_blob（新 kind，如 learn_entry / learn_manifest / learn_knowledge）；启动后首次用到时查 catalogCourse 比较 contentHash，变了才重拉；没网用缓存；没缓存抛异常（现有仓库会显示错误态）
- ⑤ 结构转换：课程 / 单元 / 课 / 环节的标题、顺序全部照后端；SectionOutline.kind / LessonSection.kind 用后端环节 id（se_…），summary 用环节标题（没有标题时用「第 N 部分」三语）。lessonId→courseId 索引：lesson(lessonId) 找不到时加载选课表里所有课再查
- ⑥ 步骤展开（与后端网页端一致，docs/modules/learning/learning-engine.md）：讲解卡 = 一步；题 = 一步；题组 = 每道题一步，共享材料放进每道题的题干。Item.id = 后端 cd_ / q_ id；primaryPointId = lessonId（后端没有考点）；instruction 取 stem.instruction.text（instruction.key 形式的标准指令在本卡新增一张 key→三语文案表，key 清单见 ~/code/learn 的 player-helpers.ts / i18n）；explanation、hints 照搬
- ⑦ 组件适配器（插件化）：新接口 internal interface LearnComponentAdapter { val type: String; val maxVersion: Int; fun toItem(...): Item? } + 注册表 LearnComponentAdapters（一种组件一个适配器，只允许新增行）。本卡实现：text / image / audio（讲解卡 → 现有 explain 卡类插件，媒体 URL 用 mediaUrl）、entry-card（→ word_card，数据取 knowledge.json 对应条目）、choice（single→single_choice，multiple→multi_choice，binary→true_false；正确答案写成现有 scoring：exact / set；optionsLanguage=translatable 时按界面语言取）。payload 形状照抄 core/data/mock/content/lessons/*.json 里同类型题的写法。不认识或版本过高的组件 → 返回 null，按现有降级只跳过这一步
- ⑧ 接线：shell AppGraph 在 ApiConfig.baseUrl 非空时用 LearnCourseContent(createLearnContentApi(config), fallback = MockContentApi()) 作为 content；为空时保持现状。androidApp 把 BuildConfig.COURSE_SLOTS 传进去（照 API_BASE_URL 的传法）
- ⑨ 学习页：环节 kind 不再是固定五种，StudyHomeModel 里「整课完成时把环节全部标成完成」改用本课实际的环节列表；空格子（courseForLevel 返回 null）时学习页给出「这门课正在制作中」的空状态（三语文案，不崩溃）
- ⑪（评审补充）环节不再是固定五种：课程页（feature/learn 的 CourseLessonModel 等）与播放页（engine/lesson 的 sectionLabel 等）对不认识的 kind 用该环节的 summary 作标签、按实际环节列表显示，不显示 se_ id、不显示固定五个空行；本地演示课（固定五种）显示不变
- ⑫（评审补充）学习页取课失败（配了服务器、无网且无缓存）显示错误态（三语「课程加载失败，检查网络后重试」+ 重试按钮），不向上抛
- ⑩ 单测（jvmTest，用 resources/learn 下的真实样例，MockEngine 回放）：两门课解析与转换；每种已适配组件的 payload 与 scoring；未知组件降级；hash 不一致报错；选课表解析与格子查找；缓存命中不重复请求

## 允许修改的路径

- 允许：`core/data/src/commonMain/kotlin/com/echinese/core/data/**`
- 允许：`core/data/src/commonTest/kotlin/com/echinese/core/data/**`
- 允许：`core/data/src/commonMain/kotlin/com/echinese/core/data/learn/**`
- 允许：`core/data/src/commonMain/kotlin/com/echinese/core/data/net/**`
- 允许：`core/data/src/commonTest/**`
- 允许：`core/data/src/jvmTest/**`
- 允许：`shell/src/commonMain/kotlin/com/echinese/shell/**`
- 允许：`shell/src/commonTest/**`
- 允许：`androidApp/src/main/**`
- 允许：`feature/learn/src/commonMain/**`
- 允许：`feature/learn/src/commonTest/**`
- 允许：`feature/learn/src/jvmTest/**`
- 允许：`engine/lesson/src/commonMain/**`
- 允许：`engine/lesson/src/commonTest/**`
- 允许：`engine/lesson/src/jvmTest/**`
- 禁止：`**/build.gradle.kts`、`settings.gradle.kts`、`gradle/**`、`build-logic/**`、`.ds/**`、其他模块
- 其余路径一律不动。

## 要求

1. ①–⑩

## 验收标准

- [ ] ./ci.sh 六项 0
- [ ] 单测覆盖⑩各项
- [ ] 改动只在「允许修改的路径」内
- [ ] 不新增依赖

## 必须运行的检查

按顺序执行，记录真实退出码；跑不了就写明原因，不要跳过。

1. `./ci.sh rules` → 期望退出码 0
2. `./ci.sh build :core:data` → 期望退出码 0
3. `./ci.sh test :core:data` → 期望退出码 0
4. `./ci.sh lint :core:data` → 期望退出码 0
5. `./ci.sh scope CT-1` → 期望退出码 0

## 交付物

- 改动文件清单（新增 / 修改 / 删除）
- 每条检查的命令与退出码
- 截图文件路径（UI 任务）
- 未完成项、阻塞原因、需要决策的点；所做的假设

## 额外说明

- 任务书有矛盾或需要越界修改时，停下来报告，不要自行扩大范围。
- 不要提交 git，不要修改其他任务的文件。
