package com.echinese.core.data.study

import com.echinese.core.data.api.CourseRepository
import com.echinese.core.data.api.SyllabusRepository
import com.echinese.core.model.study.Attempt
import com.echinese.core.model.course.CourseLesson
import com.echinese.core.model.course.CourseOutline
import com.echinese.core.model.course.Item
import com.echinese.core.model.syllabus.KnowledgePoint
import com.echinese.core.model.study.LessonProgress
import com.echinese.core.model.study.Purpose
import com.echinese.core.model.syllabus.SyllabusLevel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/*
 * LocalStudyRepository 的内容读取与进程内缓存（V-04）。
 *
 * 内容仓库（考纲 / 课程 / 题 / 试卷）本身可能带磁盘缓存；这里再缓存考纲级别、每级考点与
 * 「题 id → 题型」，避免每答一题都重新请求。缓存只活一个仓库实例，内容升级后由新实例重新拉。
 * 所有网络 / 内容读取失败都降级为空（取消异常照常抛出），不影响本机学习记录。
 */

internal class StudyContentLoader(
    private val store: StudyStore,
    private val courses: CourseRepository,
    private val syllabus: SyllabusRepository,
) {

    private val contentLock = Mutex()
    private val qtypeLock = Mutex()
    private val levels = MutableStateFlow<Map<Int, SyllabusLevel>>(emptyMap())
    private val points = MutableStateFlow<Map<Int, List<KnowledgePoint>>>(emptyMap())
    private val itemQtypes = MutableStateFlow<Map<String, String?>>(emptyMap())

    suspend fun level(level: Int): SyllabusLevel? {
        levels.value[level]?.let { return it }
        val found = tryOrNull { syllabus.levels() }?.firstOrNull { it.level == level } ?: return null
        contentLock.withLock { levels.update { it + (level to found) } }
        return found
    }

    /** 考纲覆盖要「级别 ≤ L」的全部考点，逐级取并去重。 */
    suspend fun pointsUpTo(level: Int): List<KnowledgePoint> {
        if (level <= 0) return emptyList()
        return (1..level).flatMap { pointsOf(it) }.distinctBy { it.id }
    }

    private suspend fun pointsOf(level: Int): List<KnowledgePoint> {
        points.value[level]?.let { return it }
        val found = tryOrNull { syllabus.points(level).first() }.orEmpty()
        contentLock.withLock { points.update { it + (level to found) } }
        return found
    }

    /**
     * 按级别与学习目的选大纲（REQ-015）：优先按 [purpose] 匹配同级对应 track 课程，
     * 找不到再回退通用课（track 为空）与同级课程；[purpose] 为空时保持旧逻辑。
     */
    suspend fun outlineFor(level: Int?, purpose: String? = null): CourseOutline? {
        val summaries = tryOrNull { courses.courses() }.orEmpty()
        val track = purpose?.let { Purpose.normalize(it) }.orEmpty()
        val summary = if (level == null) {
            if (track.isNotEmpty()) {
                summaries.firstOrNull { Purpose.normalize(it.track) == track }
                    ?: summaries.firstOrNull { it.track.isBlank() }
                    ?: summaries.firstOrNull()
            } else {
                summaries.firstOrNull()
            }
        } else {
            val atLevel = summaries.filter { it.level == level }
            if (track.isNotEmpty()) {
                atLevel.firstOrNull { Purpose.normalize(it.track) == track }
                    ?: tryOrNull { courses.courseForLevel(level, track) }
                    ?: atLevel.firstOrNull { it.track.isBlank() }
                    ?: atLevel.firstOrNull()
                    ?: tryOrNull { courses.courseForLevel(level) }
            } else {
                atLevel.firstOrNull() ?: tryOrNull { courses.courseForLevel(level) }
            }
        } ?: return null
        return tryOrNull { courses.outline(summary.id) }
    }

    suspend fun lessons(outline: CourseOutline): Map<String, CourseLesson> =
        outline.units.flatMap { it.lessons }.associate { lesson ->
            lesson.id to (tryOrNull { courses.lesson(lesson.id) } ?: CourseLesson(id = lesson.id))
        }

    fun progress(outline: CourseOutline): Map<String, LessonProgress> =
        outline.units.flatMap { it.lessons }.associate { lesson ->
            lesson.id to (loadLessonProgress(store, lesson.id) ?: LessonProgress(lessonId = lesson.id))
        }

    suspend fun courseProgress(courseId: String): List<LessonProgress> =
        tryOrNull { courses.outline(courseId) }?.let { outline ->
            outline.units.flatMap { it.lessons }
                .map { lesson -> loadLessonProgress(store, lesson.id) ?: LessonProgress(lessonId = lesson.id) }
        }.orEmpty()

    /** 分项卷（kind = section，按部分各一套）里的题，供今日计划的 drill 用。 */
    suspend fun sectionItems(level: Int?): List<Item> {
        if (level == null) return emptyList()
        val summaries = tryOrNull { courses.papers(level = level, kind = KIND_SECTION) } ?: return emptyList()
        return summaries.flatMap { summary ->
            val paper = tryOrNull { courses.paper(summary.id) } ?: return@flatMap emptyList()
            paper.parts.flatMap { part -> part.groups.flatMap { it.items } }
        }
    }

    /** 题 id → 题型 id；只取本次算分需要的、还没缓存的题。 */
    suspend fun qtypeIndex(attempts: List<Attempt>): Map<String, String?> {
        val ids = attempts.filter { it.correct != null }.map { it.itemId }.distinct()
        val missing = ids.filter { it !in itemQtypes.value }
        if (missing.isNotEmpty()) {
            qtypeLock.withLock {
                val stillMissing = missing.filter { it !in itemQtypes.value }
                if (stillMissing.isNotEmpty()) {
                    val loaded = LinkedHashMap<String, String?>()
                    stillMissing.chunked(ITEM_BATCH).forEach { chunk ->
                        val items = tryOrNull { courses.items(chunk) }.orEmpty().associateBy { it.id }
                        chunk.forEach { id -> loaded[id] = items[id]?.qtypeId }
                    }
                    itemQtypes.update { it + loaded }
                }
            }
        }
        return ids.associateWith { itemQtypes.value[it] }
    }

    private companion object {
        const val ITEM_BATCH = 100
        const val KIND_SECTION = "section"
    }
}

/** 内容读取失败降级为 null；协程取消照常抛出。 */
internal suspend fun <T> tryOrNull(block: suspend () -> T): T? = try {
    block()
} catch (e: CancellationException) {
    throw e
} catch (e: Exception) {
    null
}
