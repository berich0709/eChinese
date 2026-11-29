# 评审意见 RV-04 第 1 轮

结论：退回
A 类 0 条 / B 类 1 条 / C 类 0 条

首页改版其余部分完成（头部 ⇄、继续学习、今天第三段按目的与考期过滤、课行环节图标、分数小入口）。复习节点未做：ReviewItemSource 只在 shell 持有，卡没放开 Plugins.kt——执行者停下报告正确，问题在卡。

## B 类
| # | 问题 | 已做 | 执行者要做什么 |
|---|---|---|---|
| B1 | 卡没给复习节点的数据接线路径 | 卡已放开 shell/.../Plugins.kt（只改 StudyTab 注册行），按你的方案 1 | StudyTab 加 reviewItems: ReviewItemSource；注册行传 g.reviewItems；做复习节点 + 显示条件单测 + 更新截图 |

## 退回消息

卡已更新（B 类）：采用你的方案 1。允许修改 shell/src/commonMain/kotlin/com/echinese/shell/Plugins.kt 里的 StudyTab 注册行（只改这一行，传 g.reviewItems）。StudyTab 增加 reviewItems: ReviewItemSource 参数；StudyHomeModel 用 itemIds("due") + itemIds("wrong") 去重后计数，>0 时在当前单元课列表末尾显示「复习 n 题」节点，点 → Route.ReviewRoute("due")；补显示条件单测（0 不显示 / >0 显示 / due 与 wrong 重叠去重），更新 study_home 截图（夹具里放几道到期题让节点出现）。其余已完成部分不要动。改完照旧跑六项检查并贴真实退出码；报告格式不变。
