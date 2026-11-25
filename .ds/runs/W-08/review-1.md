# 评审意见 W-08 第 1 轮

结论：通过
A 类 0 条 / B 类 2 条 / C 类 0 条

门禁 gate-1.md 全部 0；整机截图 37/37 与 main（W-05 合并后）逐字节一致。删旧容器 Repositories 与 Course / Paper / 旧 Learning / Download 接口、旧实现、旧 Mock、Outbox / LearningEvent / ProgressOverlay / Download 表；2.sqm 迁移 + 升级测试；引导改看学习记录（hasAttempts）。+317 / -5,642。

## B 类（卡没覆盖到的路径，交 W-06 由 Claude 收口）

| # | 问题 | 处理 |
|---|---|---|
| B1 | engine 测试夹具仍用 mockRepositories(...).papers / MockLearningRepository，engine 测试路径不在本卡允许范围 → 执行者保留兼容壳 | W-06 改引擎夹具到 samplePaper(...) 后删兼容壳 |
| B2 | api/Remote.kt（ContentApi / SyncApi）已无人用，但在只读路径；License.sq 只有表测试在读 | W-06 删 Remote.kt；License.sq 随权益实现决定（记需求池） |

## 执行者的假设（认可）

- ContentBlob 表仍被新内容缓存使用 → 只删旧 kind 行，不删表：认可。
- Outbox 表无读写者 → 删：认可。
- LessonResumeStore 随 Repositories.kt 搬到 RepositoriesV2.kt；StudyRepository.hasAttempts() 新增（默认 false）：认可。
- 2.sqm 按现网 schema 2 → 3，幂等：认可。

## 退回消息

（无）
