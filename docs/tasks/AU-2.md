# AU-2 邮箱登录接线与界面：登录 / 注册 / 忘记密码、启动续期、退出与注销

- 里程碑：M18
- 执行：DeepSeek
- 模块：`:feature:account`（包 `login`）
- 前置：AU-1

## 目标

API_BASE_URL 配了就走真后端：邮箱登录和注册真实可用，重开 App 保持登录并续期，退出登录和注销账号调后端；没配时一切照旧（Mock）。

## 背景与约束

- 开始前先读：`AGENTS.md`、`feature/account/README.md`、样板代码（插件看 S-03，组件看 S-01，引擎看 S-02）。
- 颜色、圆角、字号只从 `LocalTokens` 取；界面文案只从 `LocalStrings` 取；不写任何硬编码颜色和中文/印尼文字符串。
- 不新增依赖；不修改任何构建脚本；不修改 `.ds/readonly.txt` 里登记的接口文件。
- 邮箱登录接入自有后端：docs/sop/22-邮箱登录接入.md（必读，含后端实测的请求 / 响应 / 错误格式）。后端代码不改。契约已由 Claude 加好（只读）：core/data api/Api.kt 的 AuthApi 邮箱方法（signInEmail / signUpEmail / currentSession / signOut / requestPasswordReset / deleteAccount）、AuthError、AuthException、ApiConfig；core/model account/Account.kt 的 Session.email / expiresAtMs 与 accessToken 的约定（存 Cookie 的「名=值」）；依赖 ktor-client-core / content-negotiation / kotlinx-json（commonMain）、okhttp（androidMain、jvmMain）、ktor-client-mock（commonTest）；BuildConfig.API_BASE_URL / API_ORIGIN。不新增依赖，不改构建脚本。
- 引擎：壳模块看不到 Ktor 类型（core:data 的 Ktor 是 implementation 依赖），所以在 core/data net/ 加 expect fun defaultApiEngine(): HttpClientEngine（androidMain / jvmMain 的 actual 用 OkHttp）和 fun createAuthApi(config: ApiConfig): AuthApi（用 AU-1 的 apiClient + HttpAuthApi），壳只调 createAuthApi，不碰 Ktor
- AppGraph（shell AppGraph.kt:204 现在是 MockAuthApi()）：构造参数加 apiConfig: ApiConfig = ApiConfig()；enabled 时 authApi = createAuthApi(apiConfig)，否则 Mock。androidApp MainActivity 用 BuildConfig.API_BASE_URL / API_ORIGIN 传入
- EmailProvider（feature/account login/providers/EmailProvider.kt，现在是 object Mock）改成 class EmailProvider(authApi: AuthApi)：表单分「登录 / 注册」两种模式（注册多一个昵称字段）；密码最少 12 位（与后端一致）；AuthException 的每种 AuthError 映射到 account.error.* 文案（三语）；「忘记密码」→ requestPasswordReset，成功提示「重置邮件已发送，请在电脑或手机浏览器打开」
- 启动续期：shell App 启动后，若当前会话有 accessToken 且 apiConfig.enabled，调 authApi.currentSession(session)：返回新会话 → repos.account.signIn(新会话)；返回 null → signOut 并 Toast「登录已过期，请重新登录」；抛 Network → 保持不变
- 退出登录（我的 → 设置 → 账号与安全）：先 authApi.signOut(session)（失败忽略）再本地 signOut；注销账号：弹窗输入当前密码 → deleteAccount → 成功后本地登出并提示计划删除日期；WrongCurrentPassword 提示密码不对
- Android 调试包允许明文 http 访问联调地址：androidApp/src/debug/res/xml/network_security_config.xml（cleartextTrafficPermitted=true）+ debug manifest 引用；release 不放开
- 12-02 产品负责人：登录接入后去掉演示的默认登录。① Plugins.authProviders 只留 EmailProvider(g.authApi) 和 GoogleProvider（没配 client id 时它自己隐藏）；删 DemoAccountProvider、PhoneOtpProvider（whatsapp / sms）、OrgAccountProvider 的注册行和不再被引用的文件 / 测试（后端没有这些登录方式，以后接时再加回）② AppGraph（shell AppGraph.kt:147-154）不再默认登录原型用户 Rina（u-demo）：所有模式启动都是未登录（游客学习、需要时去登录页）；feature/profile DemoLogoutLogic.kt 等只为演示账号存在的逻辑删掉，退出登录统一走 AuthApi.signOut + 本地登出 ③ 「我的」页的演示专区（载入 3 周学习记录 / 清空）是学习数据工具，不是登录，保留
- Plugins.kt：authProviders(g) 里 EmailProvider 改为 EmailProvider(g.authApi)

## 允许修改的路径

- 允许：`feature/account/src/commonMain/kotlin/com/echinese/feature/account/login/**`
- 允许：`feature/account/src/commonTest/kotlin/com/echinese/feature/account/login/**`
- 允许：`feature/account/src/jvmTest/kotlin/com/echinese/feature/account/login/**`（截图测试，只能放 jvmTest）
- 允许：`feature/account/screenshots/AU-2/**`（截图测试基准图）
- 允许：`feature/account/src/**`
- 允许：`feature/profile/src/**`
- 允许：`shell/src/**`
- 允许：`shell/src/commonMain/kotlin/com/echinese/shell/Plugins.kt`
- 允许：`androidApp/src/main/kotlin/**`
- 允许：`androidApp/src/debug/**`
- 允许：`core/data/src/commonMain/kotlin/com/echinese/core/data/net/**`
- 允许：`core/data/src/androidMain/kotlin/com/echinese/core/data/net/**`
- 允许：`core/data/src/jvmMain/kotlin/com/echinese/core/data/net/**`
- 允许：`core/data/src/commonTest/kotlin/com/echinese/core/data/net/**`
- 允许删除注册行：本卡是重构卡，可以删除 / 改写 `shell/.../Plugins.kt` 已有的注册行（scope S3 对本卡关闭）
- 禁止：`**/build.gradle.kts`、`settings.gradle.kts`、`gradle/**`、`build-logic/**`、`.ds/**`、其他模块
- 其余路径一律不动。

## 要求

1. 上述接线与界面；去掉演示默认登录
2. 单测：EmailProvider 两种模式与错误映射（假 AuthApi）；启动续期三个分支；启动默认未登录
3. 截图：login_email_signin、login_email_signup_error

## 验收标准

- [ ] 截图：login_email_signin、login_email_signup_error
- [ ] ./ci.sh 六项 0
- [ ] 额外跑全量 ./ci.sh build 与 ./ci.sh test 并贴退出码
- [ ] 改动只在「允许修改的路径」内
- [ ] 不新增依赖

## 必须运行的检查

按顺序执行，记录真实退出码；跑不了就写明原因，不要跳过。

1. `./ci.sh rules` → 期望退出码 0
2. `./ci.sh build :feature:account` → 期望退出码 0
3. `./ci.sh test :feature:account` → 期望退出码 0
4. `./ci.sh lint :feature:account` → 期望退出码 0
5. `./ci.sh shot :feature:account AU-2` → 期望退出码 0，截图输出到 `build/shots/AU-2/`
6. `./ci.sh scope AU-2` → 期望退出码 0

## 交付物

- 改动文件清单（新增 / 修改 / 删除）
- 每条检查的命令与退出码
- 截图文件路径（UI 任务）
- 未完成项、阻塞原因、需要决策的点；所做的假设

## 额外说明

- 任务书有矛盾或需要越界修改时，停下来报告，不要自行扩大范围。
- 不要提交 git，不要修改其他任务的文件。
