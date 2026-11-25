# 评审意见 W-01 第 1 轮

结论：通过
A 类 0 条 / B 类 1 条 / C 类 0 条

门禁 gate-1.md 全部 0；整机截图 38/38 与基线一致。删除 83 个文件、-9,302 行，新增 104 行（补等价测试、PaperEntry 合并）。

## B 类

| # | 问题 | 处理 |
|---|---|---|
| B1 | 卡没列 tools/（拼音表 PinyinChartEntry）的去留；执行者随 PracticeToolsSlot 一起删了 | 认可（已无入口）。拼音表是否回到练习首页，记需求池 23 |

## 执行者的假设（认可）

- PracticeHomeStrings 前缀改为 practice.（承接 practice.tab）：认可。
- PaperEntry 只保留新试卷路径；写记录失败时留在作答页：认可，失败提示放 W-04。
- ReviewEntry 已无入口、ProfileDebugPanel 不可达、GoalScreen 只剩测试：交给 W-04 / W-05 决定删或接入。

## 退回消息

（无）
