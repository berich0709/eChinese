# 评审意见 Z-2 第 1 轮

结论：退回
A 类 0 条 / B 类 1 条 / C 类 0 条

1、3、4、5 完成，门禁通过。第 2 项 UI 部分卡在查词面板目录没放开——卡漏放，执行者停下正确。

## B 类
| # | 问题 | 已做 | 执行者要做什么 |
|---|---|---|---|
| B1 | engine/step stem/lookup 不在允许路径 | 已放开 engine/step/src/commonMain/…/stem/lookup/** 及其测试 | 按你报告里的最小改法完成第 2 项 |

## 退回消息

卡已更新（B 类）：已放开 engine/step/src/commonMain/kotlin/com/echinese/engine/step/stem/lookup/**（及 engine/step 的 commonTest、jvmTest）。按你报告里的 4 步最小改法完成第 2 项（pointId 为 null 不显示按钮、add_word 事件带 pointId、AttemptRecorder 落库、长按查词直接 setFavorite），补单测。其余已完成部分不要动。跑六项检查并贴真实退出码，额外跑全量 ./ci.sh test。
