# XLG-FX-8 真机回归小问题：全屏退出回竖屏、掌握数与考点一致、退出提示与续学一致

- 里程碑：M22
- 执行：DeepSeek
- 模块：`:feature:learn`
- 前置：XLG-FX-7

## 目标

12-18 真机回归的三个小问题一起修。

## 背景与约束

- 开始前先读：`AGENTS.md`、`feature/learn/README.md`、样板代码（插件看 S-03，组件看 S-01，引擎看 S-02）。
- 颜色、圆角、字号只从 `LocalTokens` 取；界面文案只从 `LocalStrings` 取；不写任何硬编码颜色和中文/印尼文字符串。
- 不新增依赖；不修改任何构建脚本；不修改 `.ds/readonly.txt` 里登记的接口文件。
- 来源：12-18 真机回归（main c48c8c57，OPPO 3B15BK010MD00000，后端课「HSK 1 · 问候与自我介绍」第 2 课「我是学生」）。
- ① 视频全屏退出后停在横屏：MainActivity.setVideoFullscreen(false)（:170-175）把方向设回 UNSPECIFIED，手机平放时系统保持横屏。改为：手机（最短边 < 600dp）退出全屏设 SCREEN_ORIENTATION_PORTRAIT，App 平时也锁竖屏（manifest 或启动时设置）；平板（≥ 600dp）保持 UNSPECIFIED。全屏进入仍是 SENSOR_LANDSCAPE；configChanges 不动（转屏不重建、播放不中断）。
- ② 课时详情页同时显示「掌握 0 / 6」和「本课暂无考点」，自相矛盾（CourseLessonScreen.kt:183-205、CourseLessonModel.kt）。查清两者数据来源为何不同（掌握数来自 knowledgeStates，考点列表来自 syllabus.pointsByIds(newPointIds)，后端课可能取不到后者）；修成同一来源：后端课能列出本课知识点（词 / 语法）就列出，分母与列表条数一致；确实没有知识点时两处都不显示数字。
- ③ 退出确认写「进度已保存，随时可以从这道题继续」，但已学完的课重上一遍后保存退出，详情页只有「从头再上一遍」，没有继续入口。改为：详情页发现有断点（LessonResumeStore）时，已学完的课也显示主按钮「从第 N 题继续」+ 次按钮「从头再上一遍」；断点在学完 / 从头开始时清除。三语文案。
- ③a（第 1 轮阻塞的处理）Claude 已在契约 Repositories 加 `resume: LessonResumeStore = NoResume`（core/data/.../api/Repositories.kt，只读，已提交）。shell/AppGraph.kt 构造 repos 时传入现有的 resume（注意声明顺序）；课时详情页用 repos.resume 读断点、「从头再上一遍」先 clear 再进课；LessonEntry 可继续用注入的 store 或改用 repos.resume，二者必须是同一个实例。
- ②b（第 1 轮评审）后端课的作答掌握度按 lessonId 记，补出的词考点在 knowledgeStates 里永远没有对应项，「掌握 0 / 6」分子会一直是 0。规则：列出的考点里一个都查不到掌握状态时，头图改显示「本课 N 个生词」（三语），不显示「掌握 x / y」；查得到时照旧。
- ③b 如果改了后端内容转换的输出（core/data/.../learn/ 的适配器 / 转换），LEARN_CONVERSION_REV（LearnVersion.kt）加 1，否则真机旧缓存不失效。
- ④ 测试与截图：方向选择函数单测；详情页 有断点的已学完课、后端课考点列表 各一张截图；掌握数与列表一致的单测。

## 允许修改的路径

- 允许：`feature/learn/src/commonMain/kotlin/com/echinese/feature/learn/**`
- 允许：`feature/learn/src/commonTest/kotlin/com/echinese/feature/learn/**`
- 允许：`feature/learn/src/jvmTest/kotlin/com/echinese/feature/learn/**`（截图测试，只能放 jvmTest）
- 允许：`feature/learn/screenshots/XLG-FX-8/**`（截图测试基准图）
- 允许：`shell/src/commonMain/kotlin/com/echinese/shell/AppGraph.kt`
- 允许：`shell/src/commonTest/**`
- 允许：`androidApp/src/main/kotlin/com/echinese/app/MainActivity.kt`
- 允许：`androidApp/src/main/AndroidManifest.xml`
- 允许：`androidApp/src/test/**`
- 允许：`feature/learn/src/commonMain/**`
- 允许：`feature/learn/src/commonTest/**`
- 允许：`feature/learn/src/jvmTest/**`
- 允许：`core/data/src/commonMain/kotlin/com/echinese/core/data/learn/**`
- 允许：`core/data/src/commonTest/**`
- 禁止：`**/build.gradle.kts`、`settings.gradle.kts`、`gradle/**`、`build-logic/**`、`.ds/**`、其他模块
- 其余路径一律不动。

## 要求

1. ①–④

## 验收标准

- [ ] ./ci.sh 六项 0
- [ ] 截图 2 张
- [ ] 改动只在「允许修改的路径」内
- [ ] 不新增依赖

## 必须运行的检查

按顺序执行，记录真实退出码；跑不了就写明原因，不要跳过。

1. `./ci.sh rules` → 期望退出码 0
2. `./ci.sh build :feature:learn` → 期望退出码 0
3. `./ci.sh test :feature:learn` → 期望退出码 0
4. `./ci.sh lint :feature:learn` → 期望退出码 0
5. `./ci.sh shot :feature:learn XLG-FX-8` → 期望退出码 0，截图输出到 `build/shots/XLG-FX-8/`
6. `./ci.sh scope XLG-FX-8` → 期望退出码 0

## 交付物

- 改动文件清单（新增 / 修改 / 删除）
- 每条检查的命令与退出码
- 截图文件路径（UI 任务）
- 未完成项、阻塞原因、需要决策的点；所做的假设

## 额外说明

- 任务书有矛盾或需要越界修改时，停下来报告，不要自行扩大范围。
- 不要提交 git，不要修改其他任务的文件。
