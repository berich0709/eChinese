# 评审意见 D-1 第 1 轮

结论：退回
A 类 1 条 / B 类 0 条 / C 类 0 条

功能与截图符合卡（目的三项含日常生活、只考级设目标、定级说明与结果页）。门禁全量 test 失败：shell 的 AppFlowShotTest.demoStartsAtWelcomeThenOnboarding 等不到旧流程的文字（AppFlowShotTest.kt:205）。shell/src/jvmTest/** 在本卡允许范围内。

四个决策点：1 kv 键放 feature:account 可以；2 结果页按 sop/19 删掉分数与计划，同意；3 Mock 定级级别取 Goal.level，可以；4「换一门课」打开课程目录，可以。

## A 类
| # | 问题 | 执行者要做什么 |
|---|---|---|
| A1 | 新流程打断了 shell 的首次启动流程截图测试 | 跑 ./ci.sh test :shell，把 demoStartsAtWelcomeThenOnboarding 按新流程（欢迎 → 学习目的 → …）更新等待的文字与步骤 |

## 退回消息

A 类：门禁全量 test 失败在 shell/src/jvmTest/kotlin/com/echinese/shell/AppFlowShotTest.kt 的 demoStartsAtWelcomeThenOnboarding（:205 等不到旧流程文字）。该路径在本卡允许范围内，请按新的首次使用流程更新这个测试，并额外跑 ./ci.sh test :shell 贴真实退出码。四个决策点都按你的做法，不用改。其余已完成部分不要动。
