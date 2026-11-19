package com.echinese.core.data.content

import com.echinese.core.data.api.ContentApi
import com.echinese.core.data.api.CourseRepository
import com.echinese.core.data.db.EchineseDb
import com.echinese.core.model.content.Course
import com.echinese.core.model.content.Lesson
import com.echinese.core.model.content.NodeTree
import com.echinese.core.platform.api.Clock
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.serialization.builtins.ListSerializer

/**
 * 缓存优先的课程仓库。
 *
 * - 课程列表 / 课程树：先发缓存，再按 knownVersion 向 [api] 要新版本；有新版本写缓存并发新值。
 * - 课时：缓存命中直接返回并在后台刷新；未命中请求网络后写缓存。
 * - 网络失败时只用缓存；没有缓存时退回 [delegate]（Mock 兜底）。
 * - [pin] / [unpin] 用于正在学的课时：固定旧版本后，后台刷新写入的新版本不会打断当前学习。
 *
 * 缓存时间戳走注入的 [Clock]，避免 commonMain 直接读系统时间。
 */
class CachedCourseRepository(
    db: EchineseDb,
    private val api: ContentApi,
    private val scope: CoroutineScope,
    private val delegate: CourseRepository,
    clock: Clock = defaultCacheClock(),
) : CourseRepository {

    private val cache = ContentCache(db, clock)
    private val courseSerializer = ListSerializer(Course.serializer())
    private val treeSerializer = NodeTree.serializer()
    private val lessonSerializer = Lesson.serializer()

    /** 同一门课只保留一份课程树状态；tree() 多次订阅看到的是同一份流。 */
    private val treeEntries = MutableStateFlow<Map<String, TreeEntry>>(emptyMap())
    private val refreshingLessons = MutableStateFlow<Set<String>>(emptySet())

    override fun courses(subjectId: String): Flow<List<Course>> = flow {
        val cached = cache.read(KIND_COURSE_LIST, subjectId, courseSerializer)
        if (cached != null) emit(cached)
        val fresh = fetchOrNull { api.courses(subjectId) }
        if (fresh != null) {
            if (cached == null || cached != fresh) {
                cache.put(KIND_COURSE_LIST, subjectId, fresh.maxOfOrNull { it.version } ?: 1, fresh, courseSerializer)
                emit(fresh)
            }
        } else if (cached == null) {
            emitAll(delegate.courses(subjectId))
        }
    }

    override fun tree(courseId: String): Flow<NodeTree> {
        val entry = treeEntry(courseId)
        startTreeRefresh(courseId, entry)
        return entry.state.filterNotNull()
    }

    override suspend fun lesson(lessonId: String): Lesson {
        val cached = cache.read(KIND_LESSON, lessonId, lessonSerializer)
        if (cached != null) {
            launchLessonRefresh(lessonId)
            return cached
        }
        val fresh = fetchOrNull { api.lesson(lessonId, null) }
        if (fresh != null) {
            cache.put(KIND_LESSON, lessonId, fresh.version, fresh, lessonSerializer)
            return fresh
        }
        return delegate.lesson(lessonId)
    }

    override suspend fun completeNode(courseId: String, nodeId: String, stars: Int) {
        delegate.completeNode(courseId, nodeId, stars)
        val updated = delegate.tree(courseId).first()
        val entry = treeEntry(courseId)
        val current = entry.state.value
        // delegate 的 Mock 树版本可能比服务端缓存旧，保留缓存版本号，只接收它的节点状态。
        entry.state.value =
            if (current != null && updated.version < current.version) updated.copy(version = current.version)
            else updated
    }

    /** 固定正在学的课时：后台刷新照常写新版本，但 [lesson] 继续返回被固定的旧缓存。 */
    fun pin(lessonId: String) = cache.setPinned(KIND_LESSON, lessonId, true)

    /** 解除固定；下一次 [lesson] 读取才会换成缓存里的新版本。 */
    fun unpin(lessonId: String) = cache.setPinned(KIND_LESSON, lessonId, false)

    private fun treeEntry(courseId: String): TreeEntry {
        treeEntries.value[courseId]?.let { return it }
        val cached = cache.read(KIND_TREE, courseId, treeSerializer)
        val candidate = TreeEntry(cached)
        treeEntries.update { current ->
            if (current.containsKey(courseId)) current else current + (courseId to candidate)
        }
        return treeEntries.value[courseId] ?: candidate
    }

    private fun startTreeRefresh(courseId: String, entry: TreeEntry) {
        if (!entry.refreshing.compareAndSet(false, true)) return
        scope.launch {
            try {
                refreshTree(courseId, entry)
            } finally {
                entry.refreshing.value = false
            }
        }
    }

    private suspend fun refreshTree(courseId: String, entry: TreeEntry) {
        val known = cache.latestVersion(KIND_TREE, courseId)
        val fresh = fetchOrNull { api.tree(courseId, known) }
        if (fresh != null) {
            cache.put(KIND_TREE, courseId, fresh.version, fresh, treeSerializer)
            entry.state.value = fresh
        } else if (entry.state.value == null) {
            // 没有缓存又拿不到网络内容：用 delegate 的数据兜底（后端就绪前是 Mock）。
            entry.state.value = delegate.tree(courseId).first()
        }
    }

    private fun launchLessonRefresh(lessonId: String) {
        while (true) {
            val current = refreshingLessons.value
            if (lessonId in current) return
            if (refreshingLessons.compareAndSet(current, current + lessonId)) break
        }
        scope.launch {
            try {
                // knownVersion 用缓存里的最新版本（可能是固定版本之后写入的），避免重复下载。
                val known = cache.latestVersion(KIND_LESSON, lessonId) ?: return@launch
                val fresh = fetchOrNull { api.lesson(lessonId, known) }
                if (fresh != null) cache.put(KIND_LESSON, lessonId, fresh.version, fresh, lessonSerializer)
            } finally {
                refreshingLessons.update { it - lessonId }
            }
        }
    }

    private class TreeEntry(cached: NodeTree?) {
        val state = MutableStateFlow(cached)
        val refreshing = MutableStateFlow(false)
    }
}
