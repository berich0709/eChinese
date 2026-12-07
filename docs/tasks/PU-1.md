# PU-1 推送通道可替换：FCM 实现挪进 fcm 变体，新增极光实现（jpush 变体）

- 里程碑：M18
- 执行：DeepSeek
- 模块：`:androidApp`
- 前置：AU-4

## 目标

按 sop/23 把客户端推送做成可替换：两个变体各有一个 createPushService()，壳只认 PushService；极光变体在国内真机能收到推送、点通知能跳到 route。

## 背景与约束

- 开始前先读：`AGENTS.md`、`androidApp/README.md`、样板代码（插件看 S-03，组件看 S-01，引擎看 S-02）。
- 颜色、圆角、字号只从 `LocalTokens` 取；界面文案只从 `LocalStrings` 取；不写任何硬编码颜色和中文/印尼文字符串。
- 不新增依赖；不修改任何构建脚本；不修改 `.ds/readonly.txt` 里登记的接口文件。
- 推送方案：docs/sop/23-推送方案.md（必读）。国内测试用极光（JPush），印尼正式用 FCM；客户端只认 PushService，换通道只换实现。已由 Claude 做好（只读）：core/platform api/Platform.kt 的 PushService.provider；core/data api/Api.kt 的 registerPushToken(token, platform, provider)；androidApp/build.gradle.kts 的产品变体 push = fcm | jpush（只启用 PUSH_PROVIDER 选中的一个，默认 fcm；assembleDebug 仍只出一个包，路径 build/outputs/apk/<变体>/…）；依赖：fcmImplementation firebase-messaging，jpushImplementation jpush 6.3.1 + jcore 5.6.0；manifest 占位符 JPUSH_PKGNAME / JPUSH_APPKEY / JPUSH_CHANNEL（AppKey 来自 local.properties 的 JPUSH_APPKEY）。不改构建脚本、不加依赖。
- 现状：androidApp/src/main/kotlin/com/echinese/app/platform/FcmPushService.kt、EchineseMessagingService.kt（引用 firebase）在 main；MainActivity.kt:85 直接 new FcmPushService；FCM 的 service 声明在 src/main/AndroidManifest.xml
- ① 挪：两个 FCM 文件挪到 androidApp/src/fcm/kotlin/com/echinese/app/push/，FCM service 声明挪到 androidApp/src/fcm/AndroidManifest.xml；FcmPushService.provider = "fcm"
- ② 新：androidApp/src/jpush/kotlin/com/echinese/app/push/：JPushService（PushService，provider = "jpush"）——token() = JPushInterface.getRegistrationID（为空时等 onRegister 回调）；tokenChanges 在注册成功 / 变化时发；messages：自定义消息（onMessage）的 extras 与通知的 extras 都转成 Map（type / title / body / route，与 shell parsePushMessage 一致）；requestPermission：Android 13+ POST_NOTIFICATIONS。接收器：继承 JPushMessageService 的类（以极光官方 Android 集成文档为准，注册在 androidApp/src/jpush/AndroidManifest.xml）；用户点通知 → 用 extras 里的 route 打开 MainActivity 并交给现有深链处理（shell links）
- ③ 合规初始化：极光要求用户同意隐私政策后才开始采集——App 里调用 JCollectionAuth.setAuth(context, true) 再 JPushInterface.init；本卡先在应用启动时调用（测试包），并在代码注释标明上线前要接隐私同意弹窗；debug 包 setDebugMode(true)
- ④ 两个变体各提供 fun createPushService(activity: ComponentActivity): PushService（同包同名），MainActivity 改为调用它；AppGraph 登记设备时调 registerPushToken(token, platform, push.provider)
- ⑤ 未配置 JPUSH_APPKEY（为空）时 JPushService.token() 返回 null、不 init（与 FCM 没参数时的行为一致）
- ⑥ 构建两个变体都要过：在工作区先默认（fcm）跑六项，再用 PUSH_PROVIDER=jpush 环境变量跑 ./gradlew :androidApp:assembleDebug :androidApp:assembleRelease（工作区没有 local.properties，环境变量生效）

## 允许修改的路径

- 允许：`androidApp/src/main/kotlin/com/echinese/app/**`
- 允许：`androidApp/src/test/kotlin/com/echinese/app/**`
- 允许：`androidApp/src/main/**`
- 允许：`androidApp/src/fcm/**`
- 允许：`androidApp/src/jpush/**`
- 允许：`androidApp/src/test/**`
- 允许：`shell/src/commonMain/kotlin/com/echinese/shell/AppGraph.kt`
- 允许：`shell/src/commonTest/**`
- 允许删除注册行：本卡是重构卡，可以删除 / 改写 `shell/.../Plugins.kt` 已有的注册行（scope S3 对本卡关闭）
- 禁止：`**/build.gradle.kts`、`settings.gradle.kts`、`gradle/**`、`build-logic/**`、`.ds/**`、其他模块
- 其余路径一律不动。

## 要求

1. ①–⑥
2. 单测：极光消息 extras → Map 的转换；未配置 AppKey 时 token 为 null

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
5. `./ci.sh scope PU-1` → 期望退出码 0

## 交付物

- 改动文件清单（新增 / 修改 / 删除）
- 每条检查的命令与退出码
- 截图文件路径（UI 任务）
- 未完成项、阻塞原因、需要决策的点；所做的假设

## 额外说明

- 任务书有矛盾或需要越界修改时，停下来报告，不要自行扩大范围。
- 不要提交 git，不要修改其他任务的文件。
