# RB-6 性能：缓存按 id 查询并淘汰旧版本；数据层不在主线程读写；减少通知风暴

- 里程碑：M21
- 执行：DeepSeek
- 模块：`:core:data`
- 前置：RB-5

## 目标

修评审 P1-12、P1-13：低端机上打开课时、看视频时不卡顿、不 ANR。

## 背景与约束

- 开始前先读：`AGENTS.md`、`core/data/README.md`、样板代码（插件看 S-03，组件看 S-01，引擎看 S-02）。
- 颜色、圆角、字号只从 `LocalTokens` 取；界面文案只从 `LocalStrings` 取；不写任何硬编码颜色和中文/印尼文字符串。
- 不新增依赖；不修改任何构建脚本；不修改 `.ds/readonly.txt` 里登记的接口文件。
- 依据：docs/sop/28-代码评审与修复计划.md（必读第 1 节核实结果）。只修卡里列出的问题，不顺手重构；每条修复配回归测试，测试名写明对应评审编号（如 P0-1）。
- ① P1-12：core/data content/ContentCache.kt:78–79 rows() 用 queries.byKind(kind).executeAsList().filter { it.id == id }，每次读写都把同类整份 JSON 读出。在 ContentBlob.sq 加按 (kind, id) 的查询（以及按 kind 只取 id/version 的轻量查询），read / put / latestVersion / setPinned 改用它；byKind 只留给清空 / 淘汰。
- ② P1-12：ContentBlob.sq:36–41 的淘汰查询从未调用；learn 课程包缓存 id 带 contentVersion，升级后旧版本永久累积。App 启动后（后台）执行：同一 packId 只保留当前目录版本与正在使用（pinned）的版本，其余删除；content_blob 总量超过上限（如 50MB 或 2000 行）按最旧淘汰。
- ③ P1-13：数据层注入 CoroutineDispatcher（默认 Dispatchers.IO 等价的平台调度器；common 里用 expect/actual 或从 AppGraph 传入），StudyStore / LocalStudyRepository / VersionedCache / ContentCache 的读写与 Flow.map 用 withContext / flowOn 切到它，主线程不做 SQLite IO。
- ④ P1-13：DbStudyStore.kt:94–99 每次写都同步通知、LocalStudyRepository.kt:65–82 全量重读。改为：只有「学习键」（目标、收藏、练熟、环节、作答）变化才通知学习仓库；同一事务 / 一批写入合并成一次通知。视频续播（StudyVideoPositions.kt:16–17）改存非学习键前缀（不触发学习重读），写入降到每 15 秒一次 + 暂停 / 离开时各一次（VideoPlayer.kt:126–138）。
- ⑤ 测试：读一个 id 只查一行（假 driver 计数或查询日志）；淘汰后旧版本行被删、pinned 保留；视频进度写入不触发学习仓库 revision 变化；主线程检查（单测里用 StandardTestDispatcher 断言 IO 在注入的调度器上）。真机由 Claude 用 EchinesePerf 与 StrictMode 验证。

## 允许修改的路径

- 允许：`core/data/src/commonMain/kotlin/com/echinese/core/data/**`
- 允许：`core/data/src/commonTest/kotlin/com/echinese/core/data/**`
- 允许：`core/data/src/commonMain/**`
- 允许：`core/data/src/commonTest/**`
- 允许：`core/data/src/jvmTest/**`
- 允许：`core/data/src/androidMain/**`
- 允许：`core/designsystem/src/commonMain/kotlin/com/echinese/core/designsystem/components/video/**`
- 允许：`shell/src/commonMain/**`
- 允许：`shell/src/commonTest/**`
- 允许：`androidApp/src/main/**`
- 禁止：`**/build.gradle.kts`、`settings.gradle.kts`、`gradle/**`、`build-logic/**`、`.ds/**`、其他模块
- 其余路径一律不动。

## 要求

1. ①–⑤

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
5. `./ci.sh scope RB-6` → 期望退出码 0

## 交付物

- 改动文件清单（新增 / 修改 / 删除）
- 每条检查的命令与退出码
- 截图文件路径（UI 任务）
- 未完成项、阻塞原因、需要决策的点；所做的假设

## 额外说明

- 任务书有矛盾或需要越界修改时，停下来报告，不要自行扩大范围。
- 不要提交 git，不要修改其他任务的文件。
