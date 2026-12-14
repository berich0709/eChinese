# 评审意见 FX-3 第 1 轮

结论：通过
A 类 0 条 / B 类 0 条 / C 类 1 条

门禁 6 项全 0；全量 ./ci.sh test 连跑 2 次（清空 test-results 强制重跑）均 0。18 个测试文件改为测试结束关闭 AppGraph，新增 withGraph / GraphScope 辅助。

## C 类
| # | 问题 | 处理 |
|---|---|---|
| C1 | 执行者在压力测试中定位到 Z1ShotTest 偶发超时的真正根因：LocalStudyRepository.reloadFromStore() 不在锁里，与 setGoal 竞态会把新目标覆盖回旧值。这是生产问题（登录 / 切账号时也会发生） | 并入 RB-3 ⑤，修生产代码，不在测试里绕过 |

说明：卡里「六项」= rules / build / test / lint / scope / size；本卡没有界面与包体变化，shot / size 不适用。
