# XLG-FX-4 环节数按课程实际算：后端课学完立即显示完成，目录进度正确

- 里程碑：M22
- 执行：DeepSeek
- 模块：`:core:data`
- 前置：RB-7

## 目标

真机 12-16 发现：学完后端课（2–3 个环节，kind 是 se_…）首页仍显示「进行中」，重启和后端同步后才变「学完」；课程目录进度点永远全灰。原因是多处写死 SectionKind.ALL（固定 5 环节）。

## 背景与约束

- 开始前先读：`AGENTS.md`、`core/data/README.md`、样板代码（插件看 S-03，组件看 S-01，引擎看 S-02）。
- 颜色、圆角、字号只从 `LocalTokens` 取；界面文案只从 `LocalStrings` 取；不写任何硬编码颜色和中文/印尼文字符串。
- 不新增依赖；不修改任何构建脚本；不修改 `.ds/readonly.txt` 里登记的接口文件。
- 方案：docs/sop/29-组件对齐改造计划.md（必读第 2、3 节）。后端以 ~/code/learn 的 origin/main 为准（本地 main 旧，不要 checkout / pull，用 `git -C ~/code/learn show origin/main:<路径>` 读）：packages/edu/model/src/document.ts（Card :290、Group :302、Question :269、ContentItem :161-186）、packages/edu/specs/src/specs/*.ts（各组件 payload / response / 判分 / scoringPoints 与单测样例）、packages/modules/teaching/web/src/item-view.tsx 与 LessonPlayer.tsx（网页课程播放器）、packages/modules/exam/web/src/ui/ExamQuestionScreen.tsx（考试一屏一题、shared 只显示一次）。关键事实：match 已改成 candidates + rows（提交 150154bf），cloze 加了 bank / mode=bank / example（72b4a4cc），**组件 version 仍是 1，只能按字段识别新旧格式**。客户端转换在 core/data/src/commonMain/kotlin/com/echinese/core/data/learn/（LearnCourseConversion.kt、Learn*Adapter.kt），题型插件在 interactions/objective、interactions/cards，逐计分点上报见 CT-9。测试数据：从后端 specs 的 *.test.ts 样例构造 JSON 夹具放 core/data/src/jvmTest/resources/learn-v5/（不联网）。
- 写死处（核实过）：core/data/.../study/LocalStudyRepository.kt:171 `SectionKind.ALL.all { it in sectionsDone }`；feature/learn/.../lesson/LessonCompletion.kt:131（整课完成等待全部 5 环节，必然超时）；feature/learn/.../catalog/CatalogModel.kt:160-164（固定 5 个进度点并过滤掉 se_…）。只在大纲为空时回退的 TodayPlanner.kt:128、StudyHomeModel.kt:277、CourseLessonModel.kt:120、LessonSession.kt:338 保持回退语义即可。
- ① 完成判断改为「这节课大纲里的全部环节都完成」：LocalStudyRepository.completeSection 需要拿到本课的环节列表（从 CourseRepository.outline 取该课 sections 的 kind；取不到时回退 SectionKind.ALL）。保持 RB-3 的 DONE 单调与最早 completedAt。
- ② LessonCompletion：整课播放等待的环节集合 = 本课实际环节；CatalogModel：进度点数量与顺序 = 本课实际环节，不再过滤 se_…；本地演示课（固定 5 环节）显示不变。
- ③ 测试：2 / 3 / 5 环节的课各一例（完成最后一个环节后立即 DONE、目录全亮）；演示课回归不变；测试夹具里写死 SectionKind.ALL 的保留用于演示课场景。

## 允许修改的路径

- 允许：`core/data/src/commonMain/kotlin/com/echinese/core/data/**`
- 允许：`core/data/src/commonTest/kotlin/com/echinese/core/data/**`
- 允许：`core/data/src/commonMain/kotlin/com/echinese/core/data/study/**`
- 允许：`core/data/src/commonTest/**`
- 允许：`core/data/src/jvmTest/**`
- 允许：`feature/learn/src/commonMain/**`
- 允许：`feature/learn/src/commonTest/**`
- 允许：`feature/learn/src/jvmTest/**`
- 禁止：`**/build.gradle.kts`、`settings.gradle.kts`、`gradle/**`、`build-logic/**`、`.ds/**`、其他模块
- 其余路径一律不动。

## 要求

1. ①–③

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
5. `./ci.sh scope XLG-FX-4` → 期望退出码 0

## 交付物

- 改动文件清单（新增 / 修改 / 删除）
- 每条检查的命令与退出码
- 截图文件路径（UI 任务）
- 未完成项、阻塞原因、需要决策的点；所做的假设

## 额外说明

- 任务书有矛盾或需要越界修改时，停下来报告，不要自行扩大范围。
- 不要提交 git，不要修改其他任务的文件。
