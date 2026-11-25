# 评审意见 Y-06 第 1 轮

结论：通过
A 类 0 条 / B 类 2 条 / C 类 1 条

门禁 gate-1.md 全部 0；Release 2.7 MB。FcmPushService 手动初始化（参数为空即关闭）、EchineseMessagingService、token 登记去重、前台数据消息转 Toast、Android 13+ 权限只问一次；单测用假网关不碰真实 Firebase。

## B 类

| # | 问题 | 处理 |
|---|---|---|
| B1 | 契约 PushService 没有 token 变化流，执行者给 AppGraph 加了 pushTokenChanges 参数 | Claude 合并后把 tokenChanges 加进契约，去掉 AppGraph 额外参数（C1） |
| B2 | 带 route 的推送点击跳转：designsystem Toast 不能点击 | 记需求池 24：Toast 加可选点击，或改为应用内横幅 |

## 未验证

- 真实 FCM：需要产品负责人提供 Firebase 参数后真机联调。

## 退回消息

（无）
