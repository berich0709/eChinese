# 评审意见 Z-01 第 1 轮

结论：通过
A 类 0 条 / B 类 0 条 / C 类 0 条

门禁 gate-1.md 全部 0。收藏页改为 favorites → pointsByIds 跨级别；级别标签在收藏页隐藏；practiceEnabled 以「至少找到一道题」计算并进 UiState。截图 points_favorites：低级别「你好」出现、无「HSK 3」标签。

## 执行者的假设（认可）

- practiceEnabled 在 state 流里按当前 rows 前 10 个考点预算一次（每次筛选变化重算）：认可，代价是课程内容查询，量小。
- 收藏页课筛选仍只列目标级别课程里能查到的课：认可（卡里已写明）。

## 退回消息

（无）
