# CT-7 后端课程缓存带转换器版本：App 升级后旧缓存自动失效

- 里程碑：M19
- 执行：DeepSeek
- 模块：`:core:data`
- 前置：CT-6

## 目标

真机回归发现：修好转换逻辑后直接覆盖安装，仍显示「需要更新 App」——因为 v2_lesson / v2_outline 缓存按课程版本号校验，而转换逻辑变了、课程版本没变，旧缓存（步骤 version=1000000）继续被使用；卸载重装才恢复。生产上这会让升级用户卡在旧数据上。

## 背景与约束

- 开始前先读：`AGENTS.md`、`core/data/README.md`、样板代码（插件看 S-03，组件看 S-01，引擎看 S-02）。
- 颜色、圆角、字号只从 `LocalTokens` 取；界面文案只从 `LocalStrings` 取；不写任何硬编码颜色和中文/印尼文字符串。
- 不新增依赖；不修改任何构建脚本；不修改 `.ds/readonly.txt` 里登记的接口文件。
- 现状：core/data content/ContentRepositories.kt 的 CachedCourseRepository 用 CourseOutline/CourseLesson 的 version 与缓存比对；LearnCourseContent 给的 version 只来自课程包 contentVersion。
- ① 在 core/data learn 包加 `internal const val LEARN_CONVERSION_REV = 2`（转换逻辑变更时 +1；注释写清「改了组件适配器 / 结构转换就加一」）。
- ② LearnCourseContent 返回的 CourseOutline.version / CourseLesson.version 改为 `LEARN_CONVERSION_REV * 1_000_000_000L + contentVersionInt`（Int 会溢出：用能容纳的方式，例如 1_000_000_000 * rev 已超 Int，改成 rev*100_000 + contentVersionInt 并保证 contentVersionInt < 100_000，或把 conversion rev 单独作为缓存键前缀——由你按现有缓存键结构选最简单且不溢出的做法，并在报告里说明）。
- ③ 保证：升级前写入的缓存（没有 rev 或 rev 不同的）不会被命中；同一 rev 内版本比对逻辑与现在一致（不重复下载）。
- ④ 单测：模拟「旧缓存 + 新 rev」不命中、同 rev 命中；rev 变化时 outline 与 lesson 都会重新转换。

## 允许修改的路径

- 允许：`core/data/src/commonMain/kotlin/com/echinese/core/data/**`
- 允许：`core/data/src/commonTest/kotlin/com/echinese/core/data/**`
- 允许：`core/data/src/commonMain/kotlin/com/echinese/core/data/learn/**`
- 允许：`core/data/src/commonMain/kotlin/com/echinese/core/data/content/**`
- 允许：`core/data/src/commonTest/**`
- 允许：`core/data/src/jvmTest/**`
- 禁止：`**/build.gradle.kts`、`settings.gradle.kts`、`gradle/**`、`build-logic/**`、`.ds/**`、其他模块
- 其余路径一律不动。

## 要求

1. ①–④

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
5. `./ci.sh scope CT-7` → 期望退出码 0

## 交付物

- 改动文件清单（新增 / 修改 / 删除）
- 每条检查的命令与退出码
- 截图文件路径（UI 任务）
- 未完成项、阻塞原因、需要决策的点；所做的假设

## 额外说明

- 任务书有矛盾或需要越界修改时，停下来报告，不要自行扩大范围。
- 不要提交 git，不要修改其他任务的文件。
