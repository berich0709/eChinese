# 评审意见 AU-1 第 1 轮

结论：通过
A 类 0 条 / B 类 0 条 / C 类 1 条

门禁全 0（非 UI 卡五项，Claude 独立运行，全量）。net/ 包：HttpClient 工厂、Cookie 凭证、Origin、两种错误格式映射、HttpAuthApi；MockEngine 单测 19 个。

## C 类
| # | 问题 | 处理 |
|---|---|---|
| C1 | 壳模块看不到 Ktor 类型，无法传引擎（执行者提出，正确） | AU-2 卡：core/data net/ 加 expect/actual 默认引擎（androidMain / jvmMain 用 OkHttp）和不暴露 Ktor 类型的 createAuthApi(config): AuthApi，壳只调它 |
