# 评审意见 MD-1 第 1 轮

结论：通过（音频真机播放待手机连上后验证）
A 类 0 条 / B 类 0 条 / C 类 1 条

门禁 6 项全 0。抽查：MediaInfra 单例（OkHttpClient 15 秒超时、SimpleCache 500MB LRU、CacheDataSource 上游 OkHttpDataSource）；AudioPlayer 换 ExoPlayer，保留 TTS、倍速、音频焦点；预取写进同一缓存，HttpURLConnection 与旧 cacheDir/media 已清除。

包体：jpush 8598 KB（84%）、fcm 6505 KB（63.5%），Media3 约 +600KB，在预算内。

## C 类
| # | 问题 | 处理 |
|---|---|---|
| C1 | HLS 全片预取：CacheWriter 只缓存清单 | MD-2 用 Media3 DownloadHelper 做 HLS 离线（并入 MD-2） |
