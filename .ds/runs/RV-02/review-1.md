# 评审意见 RV-02 第 1 轮

结论：退回
A 类 0 条 / B 类 1 条 / C 类 0 条

探索 Tab（词汇 / 拼音 / 汉字）完成，截图 4 张。门禁 test 失败：补 Topic 后 core/data 的两个 jvmTest 计数过期，路径不在允许范围，执行者停下报告——判断正确，问题在卡（只放了 commonTest）。

## B 类

| # | 问题 | 已做 | 执行者要做什么 |
|---|---|---|---|
| B1 | 卡没放 core/data/src/jvmTest/** | 已加入允许路径 | 把两处断言改成 107 / 33 |

## 退回消息

卡已更新（B 类）：core/data/src/jvmTest/** 已加入允许路径。把 MockContentApiTest.kt:19 与 ContentRepositoriesTest.kt:109 的期望改为 107 / 33。词的主题归属按你现在的分法即可（银行、医院归出行可以）。改完照旧跑 ./ci.sh rules/build/test/lint/shot :feature:practice RV-02/scope RV-02，贴真实退出码；报告格式不变。
