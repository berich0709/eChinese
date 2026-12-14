# 评审意见 RB-4 第 1 轮

结论：退回（文案名不副实）
A 类 1 条 / B 类 0 条 / C 类 0 条

门禁 6 项全 0。截图 settings_hidden.png：深色、字号、繁简、清晰度、复习提醒已隐藏；语速、自动发音、Wi-Fi 项保留。

## A 类
| # | 问题 | 证据 |
|---|---|---|
| A1 | 「仅 Wi-Fi」开关现在控制所有离线预取（图片、音频、视频，含本课 / 下一课），但文案仍是「视频只在 Wi-Fi 下载 / Video hanya lewat Wi-Fi / Download video on Wi-Fi only」 | SettingsStrings.kt:34、97、160 |

## 退回消息
「仅 Wi-Fi 下载」开关已按卡控制所有预取，但文案还写「视频只在 Wi-Fi 下载」。请把 profile.settings.offline.wifi_only 三语改为：中文「课程内容只在 Wi-Fi 下载」、印尼语「Unduh materi hanya lewat Wi-Fi」、英语「Download lessons on Wi-Fi only」，重截 settings_hidden.png，重跑六项。其余不改。
