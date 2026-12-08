# PU-2 极光推送真机修复：通知小图标、前台提示、调试日志输出设备 ID

- 里程碑：M18
- 执行：DeepSeek
- 模块：`:androidApp`
- 前置：PU-1

## 目标

12-08 真机联调：极光两条推送都到达手机，但极光日志报「build small icon failed, will not notify this notification」，通知栏没有显示；App 前台时也没看到提示。修好这两处，并让调试包打印设备 ID 便于定向测试。

## 背景与约束

- 开始前先读：`AGENTS.md`、`androidApp/README.md`、样板代码（插件看 S-03，组件看 S-01，引擎看 S-02）。
- 颜色、圆角、字号只从 `LocalTokens` 取；界面文案只从 `LocalStrings` 取；不写任何硬编码颜色和中文/印尼文字符串。
- 不新增依赖；不修改任何构建脚本；不修改 `.ds/readonly.txt` 里登记的接口文件。
- 推送方案：docs/sop/23-推送方案.md（必读）。国内测试用极光（JPush），印尼正式用 FCM；客户端只认 PushService，换通道只换实现。已由 Claude 做好（只读）：core/platform api/Platform.kt 的 PushService.provider；core/data api/Api.kt 的 registerPushToken(token, platform, provider)；androidApp/build.gradle.kts 的产品变体 push = fcm | jpush（只启用 PUSH_PROVIDER 选中的一个，默认 fcm；assembleDebug 仍只出一个包，路径 build/outputs/apk/<变体>/…）；依赖：fcmImplementation firebase-messaging，jpushImplementation jpush 6.3.1 + jcore 5.6.0；manifest 占位符 JPUSH_PKGNAME / JPUSH_APPKEY / JPUSH_CHANNEL（AppKey 来自 local.properties 的 JPUSH_APPKEY）。不改构建脚本、不加依赖。
- 证据（OPPO 真机 logcat，08:15:01 与 08:17:13 各一条，对应两次广播）：W/JIGUANG-JPush [NotificationHelper-pushcore] build small icon failed,will not notify this notification
- ① 通知小图标：按极光官方 Android 集成文档的约定提供通知小图标资源（单色、透明底的白色图形；用一本打开的书或「中」字剪影，矢量 drawable 即可），放在 androidApp/src/jpush/res/ 下；如文档另有图标或通知渠道的要求一并满足。FCM 变体同样需要通知小图标（firebase 的 default_notification_icon meta-data），放 androidApp/src/fcm/ 下
- ② 前台提示：App 在前台收到通知或自定义消息时，EchineseJPushMessageReceiver（PU-1 写的）应把 extras 转成统一 Map 交给 JPushService.messages，shell 现有逻辑会弹前台提示；本次真机没看到任何 EchineseJPush 日志，先确认回调是否被调用（onNotifyMessageArrived / onMessage）并修通
- ③ 调试日志：debug 包在拿到 registrationId 时打一行 Log.i("EchinesePush", "jpush registrationId=...")（release 不打）
- ④ 单测覆盖 ② 的 extras 转换；构建两个变体（默认 fcm 跑六项，PUSH_PROVIDER=jpush 跑 assembleDebug / assembleRelease）

## 允许修改的路径

- 允许：`androidApp/src/main/kotlin/com/echinese/app/**`
- 允许：`androidApp/src/test/kotlin/com/echinese/app/**`
- 允许：`androidApp/src/main/**`
- 允许：`androidApp/src/fcm/**`
- 允许：`androidApp/src/jpush/**`
- 允许：`androidApp/src/test/**`
- 禁止：`**/build.gradle.kts`、`settings.gradle.kts`、`gradle/**`、`build-logic/**`、`.ds/**`、其他模块
- 其余路径一律不动。

## 要求

1. ①–④

## 验收标准

- [ ] ./ci.sh 六项 0
- [ ] PUSH_PROVIDER=jpush 时 assembleDebug 与 assembleRelease 也通过（贴退出码）
- [ ] 改动只在「允许修改的路径」内
- [ ] 不新增依赖

## 必须运行的检查

按顺序执行，记录真实退出码；跑不了就写明原因，不要跳过。

1. `./ci.sh rules` → 期望退出码 0
2. `./ci.sh build :androidApp` → 期望退出码 0
3. `./ci.sh test :androidApp` → 期望退出码 0
4. `./ci.sh lint :androidApp` → 期望退出码 0
5. `./ci.sh scope PU-2` → 期望退出码 0

## 交付物

- 改动文件清单（新增 / 修改 / 删除）
- 每条检查的命令与退出码
- 截图文件路径（UI 任务）
- 未完成项、阻塞原因、需要决策的点；所做的假设

## 额外说明

- 任务书有矛盾或需要越界修改时，停下来报告，不要自行扩大范围。
- 不要提交 git，不要修改其他任务的文件。
