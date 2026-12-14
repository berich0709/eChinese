# 评审意见 RB-1 第 2 轮（真机）

结论：通过
A 类 0 条 / B 类 0 条 / C 类 0 条

门禁 6 项全 0。AppGraph 改由 EchineseApp 创建（MainActivity 不再构造）；推送服务改 Context + 当前 Activity 绑定；三个 HttpClient 可关闭；课时完成写入 ATOMIC + NonCancellable。

真机（OPPO，已登录预发测试账号）：在「我的 → 设置」二级页 → 回桌面 → 以 App 身份 kill -9 结束进程（pid 26843 → 无）→ 重新打开（新 pid 10234）→ **仍停在设置页**（修复前会被切回学习 Tab 并清空返回栈，P1-14）。学习页正常，无崩溃。
