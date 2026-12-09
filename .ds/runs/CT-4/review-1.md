# 评审意见 CT-4 第 1 轮

结论：通过（部分完成，阻塞项转为待决策）
A 类 0 条 / B 类 0 条 / C 类 3 条

门禁 6 项全 0（Claude 独立运行）。已完成：课程媒体清单（mediaUrls / unitMediaUrls）、打开课时与完成课时的预取接线、「断网 + 有缓存能取大纲和课」单测。执行者正确停在了依赖边界，没有绕路。

## C 类（待产品 / Claude 决策）
| # | 问题 | 处理 |
|---|---|---|
| C1 | Coil 只有 compose/core、没有网络引擎：界面现在无法加载 http 图片，AndroidMediaCache 无法实现 | 两个方案待定：① 加 coil-network-okhttp 依赖（+约 0.1MB，最省事）；② 不加依赖，用已有 Ktor 把图片 / 音频下载到本机文件，StepHost.resolve 改返回本地路径（改 engine:step 契约）。Claude 倾向 ② |
| C2 | MediaCache.prefetch 不区分图片 / 音频 | 跟 C1 一起定契约 |
| C3 | 设置页「离线与存储」页面（M-02）未实现，无处调 media.clear() | 等 M-02 |
