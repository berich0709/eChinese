# 评审意见 XLG-CS-6 第 1 轮

结论：退回（卡与契约缺口，Claude 已补）
A 类 0 条 / B 类 5 条 / C 类 0 条

执行者正确停在契约边界，5 条阻塞全部属实，都是卡的缺陷。处理写进卡 ⓪：

| # | 阻塞 | 处理 |
|---|---|---|
| B1 | 课程 / 课时 goals 契约里没有 | 契约加 CourseOutline.goals、LessonOutline.goals；转换填充、REV +1（⓪A） |
| B2 | entries 未暴露 | 用 newPointIds，可接受（⓪B） |
| B3 | 学习目的面板跨 feature 无法复用 | 契约加 Route.PurposeRoute；feature:profile 注册 sheet 用现有 MePurposeSheet，我的页与学习页共用（⓪C） |
| B4 | 切课逻辑不存在 | 写 settings.currentCourseId，按主目的路线判断是否采用（⓪D） |
| B5 | 「先学考级课程」语义 | 不改 Goal，自动退回考级路线 + 提示，只留「换学习目的」（⓪E） |

## 退回消息
卡已补 ⓪A–E，契约已提交（Course.kt goals、Route.PurposeRoute），工作区已变基到最新 main，允许路径已加 feature/profile/** 与 core/data/.../learn/**（去掉 feature/account）。按 ⓪ 继续完成整张卡（含 FX-8 C1、水墨山），补 5 张截图，重跑六项。
