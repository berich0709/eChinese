# XLG-CS-4 配对 / 填空 / 排序与拼音逐条对照网页规范

- 里程碑：M23
- 执行：DeepSeek
- 模块：`:interactions:objective`
- 前置：XLG-CS-3

## 目标

规范第 1、4 节逐条核对并改齐：配对左右两列点击配对 + 色彩编号徽章 + 示例行标「例」；填空句内底线式空位（2px 实底线、宽度对齐最宽候选、填入后同主色居中、示例空只读标「例」）；排序上方答案框 + 下方词块池、点击飞入 / 点槽位移回、原位占位；拼音一字一音、全小写、0.55em、默认灰色。

## 背景与约束

- 开始前先读：`AGENTS.md`、`interactions/objective/README.md`、样板代码（插件看 S-03，组件看 S-01，引擎看 S-02）。
- 颜色、圆角、字号只从 `LocalTokens` 取；界面文案只从 `LocalStrings` 取；不写任何硬编码颜色和中文/印尼文字符串。
- 不新增依赖；不修改任何构建脚本；不修改 `.ds/readonly.txt` 里登记的接口文件。
- 规范：后端 C 端设计红线 `docs/frontend/c-side-design-spec.md`（~/code/learn，origin/main 8a487ad5，用 `git -C ~/code/learn show origin/main:docs/frontend/c-side-design-spec.md` 读），适用范围写明包括原生 App（eChinese）；产品负责人 12-19 定：App 与后端统一。交互语法以网页组件为唯一真源（packages/edu/components/src/views/*.tsx、packages/edu/subjects/zh/web/src/term/*.tsx），只升视觉、不另造交互。冲突时以本规范为准，覆盖 sop/19 的「朱红印章 / 金色下一步」等旧约定。学习者可见文字不得出现工程词、组件名、版本号（规范第 3 节）；文案三语，印尼语 +40% 不截断。
- 网页真源：packages/edu/components/src/views/match.tsx、cloze.tsx、order.tsx、order-ops.ts、text.tsx（git -C ~/code/learn show origin/main:<路径>）。手机端：interactions/objective 下 match/、fillblank/、reorder/；拼音排版在 engine/step/.../stem/text/HanziText*、kit/OptionMedia.kt。
- ① 先出一张对照表写进报告：每条规范 → 网页实现位置 → 手机现状 → 是否改。只改「不一致」的；网页没有而手机有的交互（如句库匹配 pool、打字填空）保留，报告里列出。
- ② 配对：两列（左行、右候选），选中后已配对的行和候选显示同色编号徽章（色板 6 色循环，来自 tokens，不写死）；示例行显示「例」；点已配行解绑。
- ③ 填空：空位改为底线式（2dp 实底线，不用大圆角框打断句子基线），宽度对齐该空最宽候选；填入后文字用主色居中在底线上；示例空只读并标「例」。
- ④ 排序：保持上方答案框 + 下方词块池；词块飞入用现有动效分级；点答案框里的词回到原位（原位留占位，已有）。
- ⑤ 拼音：一字一音、全小写（句首、人名也小写）、字号 0.55em、默认颜色 muted；声调色这次不做（规范说是可选开关）。
- ⑥ 截图：配对、填空、排序各作答中 + 判后；拼音句子一张。

## 允许修改的路径

- 允许：`interactions/objective/src/commonMain/kotlin/com/echinese/interactions/objective/**`
- 允许：`interactions/objective/src/commonTest/kotlin/com/echinese/interactions/objective/**`
- 允许：`interactions/objective/src/jvmTest/kotlin/com/echinese/interactions/objective/**`（截图测试，只能放 jvmTest）
- 允许：`interactions/objective/screenshots/XLG-CS-4/**`（截图测试基准图）
- 允许：`interactions/objective/src/commonMain/**`
- 允许：`interactions/objective/src/commonTest/**`
- 允许：`interactions/objective/src/jvmTest/**`
- 允许：`engine/step/src/commonMain/kotlin/com/echinese/engine/step/stem/**`
- 允许：`engine/step/src/commonMain/kotlin/com/echinese/engine/step/kit/**`
- 允许：`engine/step/src/commonTest/**`
- 允许：`engine/step/src/jvmTest/**`
- 禁止：`**/build.gradle.kts`、`settings.gradle.kts`、`gradle/**`、`build-logic/**`、`.ds/**`、其他模块
- 其余路径一律不动。

## 要求

1. ①–⑥

## 验收标准

- [ ] ./ci.sh 六项 0
- [ ] 截图 7 张
- [ ] 报告含对照表
- [ ] 改动只在「允许修改的路径」内
- [ ] 不新增依赖

## 必须运行的检查

按顺序执行，记录真实退出码；跑不了就写明原因，不要跳过。

1. `./ci.sh rules` → 期望退出码 0
2. `./ci.sh build :interactions:objective` → 期望退出码 0
3. `./ci.sh test :interactions:objective` → 期望退出码 0
4. `./ci.sh lint :interactions:objective` → 期望退出码 0
5. `./ci.sh shot :interactions:objective XLG-CS-4` → 期望退出码 0，截图输出到 `build/shots/XLG-CS-4/`
6. `./ci.sh scope XLG-CS-4` → 期望退出码 0

## 交付物

- 改动文件清单（新增 / 修改 / 删除）
- 每条检查的命令与退出码
- 截图文件路径（UI 任务）
- 未完成项、阻塞原因、需要决策的点；所做的假设

## 额外说明

- 任务书有矛盾或需要越界修改时，停下来报告，不要自行扩大范围。
- 不要提交 git，不要修改其他任务的文件。
