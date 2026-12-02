# AU-1 网络层与 HttpAuthApi：Cookie 凭证、可信 Origin、错误映射

- 里程碑：M18
- 执行：DeepSeek
- 模块：`:core:data`（包 `net`）
- 前置：Z-1

## 目标

在 core:data 新建 net/ 包：一个 HttpClient 工厂 + HttpAuthApi（实现 AuthApi 的邮箱方法），按 sop/22 的后端实测行为收发。

## 背景与约束

- 开始前先读：`AGENTS.md`、`core/data/README.md`、样板代码（插件看 S-03，组件看 S-01，引擎看 S-02）。
- 颜色、圆角、字号只从 `LocalTokens` 取；界面文案只从 `LocalStrings` 取；不写任何硬编码颜色和中文/印尼文字符串。
- 不新增依赖；不修改任何构建脚本；不修改 `.ds/readonly.txt` 里登记的接口文件。
- 邮箱登录接入自有后端：docs/sop/22-邮箱登录接入.md（必读，含后端实测的请求 / 响应 / 错误格式）。后端代码不改。契约已由 Claude 加好（只读）：core/data api/Api.kt 的 AuthApi 邮箱方法（signInEmail / signUpEmail / currentSession / signOut / requestPasswordReset / deleteAccount）、AuthError、AuthException、ApiConfig；core/model account/Account.kt 的 Session.email / expiresAtMs 与 accessToken 的约定（存 Cookie 的「名=值」）；依赖 ktor-client-core / content-negotiation / kotlinx-json（commonMain）、okhttp（androidMain、jvmMain）、ktor-client-mock（commonTest）；BuildConfig.API_BASE_URL / API_ORIGIN。不新增依赖，不改构建脚本。
- HttpClient：Ktor + ContentNegotiation(json，ignoreUnknownKeys)；默认 15 秒超时；引擎由调用方传入（生产 OkHttp、单测 MockEngine），工厂签名例：fun apiClient(config: ApiConfig, engine: HttpClientEngine): HttpClient
- Cookie：登录 / 注册响应里取 Set-Cookie 中名字为 learn.session_token 或 __Secure-learn.session_token 的那一项，存成「名=值」放进 Session.accessToken；之后带凭证的请求加 Cookie 头。不要用 Ktor 的 HttpCookies 插件的内存存储（进程重启会丢）
- Origin：所有非 GET 请求加 Origin: config.origin（为空就不加）
- 响应映射：sign-in / sign-up 的 user → Session(userId = user.id, displayName = user.name, email = user.email, accessToken = 「名=值」)；get-session 的 session.expiresAt（ISO 8601）→ expiresAtMs，返回 null 表示失效；deletion-request 返回 dueAt
- 错误映射：/v1/auth/* 的 {code,message}：INVALID_EMAIL_OR_PASSWORD → InvalidCredentials；USER_ALREADY_EXISTS / USER_ALREADY_EXISTS_USE_ANOTHER_EMAIL → EmailTaken；PASSWORD_TOO_SHORT / PASSWORD_TOO_LONG → WeakPassword；INVALID_EMAIL → InvalidEmail；其余 → Server(code)。Problem Details 的 code：invalid_current_password → WrongCurrentPassword；unauthenticated / account_disabled → Unauthenticated；HTTP 429 → TooFrequent；IO 异常 / 超时 → Network
- 日志：不打印 Cookie、密码、邮箱全文

## 允许修改的路径

- 允许：`core/data/src/commonMain/kotlin/com/echinese/core/data/net/**`
- 允许：`core/data/src/commonTest/kotlin/com/echinese/core/data/net/**`
- 允许：`core/data/src/commonMain/kotlin/com/echinese/core/data/net/**`
- 允许：`core/data/src/commonTest/kotlin/com/echinese/core/data/net/**`
- 禁止：`**/build.gradle.kts`、`settings.gradle.kts`、`gradle/**`、`build-logic/**`、`.ds/**`、其他模块
- 其余路径一律不动。

## 要求

1. net/ApiClient.kt、net/HttpAuthApi.kt（及需要的 DTO）
2. MockEngine 单测：sign-up / sign-in 成功取 Cookie、续期返回 null、带 Cookie 与 Origin、每种错误映射、网络异常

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
5. `./ci.sh scope AU-1` → 期望退出码 0

## 交付物

- 改动文件清单（新增 / 修改 / 删除）
- 每条检查的命令与退出码
- 截图文件路径（UI 任务）
- 未完成项、阻塞原因、需要决策的点；所做的假设

## 额外说明

- 任务书有矛盾或需要越界修改时，停下来报告，不要自行扩大范围。
- 不要提交 git，不要修改其他任务的文件。
