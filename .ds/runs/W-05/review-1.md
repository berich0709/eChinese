# 评审意见 W-05 第 1 轮

结论：通过
A 类 0 条 / B 类 1 条 / C 类 0 条

门禁 gate-1.md 全部 0；整机截图 37 张与基线一致（快速测试页随页面删除）。g.v2 直接构造：ContentPlayRepository（Lesson / Paper Assembler）、AttemptRecorder、SyllabusLookup、复习按学习记录取题；快速测试旧页删除、引导改去目标页；App 读 g.v2。+269 / -2,544。

## B 类

| # | 问题 | 处理 |
|---|---|---|
| B1 | 新手引导仍用旧本机进度 localProgress 判断老用户；QuickCheckLoginGate 已无引用但不在本卡路径 | 已补进 W-08 卡（改看学习记录后删除二者） |

## 执行者的假设（认可）

- 字考点无释义 → 取以该字开头最短词的释义；多读音用「 / 」：认可。
- add_word 取事件 knowledge 第一个考点收藏：认可。
- 复习上限 dailyMinutes / 2，与今日计划一致：认可。

## 退回消息

（无）
