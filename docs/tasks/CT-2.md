# CT-2 后端内容管道：配对、排序、填空、输入题适配，填空补打字作答与文本归一化

- 里程碑：M19
- 执行：DeepSeek
- 模块：`:core:data`
- 前置：CT-1

## 目标

后端课程里的 match / order / cloze / input 都能用现有题型插件播放，判出的对错与后端网页端一致。

## 背景与约束

- 开始前先读：`AGENTS.md`、`core/data/README.md`、样板代码（插件看 S-03，组件看 S-01，引擎看 S-02）。
- 颜色、圆角、字号只从 `LocalTokens` 取；界面文案只从 `LocalStrings` 取；不写任何硬编码颜色和中文/印尼文字符串。
- 不新增依赖；不修改任何构建脚本；不修改 `.ds/readonly.txt` 里登记的接口文件。
- 方案：docs/sop/24-拉取后端内容方案.md（必读第 2、3 节）。后端 ~/code/learn 只读、不改；本地演示内容与 MockContentApi 不改。所有课走同一条管道：选课（级别 × 目的 → courseId）→ 拉课程包 → 转成现有题型插件的步骤 → 现有课时播放器播放 → 上报。题型插件、判分规则、课时页面不重写。契约已由 Claude 加好（只读）：core/data api/Api.kt 的 LearnContentApi / LearnProgressApi；core/model learn/LearnBackend.kt（LearnCatalogCourse / LearnEvent / LearnEventType / LearnEventResult / LearnLessonProgress）；core/model config/AppConfig.kt 的 courseSlots 与 CourseSlots（key / parse）；Repositories.courseForLevel 已改为不退回别的目的；BuildConfig 新键 COURSE_SLOTS（local.properties，例：1/exam=cr_a,2/exam=cr_b）。后端接口细节以后端代码为准：~/code/learn/apps/api/openapi.json、packages/edu/model/src/document.ts（课程文档）、packages/edu/specs/src/specs/*.ts（组件 payload 与判分）、packages/modules/teaching/server/src/delivery/routes.ts、packages/modules/learning/contracts/src/learning.ts。真实数据样例（预发服务器 2026-12-09 拉取）：core/data/src/jvmTest/resources/learn/（catalog.json、pack-*-manifest/entry/knowledge.json，两门课，覆盖 text / image / entry-card / choice(single/multiple/binary) / match / order / cloze / input）。
- 在 CT-1 的 LearnComponentAdapters 注册表里新增：match → match（pairs 写成现有 match 的判分）；order → reorder（correctOrder → order 规则）；cloze → fill_blank（{{blankId}} 拆成句子与空槽；select 空 → 候选词；input 空 → 打字作答）；input → fill_blank 的单空打字形态
- 现有 fill_blank 只能点选候选词：给 fill_blank 插件增加「打字作答」空（payload 里空槽声明 input:true；UI 是一个文本输入框；作答仍编码为 {"blanks": [...]}，打字空存文本），不影响现有候选词形态（现有演示题回归不变）
- 判分：per_blank（及 exact）增加文本归一化参数 normalization：trim / trim-lower / trim-lower-stripPunct / collapse-space，并支持每空多个可接受答案（acceptedAnswers）；实现逐条对照 ~/code/learn/packages/edu/specs/src/common.ts 的归一化与 cloze.ts / input.ts / match.ts / order.ts 的 evaluate（含 partialCredit：none / proportional / position）
- 对照测试：从后端 specs 的单测里摘出样例（输入 + 期望 outcome / score），写成本仓库的单测，App 判分结果必须一致；另用 resources/learn 真实样例跑一遍转换

## 允许修改的路径

- 允许：`core/data/src/commonMain/kotlin/com/echinese/core/data/**`
- 允许：`core/data/src/commonTest/kotlin/com/echinese/core/data/**`
- 允许：`core/data/src/commonMain/kotlin/com/echinese/core/data/learn/**`
- 允许：`core/data/src/jvmTest/**`
- 允许：`core/data/src/commonTest/**`
- 允许：`interactions/objective/src/commonMain/kotlin/com/echinese/interactions/objective/fillblank/**`
- 允许：`interactions/objective/src/commonTest/**`
- 允许：`engine/scoring/src/commonMain/kotlin/com/echinese/engine/scoring/rules/**`
- 允许：`engine/scoring/src/commonTest/**`
- 禁止：`**/build.gradle.kts`、`settings.gradle.kts`、`gradle/**`、`build-logic/**`、`.ds/**`、其他模块
- 其余路径一律不动。

## 要求

1. 四个适配器
2. fill_blank 打字形态
3. 判分归一化与部分得分
4. 对照测试

## 验收标准

- [ ] ./ci.sh 六项 0
- [ ] 对照测试列出样例数量与全部通过
- [ ] 改动只在「允许修改的路径」内
- [ ] 不新增依赖

## 必须运行的检查

按顺序执行，记录真实退出码；跑不了就写明原因，不要跳过。

1. `./ci.sh rules` → 期望退出码 0
2. `./ci.sh build :core:data` → 期望退出码 0
3. `./ci.sh test :core:data` → 期望退出码 0
4. `./ci.sh lint :core:data` → 期望退出码 0
5. `./ci.sh scope CT-2` → 期望退出码 0

## 交付物

- 改动文件清单（新增 / 修改 / 删除）
- 每条检查的命令与退出码
- 截图文件路径（UI 任务）
- 未完成项、阻塞原因、需要决策的点；所做的假设

## 额外说明

- 任务书有矛盾或需要越界修改时，停下来报告，不要自行扩大范围。
- 不要提交 git，不要修改其他任务的文件。
