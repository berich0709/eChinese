# XLG-CS-3 选择题对齐网页：纵向卡片列表 + A/B/C、提交后「你的答案 / 正确答案」

- 里程碑：M23
- 执行：DeepSeek
- 模块：`:interactions:objective`
- 前置：XLG-CS-2

## 目标

规范第 1 节：choice 统一为纵向选项卡片列表，带 A/B/C 字母，选项内容含独立不冒泡的音频钮，提交后标「你的答案 / 正确答案」。XLG-FX-7 刚做的按内容选网格的规则撤掉，单选 / 多选都用列表。

## 背景与约束

- 开始前先读：`AGENTS.md`、`interactions/objective/README.md`、样板代码（插件看 S-03，组件看 S-01，引擎看 S-02）。
- 颜色、圆角、字号只从 `LocalTokens` 取；界面文案只从 `LocalStrings` 取；不写任何硬编码颜色和中文/印尼文字符串。
- 不新增依赖；不修改任何构建脚本；不修改 `.ds/readonly.txt` 里登记的接口文件。
- 规范：后端 C 端设计红线 `docs/frontend/c-side-design-spec.md`（~/code/learn，origin/main 8a487ad5，用 `git -C ~/code/learn show origin/main:docs/frontend/c-side-design-spec.md` 读），适用范围写明包括原生 App（eChinese）；产品负责人 12-19 定：App 与后端统一。交互语法以网页组件为唯一真源（packages/edu/components/src/views/*.tsx、packages/edu/subjects/zh/web/src/term/*.tsx），只升视觉、不另造交互。冲突时以本规范为准，覆盖 sop/19 的「朱红印章 / 金色下一步」等旧约定。学习者可见文字不得出现工程词、组件名、版本号（规范第 3 节）；文案三语，印尼语 +40% 不截断。
- 网页真源：packages/edu/components/src/views/choice.tsx、answer-marks.tsx、content-item-view.tsx（用 git -C ~/code/learn show origin/main:<路径> 读）。
- ① single_choice 与 multi_choice：都改为纵向列表，每行左侧字母徽章 A/B/C…（多选同样是字母，选中态在徽章上体现，不再用右上角勾选框），右侧内容（文 / 图 / 音，沿用 CC-5 的 OptionMediaView，音频钮点击不触发选中）。触控热区 ≥ 44dp。
- ② 提交后：被选中的错误项标「你的答案」，正确项标「正确答案」（小标签，三语）；颜色按语义（绿对、红错）。考试模式只显示「你的答案」，不显示对错（与现在一致，看 host.mode）。
- ③ 撤掉网格：core/data/.../learn/LearnChoiceLayout.kt 的选排版函数删除，适配器不再写 layout / columns（单选 layout 固定 list）；插件里旧 grid payload（本地演示内容）也按列表画，不报错。改了转换输出 → LEARN_CONVERSION_REV 加 1。
- ④ 判断题（true_false）、配对中的选项不在本卡范围。截图：单选文字、单选图片 + 音频、多选判后三张；单测覆盖字母序号与标签。

## 允许修改的路径

- 允许：`interactions/objective/src/commonMain/kotlin/com/echinese/interactions/objective/**`
- 允许：`interactions/objective/src/commonTest/kotlin/com/echinese/interactions/objective/**`
- 允许：`interactions/objective/src/jvmTest/kotlin/com/echinese/interactions/objective/**`（截图测试，只能放 jvmTest）
- 允许：`interactions/objective/screenshots/XLG-CS-3/**`（截图测试基准图）
- 允许：`interactions/objective/src/commonMain/kotlin/com/echinese/interactions/objective/choice/**`
- 允许：`interactions/objective/src/commonMain/kotlin/com/echinese/interactions/objective/multichoice/**`
- 允许：`interactions/objective/src/commonTest/**`
- 允许：`interactions/objective/src/jvmTest/**`
- 允许：`engine/step/src/commonMain/kotlin/com/echinese/engine/step/kit/**`
- 允许：`core/data/src/commonMain/kotlin/com/echinese/core/data/learn/**`
- 允许：`core/data/src/commonTest/**`
- 允许：`core/data/src/jvmTest/**`
- 禁止：`**/build.gradle.kts`、`settings.gradle.kts`、`gradle/**`、`build-logic/**`、`.ds/**`、其他模块
- 其余路径一律不动。

## 要求

1. ①–④

## 验收标准

- [ ] ./ci.sh 六项 0
- [ ] 截图 3 张
- [ ] 改动只在「允许修改的路径」内
- [ ] 不新增依赖

## 必须运行的检查

按顺序执行，记录真实退出码；跑不了就写明原因，不要跳过。

1. `./ci.sh rules` → 期望退出码 0
2. `./ci.sh build :interactions:objective` → 期望退出码 0
3. `./ci.sh test :interactions:objective` → 期望退出码 0
4. `./ci.sh lint :interactions:objective` → 期望退出码 0
5. `./ci.sh shot :interactions:objective XLG-CS-3` → 期望退出码 0，截图输出到 `build/shots/XLG-CS-3/`
6. `./ci.sh scope XLG-CS-3` → 期望退出码 0

## 交付物

- 改动文件清单（新增 / 修改 / 删除）
- 每条检查的命令与退出码
- 截图文件路径（UI 任务）
- 未完成项、阻塞原因、需要决策的点；所做的假设

## 额外说明

- 任务书有矛盾或需要越界修改时，停下来报告，不要自行扩大范围。
- 不要提交 git，不要修改其他任务的文件。
