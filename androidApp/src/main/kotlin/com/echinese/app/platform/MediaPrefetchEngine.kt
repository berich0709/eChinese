package com.echinese.app.platform

import com.echinese.core.platform.api.MediaAsset
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit

/**
 * 预取的并发闸门：同一时间最多 [maxConcurrent] 个任务写 SimpleCache（docs/sop/26 ③ 并发 ≤ 3）。
 *
 * 单个媒体失败只跳过（返回 false），不取消同批其他媒体；[fetch] 由 [AndroidMediaCache] 注入真实下载。
 * 抽出来是为了在 `androidApp/src/test` 里用假 fetch 验证并发上限，不碰 Android / 网络。
 */
internal class MediaPrefetchEngine(
    private val maxConcurrent: Int = MediaCacheRules.MAX_CONCURRENT,
    private val fetch: suspend (MediaAsset) -> Boolean,
) {
    init {
        require(maxConcurrent > 0) { "maxConcurrent must be positive" }
    }

    private val gate = Semaphore(maxConcurrent)

    /** 返回本次成功的个数（已经缓存过的也算成功，与 CT-8 一致）。 */
    suspend fun prefetch(targets: List<MediaAsset>): Int {
        if (targets.isEmpty()) return 0
        return coroutineScope {
            targets.map { asset ->
                async(Dispatchers.IO) {
                    gate.withPermit {
                        try {
                            fetch(asset)
                        } catch (e: CancellationException) {
                            throw e
                        } catch (_: Exception) {
                            false
                        }
                    }
                }
            }.awaitAll().count { it }
        }
    }
}
