# 评审意见 RB-1 第 1 轮

结论：退回（卡的缺口，Claude 已补）
A 类 0 条 / B 类 3 条 / C 类 0 条

门禁 6 项全 0。已完成部分（③ 导航恢复、④ 视频 ticker / 录音 / HLS 取消 / LessonScreen、② scope + SqlDriver）质量好，执行者在越界处正确停下、撤回半成品。

## B 类（卡缺口，已改卡与契约）
| # | 阻塞 | 处理 |
|---|---|---|
| B1 | ① 推送工厂在 androidApp/src/fcm、jpush，不在允许路径 | 卡已放开这两个目录 |
| B2 | ② HttpClient 无关闭入口 | 契约已加 AuthApi / LearnContentApi / LearnProgressApi 的默认 close()；卡放开 core/data net、learn |
| B3 | ④ LessonSession / LessonRuntime 是只读精确路径 | 卡已逐个放开这两个文件；方案定为 ATOMIC + NonCancellable，不改作用域归属 |

## 退回消息
卡 RB-1 已补 ⑥（docs/tasks/RB-1.md），工作区已变基到最新 main（含契约 close()）。请在现有改动上继续：

1. ① 做完：AppGraph 进程级（EchineseApp 持有），推送工厂改为 Context + 当前 Activity 绑定（androidApp/src/fcm/**、jpush/** 已放开）。
2. ② 做完：core/data 的 HttpAuthApi / HttpLearnContentApi / HttpLearnProgressApi override close() 关闭 client；LearnCourseContent、LearnReporting 转发；AppGraph.close() 调用。补测试：close 后 client 已关闭（MockEngine 的 client 关闭可断言）。
3. ④ 最后一项：LessonSession.kt 的最后 record("complete") 改为 `scope.launch(start = CoroutineStart.ATOMIC) { withContext(NonCancellable) { … } }`，不改作用域归属；补测试：启动写入后立刻取消作用域，记录仍写入。
4. 重跑六项 + 两个推送变体 assembleDebug。Claude 会在真机上验证：改系统字号 / 语言触发 Activity 重建后，后台任务只有一份、导航停在原页面。
