# 评审意见 XLG-CC-6 第 1 轮

结论：退回（契约缺口，Claude 已补）
A 类 0 条 / B 类 1 条 / C 类 0 条

门禁 6 项全 0。已完成：① 提示（按需逐条展开，考试隐藏，hint_used 事件）；③ 选项反馈（单选 / 多选 / 判断答后显示）；② 限选与未选满禁用检查。执行者正确停在契约边界。

## B 类
| # | 阻塞 | 处理 |
|---|---|---|
| B1 | 检查按钮「还要选 N 项」需要插件向引擎报告还差几项，StepPlugin 没有这个接口 | 契约已加 StepPlugin.pendingCheckCount(payload, response): Int?（默认 null），卡补 ②b |

## 退回消息
卡 XLG-CC-6 已补 ②b，工作区已变基到最新 main（含新契约 StepPlugin.pendingCheckCount）。请按你报告里的方案做：引擎用 pendingCheckCount 决定检查按钮（> 0 显示「还要选 N 项」并禁用，canCheck 同步受限），multi_choice 实现它并在未选满时上报部分作答。补截图「多选还差 1 项」与单测，重跑六项。
