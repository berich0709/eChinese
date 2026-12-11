# 评审意见 PF-3 第 2 轮

结论：通过
A 类 0 条 / B 类 0 条 / C 类 1 条

门禁 6 项全 0。B1 已改：InkWritingLoader 加 backdrop 参数，四处叠加都有不透明底板。课时加载叠加（lesson_loading_ink.png）干净；学习页叠加（study_home_loading_ink.png）底板盖住了骨架，不再透出。

## C 类
| # | 问题 | 处理 |
|---|---|---|
| C1 | 学习页底板与骨架卡片同色、无描边，压在两行骨架之间时边界不明显 | 后续视觉打磨时给底板加 1dp colors.line 描边；此状态只在首次下载新课 / 慢网时出现 |
