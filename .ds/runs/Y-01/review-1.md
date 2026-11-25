# 评审意见 Y-01 第 1 轮

结论：通过
A 类 0 条 / B 类 1 条（已自行绕过，不退回）/ C 类 0 条

门禁 gate-1.md 全部 0（shot 用 :shell）。CachedUiStrings / CachedAppConfig 先缓存后远端、knownVersion 304、失败只用缓存；MockConfigApi 带 th 示例表；App 用 overrides 组 Strings；v1 ConfigRepository 由 AppConfigRepository stateIn 适配；设置页语言列表来自 AppConfig.uiLangs + langNames。截图 settings_lang_th：第四项「ไทย」出现。

## B 类（卡的问题）

| # | 问题 | 处理 |
|---|---|---|
| B1 | 卡把截图模块写成 :core:data（无 Compose），执行者改用 :shell 并说明 | 认可；门禁按 :shell 跑。以后数据卡带截图时在卡里写明截图模块 |

## 执行者的假设（认可）

- MeTab 的 Plugins 注册行不能改，用 CompositionLocal（LocalConfigRepository）把 repos.config 传给「我的」页设置面板：认可，作为过渡；下次动 Plugins 时改成构造注入。
- 缓存键 ui.strings.<lang> / app.config 不在清空学习记录范围内：认可。

## 退回消息

（无）
