# 评审意见 XLG-CC-3 第 1 轮

结论：退回（一处回归，卡缺口）
A 类 0 条 / B 类 1 条 / C 类 0 条

门禁 6 项全 0。composite_card 截图（讲解文字 + 字词卡「你 nǐ kamu」+ 图片）一屏纵向显示，效果好；步数 = 卡数 + 题数单测通过。卡内混入作答组件时讲解合并、作答各自成步——接受（后端编辑器本身不允许，只是保护历史数据）。

## B 类
| # | 问题 | 处理 |
|---|---|---|
| B1 | 完成页「本课学到的词」由 feature/learn 的 LessonWords.kt 只从 word_card 取，讲解卡改成 composite_card 后后端课的生词会丢 | 卡补 ②b，放开 LessonWords.kt |

## 退回消息
卡 XLG-CC-3 已补 ②b 并放开 feature/learn 的 LessonWords.kt（工作区已变基到最新 main）。请让「本课学到的词」同时读取 composite_card 里的 entry 块（与 word_card 去重），补单测，重跑六项。其余不改。
