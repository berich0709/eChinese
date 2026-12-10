# 评审意见 PF-1 第 1 轮（真机）

结论：退回
A 类 1 条 / B 类 0 条 / C 类 0 条

门禁 6 项全 0。真机（OPPO，连预发，覆盖安装，已有缓存）点学习页的 EchinesePerf：

```
23:31:45.866 outline cr_svfjs1j13l0v local 5ms
23:31:48.082 catalog cr_svfjs1j13l0v network 2214ms
23:31:48.092 outline cr_svfjs1j13l0v memory 2225ms
23:31:48.329 learn frame=0ms content=2581ms
23:31:48.829 catalog list refresh 2968ms
```

框架 0ms 立即出现，这一点好了；**但内容仍等了 2.6 秒**。本地缓存 5ms 就读到了，第二次 outline 却「memory 2225ms」——它在等后台校验：后台校验在 `catalog.withCourseLock(courseId)` 里调用 `metaForLocked(courseId, refresh = true)` → `remote.catalogCourse()`（网络 2.2 秒），前台读同一门课时排在这把锁后面（或排在 CachedCourseRepository 同一 key 的 in-flight 请求后面）。这违反了卡 ③④：「有缓存立即返回」「网络请求移出锁」。

## 退回消息
真机证据见上（学习页内容 2581ms，本地缓存 5ms 就有了）。请修：

1. 前台读取**绝不等后台校验**：CachedCourseRepository 有缓存时立即返回，不要和正在进行的后台校验共用 single-flight / 锁。single-flight 只合并「没有缓存、必须走网络」的那种前台请求。
2. LearnCourseContent：`course()` / `lesson()` 不要在 `withCourseLock` 里做 `metaForLocked(refresh = true)` 的网络请求。拆开：先在锁外拿 meta（有本机缓存就用缓存，refresh 放到后台协程做），锁只包住内存表读写与转换；网络回来后再短暂加锁写回。
3. StudyHomeModel 拿课程那一步（courseForLevel → courses()）同样不能等网络（目前看「catalog list refresh」已经在后台，保持）。
4. 补单测复现真机这个情况：本机缓存已有 + 后台校验进行中（远端 catalogCourse 挂起 10 秒虚拟时间）时，再次调用 outline / lesson 在 100ms 内返回；StudyHomeModel 在 100ms 内给出含课程的状态。
5. 重跑六项。Claude 会再装真机看 EchinesePerf 的 content 毫秒数（目标：有缓存时 < 300ms）。
