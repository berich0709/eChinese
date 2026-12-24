# 评审意见 XLG-FX-9 第 1 轮

结论：通过
A 类 0 条 / B 类 0 条 / C 类 0 条

门禁 5 项全 0（gate-1.md）。JVM Compose 测试 4 条（真实 LessonEntry + NavHost）：保存并退出、打断退出过渡、走完完成页、错题重做中途退出，推进 3 秒后探针 disposed=1、登记清零。

## 真机（OPPO，debug 包，12-18 03:20）
课时 → 保存并退出，连做 4 轮，EchinesePerf 日志每轮都是 register(1) → unregister(0)；最后系统返回 backOrExit 时登记为 0，回到学习页。没有累积，课时页组合离开后释放。

FX-6 评审 C1（修复前 3 秒后仍失灵）在当前代码上不复现，结案。日志保留在 debug 包，以后返回键问题可直接用它定位。
