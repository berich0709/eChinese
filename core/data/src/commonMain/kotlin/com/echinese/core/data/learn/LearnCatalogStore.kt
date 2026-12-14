package com.echinese.core.data.learn

import com.echinese.core.data.content.ContentCache
import com.echinese.core.data.content.defaultCacheClock
import com.echinese.core.data.dataIoDispatcher
import com.echinese.core.data.db.EchineseDb
import com.echinese.core.model.learn.LearnCatalogCourse
import com.echinese.core.platform.api.Clock
import kotlinx.coroutines.CoroutineDispatcher

/*
 * 课程目录元数据缓存：启动后首次用到某门课时拿 catalogCourse 和这里的 contentHash 比较，
 * 变了才重新拉课程包（docs/sop/24 第 3.5 节）；没网时也能从缓存知道 packId / 版本。
 */
internal const val KIND_LEARN_CATALOG = "learn_catalog"

internal class LearnCatalogStore(
    db: EchineseDb?,
    clock: Clock = defaultCacheClock(),
    io: CoroutineDispatcher = dataIoDispatcher(),
) {
    private val cache = db?.let { ContentCache(it, clock, io) }

    suspend fun read(courseId: String): LearnCatalogCourse? =
        cache?.read(KIND_LEARN_CATALOG, courseId, LearnCatalogCourse.serializer())

    suspend fun put(course: LearnCatalogCourse) {
        cache?.put(
            kind = KIND_LEARN_CATALOG,
            id = course.courseId,
            version = course.contentVersion?.let(::learnVersionInt)?.coerceAtLeast(1) ?: 1,
            value = course,
            serializer = LearnCatalogCourse.serializer(),
        )
    }
}
