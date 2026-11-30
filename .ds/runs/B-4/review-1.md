# 评审意见 B-4 第 1 轮

结论：退回
A 类 0 条 / B 类 2 条 / C 类 0 条

课程表首页、印章完成页、teaser 回退完成。两处都是卡的问题，执行者停下报告正确。

## B 类
| # | 问题 | 已做 | 执行者要做什么 |
|---|---|---|---|
| B1 | 选修课没有契约 | 卡已改：选修课移到 C 阶段 | 不用做 |
| B2 | ReviewShotTest 不在允许路径 | 已放开 feature/practice/src/jvmTest/** | 给该测试的 Strings 补上 LessonDoneStrings |

## 退回消息

卡已更新（B 类）：① 选修课不在本卡范围（移到 C 阶段），不用做；② feature/practice/src/jvmTest/** 已放开，请给 ReviewShotTest 的 Strings 列表补上 LessonDoneStrings，确认 review_done.png 不再显示键名。其余已完成部分不要动。改完照旧跑六项检查并贴真实退出码；报告格式不变。
