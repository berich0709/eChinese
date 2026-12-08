# 评审意见 PU-2 第 1 轮

结论：通过
A 类 0 条 / B 类 0 条 / C 类 1 条

门禁 6 项全 0（Claude 独立运行，全量）。根因定位准确：SDK 按 jpush_notification_icon 找图标，找不到回退应用图标为 0，在 onNotifyMessageArrived 之前 return，所以通知栏和前台提示都丢。补了图标、FCM 默认图标、设备 ID 调试日志。真机复测由 Claude 合并后做。

## C 类
| # | 问题 | 处理 |
|---|---|---|
| C1 | FcmPushServiceTest 在 src/test 下，jpush 变体编译单测会失败 | 后续小卡挪到 src/testFcm |
