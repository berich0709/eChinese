package com.echinese.core.data.learn

import com.echinese.core.data.api.Repositories
import com.echinese.core.platform.api.MediaAsset
import com.echinese.core.platform.api.MediaCache
import kotlinx.coroutines.CancellationException

/**
 * 整门课程离线媒体预取（课程详情页「整课离线下载」与「离线包管理」共用）：
 * 遍历课程大纲全部课次提取音频 / 图片 / 视频地址并调用 [MediaCache.prefetchAssets] 写入本地离线缓存；
 * 断网或个别课次读取失败优雅跳过，绝不抛出未捕获异常。
 */
suspend fun prefetchCourseOfflineMedia(
    repos: Repositories,
    media: MediaCache,
    courseId: String,
    includeVideos: Boolean,
    wifiOnly: Boolean = false,
): Int {
    val outline = try {
        repos.courses.outline(courseId)
    } catch (cancelled: CancellationException) {
        throw cancelled
    } catch (_: Exception) {
        return 0
    }
    val learnCatalog = repos.catalog as? LearnCourseContent
    val collected = mutableListOf<MediaAsset>()
    for (unit in outline.units) {
        for (lesson in unit.lessons) {
            val lessonAssets = try {
                val fromBackend = learnCatalog?.mediaUrls(lesson.id).orEmpty()
                fromBackend.ifEmpty { repos.courses.lesson(lesson.id).mediaUrls() }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                emptyList()
            }
            collected += lessonAssets
        }
    }
    val distinctAssets = collected
        .distinctBy { it.url }
        .let { list -> if (includeVideos) list else list.filterNot { it.kind == MediaAsset.Kind.VIDEO } }
    if (distinctAssets.isEmpty()) return 0
    return try {
        media.prefetchAssets(distinctAssets, wifiOnly = wifiOnly)
    } catch (cancelled: CancellationException) {
        throw cancelled
    } catch (_: Exception) {
        0
    }
}
