# 评审意见 XLG-FX-5 第 1 轮

结论：通过
A 类 0 条 / B 类 0 条 / C 类 2 条

门禁 6 项全 0。适配器返回明确跳过原因（unknown-type / unsupported-version / missing-field / unknown-structure），每节课汇总跳过的组件；debug 日志 `learn skipped`、埋点 learn_content_skipped；全部跳过走空态；3 个单测覆盖未知类型、版本过高、新旧 match 混合。

真机：预发两门课仍是 0.1.0（旧格式，所有组件都认得），4 节课打开均无跳过日志——符合预期；跳过路径由单测验证。

## C 类
| # | 问题 | 处理 |
|---|---|---|
| C1 | 埋点每个被跳过的组件一条，不是每课聚合 | 接受；量小，后端埋点上线后再看 |
| C2 | 题目材料（materials / shared / stem.content）里的未知组件仍静默降级，不进跳过汇总 | 并入 XLG-CC-0（它会重做 shared / 题干转换），届时一并上报 |
