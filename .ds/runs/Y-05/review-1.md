# 评审意见 Y-05 第 1 轮

结论：通过
A 类 0 条 / B 类 1 条 / C 类 1 条

门禁 gate-1.md 全部 0。首页「Ada pertanyaan? Tanya guru」卡（WhatsApp / LINE）、我的页「联系老师」面板（WhatsApp / LINE / 邮箱）、深链 URL 构造单测。

## B 类

| # | 问题 | 处理 |
|---|---|---|
| B1 | 卡没开 registry_edit，执行者为不改已有注册行写了「emptyList().plus(…)」与私有 emptyList()，MeTab 拿不到平台 Links 改用 LocalUriHandler 适配 | Claude 合并后改干净（C1） |

## C 类

| # | 内容 | 同类第几次 |
|---|---|---|
| C1 | Plugins.homeModules 直接 listOf(AskTeacherModule)，删辅助函数；MeTab 注册行传 g.platform.links，删 UriHandler 适配 | 1 |

## 小问题（记走查）

- LINE 按钮用的是 WhatsApp 图标（EIcons 没有 LINE），以后补图标。

## 退回消息

（无）
