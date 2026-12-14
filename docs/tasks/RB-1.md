# RB-1 生命周期：AppGraph 进程级 + 可关闭；导航恢复不被重置；播放 / 录音 / 下载 / 课时完成的作用域

- 里程碑：M21
- 执行：DeepSeek
- 模块：`:androidApp`
- 前置：CT-9

## 目标

修评审 P0-1、P1-14 与 P2 生命周期细节：Activity 重建（转屏以外的字号、语言、density、进程恢复）不再产生多份 AppGraph 与后台任务；重建后导航停在原页面；离开页面时播放器 ticker、录音、下载正确停止。

## 背景与约束

- 开始前先读：`AGENTS.md`、`androidApp/README.md`、样板代码（插件看 S-03，组件看 S-01，引擎看 S-02）。
- 颜色、圆角、字号只从 `LocalTokens` 取；界面文案只从 `LocalStrings` 取；不写任何硬编码颜色和中文/印尼文字符串。
- 不新增依赖；不修改任何构建脚本；不修改 `.ds/readonly.txt` 里登记的接口文件。
- 依据：docs/sop/28-代码评审与修复计划.md（必读第 1 节核实结果）。只修卡里列出的问题，不顺手重构；每条修复配回归测试，测试名写明对应评审编号（如 P0-1）。
- P0-1：androidApp/src/main/kotlin/com/echinese/app/MainActivity.kt:113 每个 Activity 实例 lazy 一份 AppGraph；onDestroy（:302）只释放媒体；shell AppGraph.kt:97 默认 scope = CoroutineScope(SupervisorJob() + Dispatchers.Default) 从不 cancel；AndroidSqliteDriver、Ktor 客户端都不关闭。
- ① AppGraph 改由 EchineseApp（Application，已在 manifest 注册）持有，进程内只有一份；只依赖 applicationContext 的服务（数据库驱动、网络、媒体缓存、推送服务、提醒、崩溃上报等）在 Application 创建；必须拿 Activity 的（录音权限、社交登录、分享、通知权限 launcher 等）改成 AppGraph 里可替换的「当前 Activity 绑定」，Activity onCreate 时绑定、onDestroy 时解绑，不让 AppGraph 持有已销毁的 Activity。
- ② AppGraph 增加 close()：cancel appScope、关闭 SqlDriver、关闭 HttpClient（auth / learn / progress）。Application 不会销毁，close() 供测试与将来多进程使用；单测验证 close 后作用域已取消、driver 已关闭。
- ③ P1-14：shell App.kt:123–125 `LaunchedEffect(session?.userId) { if (session != null) graph.nav.switchTab(LEARN_TAB) }` 首次组合就触发，把恢复出来的导航清掉。改为只在会话从「无 / 游客」变为「已登录」的那一次跳转（记住上一次的 userId），首次组合不跳。补宿主测试：已登录 + 恢复到学习 Tab 的二级页 → 重建后仍在二级页；已登录 + 恢复到「我的」Tab → 不被切走。
- ④ P2：视频 AndroidVideoSession.kt:61 的 200ms ticker 在暂停 / 切后台后停止，播放时才跑；interactions/speaking 的 RecordContent.kt:192–230 用 DisposableEffect 在离开组合时 stop 录音；HlsVideoDownloader.kt:59 的 catch (Exception) 先重新抛出 CancellationException；engine/lesson 的 LessonScreen.kt:95–97 不在组合期直接调用 onFinished（改 LaunchedEffect），LessonSession.kt:220 最后的 record("complete") 用会话级作用域（不随播放器 Composable 离开而取消）。
- ⑤ 不改功能与界面；六项门禁 + 两个推送变体 assembleDebug。
- ⑥（评审补充，第 1 轮阻塞的处理）推送：放开 androidApp/src/fcm/**、androidApp/src/jpush/**，createPushService 改为接收 Context + 当前 Activity 绑定。HttpClient 关闭：Claude 已在 core/data api/Api.kt 的 AuthApi / LearnContentApi / LearnProgressApi 加默认空实现的 `fun close() {}`；Http* 实现里 override 关闭 client，LearnCourseContent / LearnReporting 把 close 转发出去，AppGraph.close() 调用。课时完成写入：放开 engine/lesson 的 LessonSession.kt 与 LessonRuntime.kt，**不改作用域归属**，最后的 record("complete") 用 `scope.launch(start = CoroutineStart.ATOMIC) { withContext(NonCancellable) { … } }` 保证播放器离开组合也写完；补测试：启动完成写入后立刻取消作用域，记录仍写入。

## 允许修改的路径

- 允许：`androidApp/src/main/kotlin/com/echinese/app/**`
- 允许：`androidApp/src/test/kotlin/com/echinese/app/**`
- 允许：`androidApp/src/main/**`
- 允许：`androidApp/src/test/**`
- 允许：`androidApp/src/fcm/**`
- 允许：`androidApp/src/jpush/**`
- 允许：`androidApp/src/testFcm/**`
- 允许：`core/data/src/commonMain/kotlin/com/echinese/core/data/net/**`
- 允许：`core/data/src/commonMain/kotlin/com/echinese/core/data/learn/**`
- 允许：`core/data/src/commonTest/**`
- 允许：`core/data/src/jvmTest/**`
- 允许：`engine/lesson/src/commonMain/kotlin/com/echinese/engine/lesson/LessonSession.kt`
- 允许：`engine/lesson/src/commonMain/kotlin/com/echinese/engine/lesson/LessonRuntime.kt`
- 允许：`shell/src/commonMain/**`
- 允许：`shell/src/commonTest/**`
- 允许：`shell/src/jvmTest/**`
- 允许：`interactions/speaking/src/commonMain/**`
- 允许：`interactions/speaking/src/commonTest/**`
- 允许：`engine/lesson/src/commonMain/**`
- 允许：`engine/lesson/src/commonTest/**`
- 禁止：`**/build.gradle.kts`、`settings.gradle.kts`、`gradle/**`、`build-logic/**`、`.ds/**`、其他模块
- 其余路径一律不动。

## 要求

1. ①–⑥

## 验收标准

- [ ] ./ci.sh 六项 0
- [ ] ③ 的宿主测试通过
- [ ] 改动只在「允许修改的路径」内
- [ ] 不新增依赖

## 必须运行的检查

按顺序执行，记录真实退出码；跑不了就写明原因，不要跳过。

1. `./ci.sh rules` → 期望退出码 0
2. `./ci.sh build :androidApp` → 期望退出码 0
3. `./ci.sh test :androidApp` → 期望退出码 0
4. `./ci.sh lint :androidApp` → 期望退出码 0
5. `./ci.sh scope RB-1` → 期望退出码 0

## 交付物

- 改动文件清单（新增 / 修改 / 删除）
- 每条检查的命令与退出码
- 截图文件路径（UI 任务）
- 未完成项、阻塞原因、需要决策的点；所做的假设

## 额外说明

- 任务书有矛盾或需要越界修改时，停下来报告，不要自行扩大范围。
- 不要提交 git，不要修改其他任务的文件。
