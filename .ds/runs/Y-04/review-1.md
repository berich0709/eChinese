# 评审意见 Y-04 第 1 轮

结论：通过
A 类 0 条 / B 类 1 条 / C 类 1 条

门禁 gate-1.md 全部 0，全仓 build/test/lint/size 0。GoogleProvider（enabled 跟随 SocialSignIn.available）、登录页按 enabled 过滤、MockAuthApi、AndroidSocialSignIn（Credential Manager）、shell / Android 接线。截图 login_google：「Lanjutkan dengan Google」在「atau」后第一位。

## B 类

| # | 问题 | 处理 |
|---|---|---|
| B1 | 卡里 MockAuthApi 的路径被我改卡时替换成 mock/content/（多出一层 content 包） | Claude 合并后挪到 core/data mock/（C1） |

## C 类

| # | 内容 | 同类第几次 |
|---|---|---|
| C1 | MockAuthApi 挪包 mock.content → mock | 1 |

## 执行者的假设（认可）

- 无 Play 服务预检（不加依赖），按钮靠 client id 显示、点了无凭据时提示已取消：认可。
- Mock 从 idToken 的 JWT email 取昵称：认可。

## 退回消息

（无）
