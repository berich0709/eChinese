# 评审意见 XLG-FX-8 第 1 轮

结论：退回（契约缺口，Claude 已补；另加一条规则）
A 类 0 条 / B 类 2 条 / C 类 0 条

已完成且核对通过：① 手机平时锁竖屏、退出全屏回竖屏（平板不锁）；② 后端课从字词卡补考点，分母 = 列表条数，「本课暂无考点」消失（截图 course_lesson_backend_points）。执行者在 ③ 正确停在契约边界。

## B 类
| # | 问题 | 处理 |
|---|---|---|
| B1 | 详情页拿不到 LessonResumeStore | 选你给的方案 (a)：契约 Repositories 已加 `resume: LessonResumeStore = NoResume`（已提交）；卡补 ③a，放开 shell/AppGraph.kt |
| B2 | 你在「假设」里指出的：后端课掌握度按 lessonId 记，「掌握 0 / 6」分子永远是 0，仍会误导 | 卡补 ②b：一个考点都查不到掌握状态时显示「本课 N 个生词」，查得到时照旧 |

## 退回消息
工作区已变基到最新 main（含契约 Repositories.resume）。请做：③a AppGraph 把现有 resume 传进 Repositories（同一实例，注意声明顺序）；课时详情页用 repos.resume：有断点时主按钮「从第 N 题继续」、次按钮「从头再上一遍」（先 clear 再进课），三语文案；②b 查不到任何掌握状态时头图显示「本课 N 个生词」。补截图「有断点的已学完课」与 ②b 的单测，重跑六项。
