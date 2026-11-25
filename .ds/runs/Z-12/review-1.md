# 评审意见 Z-12 第 1 轮

结论：退回
A 类 0 条 / B 类 1 条 / C 类 0 条

门禁 gate-1.md 全部 0。firstRunSettings / DbSettingsRepository 已按卡改好；AppGraph 接线执行者按 preamble 第 5 条停下并给出证据（构造期读不到缓存配置）。判断正确，问题在卡。

## B 类（Claude 修，卡/契约）

| # | 问题 | 已做 | 执行者要做什么 |
|---|---|---|---|
| B1 | 卡给的取数方式 repos.config.config.value 在构造期拿不到缓存 | 卡已更新：采用你提的方案 a，CachedAppConfig.kt 加入允许路径 | 按新版卡完成 AppGraph 接线 |

## 退回消息

卡已更新（B 类，不是你的问题）：采用你报告里的方案 a。
1. core/data config/CachedAppConfig.kt（已加入允许路径）暴露 val cached: AppConfig get() = current.value（构造时已同步从 kv 读出的值）。
2. AppGraph：appConfigState 的初值改用 appConfig.cached；settingsRepository 构造时 firstRunSettings / DbSettingsRepository 的 defaultSkin 用 appConfig.cached.defaultSkin。appConfig 需要能拿到 cached（声明成 CachedAppConfig 或另存一个引用均可）。
3. 单测：kv 里有缓存配置（defaultSkin = batik）时，首次启动设置的 skinId = batik；没有缓存时为内置默认。
改完照旧跑 ./ci.sh rules/build/test/lint/scope Z-12，贴真实退出码；报告仍按 ## 结论 / ## 改动 / ## 检查 / ## 未完成 / ## 假设。
