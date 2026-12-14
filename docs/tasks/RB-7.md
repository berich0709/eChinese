# RB-7 同版本重发在进程内生效：清单内存缓存可失效、重发标记在下载成功后才消费

- 里程碑：M21
- 执行：DeepSeek
- 模块：`:core:data`
- 前置：RB-6

## 目标

修评审 P0-6（CT-9 合并后 Claude 复核仍存在）：后端同一 contentVersion 重发内容（contentHash 变了）时，App 不重启也能拿到新内容；下载失败不丢重发标记。

## 背景与约束

- 开始前先读：`AGENTS.md`、`core/data/README.md`、样板代码（插件看 S-03，组件看 S-01，引擎看 S-02）。
- 颜色、圆角、字号只从 `LocalTokens` 取；界面文案只从 `LocalStrings` 取；不写任何硬编码颜色和中文/印尼文字符串。
- 不新增依赖；不修改任何构建脚本；不修改 `.ds/readonly.txt` 里登记的接口文件。
- 依据：docs/sop/28-代码评审与修复计划.md（必读第 1 节核实结果）。只修卡里列出的问题，不顺手重构；每条修复配回归测试，测试名写明对应评审编号（如 P0-1）。
- 现状（main bbfd8568）：core/data net/HttpLearnContentApi.kt:43 `manifests = mutableMapOf<String, JsonObject>()`，:73–79 manifest() 命中就返回、永不失效；entry()（:83）用这份旧清单里的 entry hash 校验新 entry → 重发后必然 hash 不匹配。learn/LearnCourseContent.kt:143–148 等处 `document()` 会消费 republished 标记（标记在下载前就被消费，下载失败后本进程不再重试）。
- ① LearnContentApi 实现提供强制刷新：manifest(packId, version, force) 或 invalidate(packId, version)（若要改 core/data api/Api.kt 的 LearnContentApi 接口，在报告里写明，Claude 负责契约；优先用实现内部的 invalidate，不改接口）。重发路径（republished / force）先使该 key 的清单缓存失效再取。
- ② 重发标记在**新包下载并校验成功写入缓存之后**才消费；失败时保留标记，下一次读取或下一轮目录刷新再试。
- ③ 测试（MockEngine）：同版本先返回清单 A / entry A，目录 contentHash 变化后返回清单 B / entry B → 不重建实例也能读到 B；B 的 entry 下载失败一次 → 标记保留、第二次成功后读到 B。

## 允许修改的路径

- 允许：`core/data/src/commonMain/kotlin/com/echinese/core/data/**`
- 允许：`core/data/src/commonTest/kotlin/com/echinese/core/data/**`
- 允许：`core/data/src/commonMain/kotlin/com/echinese/core/data/learn/**`
- 允许：`core/data/src/commonMain/kotlin/com/echinese/core/data/net/**`
- 允许：`core/data/src/commonTest/**`
- 允许：`core/data/src/jvmTest/**`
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
5. `./ci.sh scope RB-7` → 期望退出码 0

## 交付物

- 改动文件清单（新增 / 修改 / 删除）
- 每条检查的命令与退出码
- 截图文件路径（UI 任务）
- 未完成项、阻塞原因、需要决策的点；所做的假设

## 额外说明

- 任务书有矛盾或需要越界修改时，停下来报告，不要自行扩大范围。
- 不要提交 git，不要修改其他任务的文件。
