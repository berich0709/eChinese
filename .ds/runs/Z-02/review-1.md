# 评审意见 Z-02 第 1 轮

结论：退回
A 类 0 条 / B 类 1 条 / C 类 0 条

门禁 gate-1.md 全部 0。实现按卡完成；问题出在卡给的布局：Chip 放副标题右侧后，印尼语「Lihat laporan」把副标题挤成「Terakhir 138 poin …」，日期没了（执行者报告里已指出）。

## A 类（执行者修）

（无）

## B 类（Claude 修，卡/契约）

| # | 问题 | 已做 | 执行者要做什么 |
|---|---|---|---|
| B1 | 卡要求 Chip 放在副标题与 ChevR 之间，390dp 下印尼语挤掉副标题日期 | 卡改为：标签缩短为 Laporan / Report / 报告；副标题 maxLines = 2 | 按新版改文案与副标题行数，重录 prep_home |

## C 类

（无）

## 退回消息

返工（第 1 轮，B 类：卡的布局要求有问题，不是你的错）：
1. `exam.prep.mock_report` 三语改短：Laporan / Report / 报告。
2. MockRow 副标题（mockSubtitle）允许两行：maxLines = 2，overflow Ellipsis；Chip 仍在副标题右侧、ChevR 左侧，垂直居中。
3. 重录 prep_home 截图，确认印尼语下副标题「Terakhir 138 poin · 20 Nov Jum」完整可见。
改完照旧跑 ./ci.sh rules/build/test/lint/shot/scope Z-02，贴真实退出码；报告仍按 ## 结论 / ## 改动 / ## 检查 / ## 未完成 / ## 假设。
