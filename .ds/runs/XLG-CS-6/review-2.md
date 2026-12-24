# 评审意见 XLG-CS-6 第 2 轮

结论：退回
A 类 0 条 / B 类 1 条 / C 类 0 条

截图 5 张核对通过：目的标签 + 课程路线（HSK 1 / HSK 2）、单元横幅、之字形字钮（学完绿 / 当前琥珀金）、当前课气泡（目标、生词、环节）、整门学完卡（课成章、学完你能、推荐下一门）、职场无课程提示。删掉了「单元测验未开放」。

## B 类
| # | 问题 | 处理 |
|---|---|---|
| B1 | 门禁 ./ci.sh test 失败：:shell:jvmTest 15 条超时（AppFlowShotTest、Z1ShotTest、TabsShotTest、SettingsLanguageShotTest、ScenarioGroupsShotTest、NavBackInterceptTest）。它们等旧学习页的文案 learn.study.today.continue / today.kicker，新学习页没有了。你只跑了 :feature:learn，没跑全量 | 卡已放开 shell/src/jvmTest/**（已提交）。把这些测试改成等新学习页的锚点（如当前课气泡主按钮文案），语义不变；被删的文案键若仍被测试引用一并改掉 |

## 退回消息
B1：全量 ./ci.sh test 里 :shell:jvmTest 15 条因等待旧学习页文案（learn.study.today.continue / today.kicker）超时。已放开 shell/src/jvmTest/**，请改成等新学习页的锚点，并跑全量 ./ci.sh test（不只单模块），重跑六项。
