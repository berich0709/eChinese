package com.echinese.feature.practice.studyroom

import com.echinese.core.data.api.Repositories
import com.echinese.core.model.course.CourseOutline
import com.echinese.core.model.course.PlayIds

/*
 * 书内页底部「练这些」的共用实现：按行里的考点，从当前级别的课程内容里各取一道可判分的题，
 * 拼成 PlayIds.items 的播放 id，交给课时播放器（Route.LessonRoute）。
 * 与知识库 PointsEntry、收藏 FavoritesBook 的写法一致：只取可判分的题，展示类步骤跳过。
 */

/** 「练这些」的来源 key（与知识库 / 收藏共用同一个题组来源）。 */
internal const val BOOK_PRACTICE_KEY = "points"

/** 一次最多带几个考点（与知识库一致）。 */
internal const val MAX_PRACTICE_POINTS = 10

/** 「练这些」的播放目标：课程 id + PlayIds.items 生成的播放 id。 */
internal data class PracticeTarget(val courseId: String, val playId: String)

/**
 * 按考点顺序取练习目标：每个考点从课程内容里取第一道可判分的题，找不到的考点跳过。
 * 一个题都没有时返回 null（点击不跳转）。
 */
internal suspend fun practiceTargetForPoints(repos: Repositories, pointIds: List<String>): PracticeTarget? {
    val wantedIds = pointIds.distinct().take(MAX_PRACTICE_POINTS)
    if (wantedIds.isEmpty()) return null
    val level = studyLevel(repos)
    val course = loadStudyRoomOrNull { repos.courses.courseForLevel(level, studyPurpose(repos)) } ?: return null
    val outline = loadStudyRoomOrNull { repos.courses.outline(course.id) } ?: return null
    val itemIds = practiceItemIds(repos, outline, wantedIds.toSet()).let { found -> wantedIds.mapNotNull { found[it] }.distinct() }
    if (itemIds.isEmpty()) return null
    return PracticeTarget(course.id, PlayIds.items(BOOK_PRACTICE_KEY, itemIds))
}

/** 考点 id → 第一道可判分题 id；大纲里找不到课的跳过。 */
private suspend fun practiceItemIds(
    repos: Repositories,
    outline: CourseOutline,
    wanted: Set<String>,
): Map<String, String> {
    val found = LinkedHashMap<String, String>()
    val lessons = outline.units.sortedBy { it.order }.flatMap { unit -> unit.lessons.sortedBy { it.order } }
    for (lesson in lessons) {
        val content = loadStudyRoomOrNull { repos.courses.lesson(lesson.id) } ?: continue
        for (item in content.sections.flatMap { it.items }) {
            if (item.scoring == null || item.primaryPointId !in wanted) continue
            found.putIfAbsent(item.primaryPointId, item.id)
        }
        if (found.keys.containsAll(wanted)) break
    }
    return found
}
