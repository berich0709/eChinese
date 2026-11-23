# 评审意见 Z-07 第 1 轮

结论：通过
A 类 0 条 / B 类 0 条 / C 类 0 条

门禁 gate-1.md 全部 0。LessonHost.event 转发到 session.event；AppGraph 注入 v2.speech；单测 4 条（票据路径、assessmentId 优先、Preview 不调用、换题后票据清空）。

## 执行者的假设（认可）

- 多补一条「assessmentId 优先」用例：认可，保留。
- 测试用 single_choice + remote 判分模拟待出分路径（不依赖 interactions:speaking）：认可。

## 退回消息

（无）
