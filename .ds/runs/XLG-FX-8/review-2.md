# 评审意见 XLG-FX-8 第 2 轮

结论：退回
A 类 1 条 / B 类 0 条 / C 类 0 条

门禁 6 项全 0（gate-1.md）。真机（OPPO，02:38）已核对通过：③ 断点「从第 2 题继续」+「从头再上一遍」；②b 头图「约 8 分钟 · 本课 N 个生词」不再显示掌握 0 / y；① 竖屏（第 1 轮）。

## A 类
| # | 问题 | 处理 |
|---|---|---|
| A1 | 「本课学什么」取错了来源：真机「我是学生」只列出「朋友 péngyou」1 个词，课程包里这节课的生词是 6 个（是、学生、老师、中国、汉语、学习，见 learn-bundle/pack-acgu4s58pdeq@0.1.0/entry.json 的 lessons[].entries 与 knowledge.json）。CourseLessonPoints 用课时内容里的字词卡兜底，卡片只覆盖讲解到的词，不是本课生词表。转换其实已经把 entries 写进大纲 newPointIds（LearnCourseConversion.kt:93，id 为 partId ?: entryId），只是 SyllabusRepository.point / pointsByIds 走本地考纲（LearnCourseContent.kt:105 委托 fallback），查不到后端字词 id | 去掉字词卡兜底；改在数据层：LearnCourseContent.point / pointsByIds 遇到本地考纲查不到的 id 时，从该课程的字词快照（LearnKnowledge，按 entryId 或义项 partId）组出 KnowledgePoint（词：字形、拼音、当前讲解语言的释义），找不到的跳过。这样课页列表与点词进 PointRoute 都有内容。分母 = 列表条数、②b 规则保持。单测用课程包样例断言「我是学生」得到 6 个词且顺序同 entries。若组装 KnowledgePoint 改变了转换产物，LEARN_CONVERSION_REV 加 1 |

## 退回消息
A1：「本课学什么」要以后端课时 entries（大纲 newPointIds）为准，不是字词卡。删掉 CourseLessonPoints 的字词卡兜底，在 core/data/learn 的 LearnCourseContent.point / pointsByIds 里，本地考纲查不到时用课程字词快照（LearnKnowledge，entryId 或 partId）组 KnowledgePoint。真机「我是学生」应列出 是、学生、老师、中国、汉语、学习 6 个词。补单测与截图，重跑六项。
