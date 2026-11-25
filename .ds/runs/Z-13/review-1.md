# 评审意见 Z-13 第 1 轮

结论：退回
A 类 0 条 / B 类 1 条 / C 类 0 条

designsystem 部分（Toast onClick、箭头、toast_clickable 截图、交互测试）完成，门禁 0。App 接线执行者停下报告：PushToast 没有 route 字段，AppGraph.kt 不在允许路径。判断正确，问题在卡。

## B 类

| # | 问题 | 已做 | 执行者要做什么 |
|---|---|---|---|
| B1 | 卡说 route 已解析可用，但 AppGraph 构造 PushToast 时丢了 | AppGraph.kt 加入允许路径，卡已更新 | 按你报告的最小改法完成接线与单测 |

## 退回消息

卡已更新（B 类，不是你的问题）：shell/.../AppGraph.kt 已加入允许路径。
1. PushToast 加 val route: String? = null；collector 构造 PushToast 时传 message.route。
2. App.kt 前台推送 Toast：onClick = toast.route?.let { r -> graph.links.route(r)?.let { target -> { graph.nav.go(target) } } }（解析不了就不传 onClick）。
3. 单测（shell/src/commonTest）：route 能解析 → 可点并导航；route 为空或解析失败 → 不可点。
改完照旧跑 ./ci.sh rules/build/test/lint/shot :core:designsystem Z-13/scope Z-13，贴真实退出码；报告格式不变。
