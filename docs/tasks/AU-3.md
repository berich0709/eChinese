# AU-3 调试包连预发服务器：信任自签名证书、预发地址配置

- 里程碑：M18
- 执行：DeepSeek
- 模块：`:androidApp`
- 前置：Z-2

## 目标

调试包（applicationIdSuffix .v2dev）能连预发服务器 https://14.103.84.225 做邮箱开户（sign-up）、登录；正式包不放开任何证书。

## 背景与约束

- 开始前先读：`AGENTS.md`、`androidApp/README.md`、样板代码（插件看 S-03，组件看 S-01，引擎看 S-02）。
- 颜色、圆角、字号只从 `LocalTokens` 取；界面文案只从 `LocalStrings` 取；不写任何硬编码颜色和中文/印尼文字符串。
- 不新增依赖；不修改任何构建脚本；不修改 `.ds/readonly.txt` 里登记的接口文件。
- 邮箱登录接入自有后端：docs/sop/22-邮箱登录接入.md（必读，含后端实测的请求 / 响应 / 错误格式）。后端代码不改。契约已由 Claude 加好（只读）：core/data api/Api.kt 的 AuthApi 邮箱方法（signInEmail / signUpEmail / currentSession / signOut / requestPasswordReset / deleteAccount）、AuthError、AuthException、ApiConfig；core/model account/Account.kt 的 Session.email / expiresAtMs 与 accessToken 的约定（存 Cookie 的「名=值」）；依赖 ktor-client-core / content-negotiation / kotlinx-json（commonMain）、okhttp（androidMain、jvmMain）、ktor-client-mock（commonTest）；BuildConfig.API_BASE_URL / API_ORIGIN。不新增依赖，不改构建脚本。
- 预发服务器：https://14.103.84.225（自签名证书，CN 与 SAN 都是 IP 14.103.84.225，有效期到 2029-02-12）。Claude 已用 curl 实测：Origin 用 https://14.103.84.225 时 sign-up、登录、/v1/me、续期、注销全部成功，服务器不用改
- 证书：用 `echo | openssl s_client -connect 14.103.84.225:443 -servername 14.103.84.225 2>/dev/null | openssl x509 -outform PEM` 取出，存为 androidApp/src/debug/res/raw/staging_ca.pem（公钥证书，可以进仓库）
- androidApp/src/debug/res/xml/network_security_config.xml（AU-2 已建，现在只放开明文 http）：加 <domain-config> 针对 14.103.84.225，trust-anchors 用 @raw/staging_ca 加 system；保留现有的明文 http 放开（本机联调还要用）。main / release 不动
- OkHttp 走系统的 network security config，一般不用改代码；如果发现 Ktor OkHttp 引擎不认，停下报告
- local.properties 不进仓库：在 docs/sop/22-邮箱登录接入.md 末尾加一节「连预发服务器」：API_BASE_URL=https://14.103.84.225、API_ORIGIN=https://14.103.84.225

## 允许修改的路径

- 允许：`androidApp/src/main/kotlin/com/echinese/app/**`
- 允许：`androidApp/src/test/kotlin/com/echinese/app/**`
- 允许：`androidApp/src/debug/**`
- 允许：`docs/sop/22-邮箱登录接入.md`
- 禁止：`**/build.gradle.kts`、`settings.gradle.kts`、`gradle/**`、`build-logic/**`、`.ds/**`、其他模块
- 其余路径一律不动。

## 要求

1. 证书文件 + debug network security config + sop/22 补一节
2. 单测或 Android 构建检查：debug 合并后的 manifest 引用 network_security_config；release 不引用

## 验收标准

- [ ] ./ci.sh 六项 0
- [ ] ./ci.sh build 含 Android debug 与 release
- [ ] 改动只在「允许修改的路径」内
- [ ] 不新增依赖

## 必须运行的检查

按顺序执行，记录真实退出码；跑不了就写明原因，不要跳过。

1. `./ci.sh rules` → 期望退出码 0
2. `./ci.sh build :androidApp` → 期望退出码 0
3. `./ci.sh test :androidApp` → 期望退出码 0
4. `./ci.sh lint :androidApp` → 期望退出码 0
5. `./ci.sh scope AU-3` → 期望退出码 0

## 交付物

- 改动文件清单（新增 / 修改 / 删除）
- 每条检查的命令与退出码
- 截图文件路径（UI 任务）
- 未完成项、阻塞原因、需要决策的点；所做的假设

## 额外说明

- 任务书有矛盾或需要越界修改时，停下来报告，不要自行扩大范围。
- 不要提交 git，不要修改其他任务的文件。
