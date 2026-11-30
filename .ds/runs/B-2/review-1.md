# 评审意见 B-2 第 1 轮

结论：退回
A 类 0 条 / B 类 1 条 / C 类 0 条

执行者发现 BookTemplate 缺搜索框、自定义主体、可选底栏，且卡没放开该文件，停下报告——正确，问题在卡。

## B 类
| # | 问题 | 已做 | 执行者要做什么 |
|---|---|---|---|
| B1 | 卡没放开 BookTemplate.kt，模板缺槽位 | 已放开 components/shelf/BookTemplate.kt 与 designsystem jvmTest | 按卡第 1 条扩展模板（只加可选参数），再做四本书 |

## 退回消息

卡已更新（B 类）：允许修改 core/designsystem/src/commonMain/kotlin/com/echinese/core/designsystem/components/shelf/BookTemplate.kt（及 core/designsystem/src/jvmTest/**）。给 BookTemplate 加可选参数：顶部搜索框槽位、自定义主体（替代列表）、底部「练这些」可选；书名头可公开为 BookHeader。B-1 现有调用保持不变。然后按卡完成四本书与旧探索 Tab 下线。跑六项检查贴真实退出码；报告格式不变。
