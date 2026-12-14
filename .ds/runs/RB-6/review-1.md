# 评审意见 RB-6 第 1 轮

结论：通过
A 类 0 条 / B 类 0 条 / C 类 3 条

门禁 6 项全 0（另全量 build / test / lint 0）。ContentCache 按 (kind, id) 查询、启动后台淘汰旧版本；LocalStudyRepository / VersionedCache / ContentCache / StudyVideoPositions 读写在注入调度器上；只有学习键变化才通知学习仓库，批量写合并通知；续播改非学习键、15 秒一次。

真机（OPPO，调试包，连预发）：冷启动 787ms，学习页内容 211ms（与 PF-1 后一致，无回退），无崩溃。帧统计在调试包上噪声太大（未开代码压缩、未 AOT），不作为结论；性能结论放到正式包上再测。

## C 类（后续）
| # | 问题 | 处理 |
|---|---|---|
| C1 | CachedAppConfig、CachedUiStrings、PersistentAccountRepository、DbSettingsRepository、DbOnboardingStore 仍有主线程同步读库 | 后续卡：同样注入调度器 |
| C2 | 续播位置 key 从 study.video_position/ 改为 video.position/，旧位置不迁移 | 现在没有线上用户，可接受 |
| C3 | 正式包（release、AOT 后）上的帧率与 StrictMode 验证 | 正式包出来后做 |
