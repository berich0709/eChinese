# CT-5 修复真机闪退：填空占位正则 \{\{…}} 在安卓上非法，改成不用正则的解析

- 里程碑：M19
- 执行：DeepSeek
- 模块：`:core:data`
- 前置：CT-3

## 目标

OPPO 真机（Android，ICU 正则）打开「我的」页崩溃：java.lang.ExceptionInInitializerError ← java.util.regex.PatternSyntaxException: Syntax error in regexp pattern near index 13，模式 \{\{([^{}]+)}}。桌面 JVM 的 java.util.regex 允许未配对的 }，安卓的 ICU 不允许，所以单测全过、真机必崩。

## 背景与约束

- 开始前先读：`AGENTS.md`、`core/data/README.md`、样板代码（插件看 S-03，组件看 S-01，引擎看 S-02）。
- 颜色、圆角、字号只从 `LocalTokens` 取；界面文案只从 `LocalStrings` 取；不写任何硬编码颜色和中文/印尼文字符串。
- 不新增依赖；不修改任何构建脚本；不修改 `.ds/readonly.txt` 里登记的接口文件。
- 证据（真机 logcat 2026-12-10 00:13）：LearnComponentAdapters.<clinit>(LearnComponentAdapter.kt:64) ← needsKnowledge ← indexAllItems ← items ← StudyContentLoader.qtypeIndex ← LocalStudyRepository.weeklyPlan ← MeModel.load。Caused by: PatternSyntaxException \{\{([^{}]+)}} near index 13
- ① core/data/src/commonMain/kotlin/com/echinese/core/data/learn/LearnClozeAdapter.kt:31 的 Regex("\\{\\{([^{}]+)}}") 改成**不用正则**的解析：按 "{{" 与 "}}" 切分题干，取出空位 id 与顺序；未闭合的 "{{" 当普通文字；不引入任何 Regex / Pattern
- ② 单测：用 core/data/src/jvmTest/resources/learn 里的真实 cloze 题干解析，断言空位 id 顺序与数量；再补『未闭合占位』『嵌套大括号』『空题干』三个边界用例，断言不抛异常
- ③ 全仓检查（只报告，不改其它模块）：grep -rn "toRegex()\|Regex(" 看有没有别的正则可能在 ICU 上非法（未配对的 }、\{、\} 之类）；有就写进报告，不自己改
- ④ 六项门禁 + PUSH_PROVIDER=jpush / fcm 两个变体 assembleDebug 都要过

## 允许修改的路径

- 允许：`core/data/src/commonMain/kotlin/com/echinese/core/data/**`
- 允许：`core/data/src/commonTest/kotlin/com/echinese/core/data/**`
- 允许：`core/data/src/commonMain/kotlin/com/echinese/core/data/learn/**`
- 允许：`core/data/src/commonTest/**`
- 允许：`core/data/src/jvmTest/**`
- 禁止：`**/build.gradle.kts`、`settings.gradle.kts`、`gradle/**`、`build-logic/**`、`.ds/**`、其他模块
- 其余路径一律不动。

## 要求

1. ①–④

## 验收标准

- [ ] ./ci.sh 六项 0
- [ ] 报告里列出③的检查结果
- [ ] 改动只在「允许修改的路径」内
- [ ] 不新增依赖

## 必须运行的检查

按顺序执行，记录真实退出码；跑不了就写明原因，不要跳过。

1. `./ci.sh rules` → 期望退出码 0
2. `./ci.sh build :core:data` → 期望退出码 0
3. `./ci.sh test :core:data` → 期望退出码 0
4. `./ci.sh lint :core:data` → 期望退出码 0
5. `./ci.sh scope CT-5` → 期望退出码 0

## 交付物

- 改动文件清单（新增 / 修改 / 删除）
- 每条检查的命令与退出码
- 截图文件路径（UI 任务）
- 未完成项、阻塞原因、需要决策的点；所做的假设

## 额外说明

- 任务书有矛盾或需要越界修改时，停下来报告，不要自行扩大范围。
- 不要提交 git，不要修改其他任务的文件。
