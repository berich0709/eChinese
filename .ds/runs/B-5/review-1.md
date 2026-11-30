# 评审意见 B-5 第 1 轮

结论：通过
A 类 0 条 / B 类 0 条 / C 类 4 条

门禁 6 项全 0（Claude 独立运行，全量）。me_home：头部、学习足迹（三数字 + 14 天日历 + 周报）、我的学习组、兑换码 / 联系老师 / 设置；settings：学习、AI、提醒、离线与存储、外观等组，开关读写 UserSettings，与 sop/19 一致。

## C 类（进 M17 收尾卡）
| # | 问题 | 处理 |
|---|---|---|
| C1 | 头部右上角设置图标用了 Grid（没有齿轮图标） | 收尾卡：designsystem 加齿轮图标 |
| C2 | 成绩单与证书暂跳 ScoreRoute | 收尾卡或 C 阶段：成绩单页（模考记录 + 证书） |
| C3 | 隐私政策 / 用户协议没有 URL 字段，整行隐藏 | Claude 契约：AppConfig.support 加 privacyUrl / termsUrl |
| C4 | 登录方式按 userId 前缀推断 | 等后端 Session 带 provider 字段 |
