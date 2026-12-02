package com.echinese.feature.account.onboard

import com.echinese.core.data.api.Repositories
import com.echinese.core.model.LocalizedText
import com.echinese.core.model.route.Route
import com.echinese.core.model.course.CourseOutline
import com.echinese.core.model.course.CourseUnit
import com.echinese.core.model.course.LessonOutline
import com.echinese.core.model.course.PaperSummary
import com.echinese.core.model.course.PlayIds
import com.echinese.core.model.study.Goal
import com.echinese.core.model.study.Purpose
import com.echinese.core.model.syllabus.LevelProfiles
import kotlinx.coroutines.CancellationException
import kotlinx.datetime.TimeZone

/*
 * 首次使用流程的数据读取（学习目的 / 目标 / 定级测试 / 结果与推荐课程）。
 *
 * 全部只依赖 Repositories：考纲、课程大纲、定级卷、最近一次定级结果。
 * 辅助读取失败一律降级为空（考纲加载失败只影响等级描述，不阻塞页面），协程取消照常抛出。
 */

/** 目标页：repos 考纲各级 + 当前目标。目标为 null 表示首次使用（进入引导）。 */
internal suspend fun loadGoalPlanState(repos: Repositories, nowMs: Long, zone: TimeZone): GoalPlanUiState {
    val levels = loadOrNull { repos.syllabus.levels() }.orEmpty()
    return goalPlanUiState(levels = levels, goal = repos.study.goal().value, nowMs = nowMs, zone = zone)
}

/**
 * 定级测试的播放路由：找该级别的定级卷（kind = placement，没有时退到 quick），
 * 用 PlayIds.items("placement:<paperId>", 卷里全部题 id) 交给课时页播放。
 *
 * 演示内容只有一份 HSK 3 的快速测试卷：选中级别还没有卷时退到任意一份，保证流程能走完。
 * 找不到卷或卷里没有题时返回 null，由调用方决定退回学习页。
 */
internal suspend fun placementLessonRoute(repos: Repositories, level: Int): Route.LessonRoute? {
    val summary = placementPaper(repos, level) ?: return null
    val paper = loadOrNull { repos.courses.paper(summary.id) } ?: return null
    val itemIds = paper.parts.flatMap { it.groups }.flatMap { it.items }.map { it.id }.distinct()
    if (itemIds.isEmpty()) return null
    val courseId = courseIdFor(repos, level, primaryPurpose(repos))
    return Route.LessonRoute(courseId, PlayIds.NODE, PlayIds.items(PLACEMENT_PREFIX + summary.id, itemIds))
}

/** 该级别的定级卷：placement → quick → 任意一份，都没有时为 null。 */
private suspend fun placementPaper(repos: Repositories, level: Int): PaperSummary? {
    loadOrNull { repos.courses.papers(level = level, kind = KIND_PLACEMENT) }
        .orEmpty()
        .firstOrNull()
        ?.let { return it }
    loadOrNull { repos.courses.papers(level = level, kind = KIND_QUICK) }
        .orEmpty()
        .firstOrNull()
        ?.let { return it }
    loadOrNull { repos.courses.papers(kind = KIND_PLACEMENT) }
        .orEmpty()
        .firstOrNull()
        ?.let { return it }
    return loadOrNull { repos.courses.papers(kind = KIND_QUICK) }.orEmpty().firstOrNull()
}

/** 该级别的 repos 课程 id；没有级别课程时用第一门课，都没有时为空（课时页仍能播放题组）。 */
private suspend fun courseIdFor(repos: Repositories, level: Int, purpose: String): String {
    loadOrNull { repos.courses.courseForLevel(level, purpose) }?.id?.let { return it }
    return loadOrNull { repos.courses.courses().firstOrNull() }?.id.orEmpty()
}

/** 当前目标的主目的（老用户 / 没有目标时按考级处理）。 */
private fun primaryPurpose(repos: Repositories): String =
    repos.study.goal().value?.let { Purpose.primary(it.purposes) } ?: Purpose.EXAM

/**
 * 结果页：最近一次定级结果 + 按主目的挑出的推荐课程与起点课（考纲与课程大纲）。
 * 本周计划单独重新取一次：改过每天分钟后定级结果里存的是旧计划，刷新要用当前目标重算。
 * 没做过定级测试时返回 loaded = true、hasResult = false 的空状态，页面显示引导文案。
 */
internal suspend fun loadPlacementResultState(repos: Repositories): PlacementResultUiState {
    val placement = loadOrNull { repos.study.lastPlacement() }
    val goal = repos.study.goal().value
    if (placement == null) {
        // 没有定级结果：只有「完全零基础」分流会走到结果页（跳过定级、级别写 1），
        // 其他情况（直接打开结果页）仍显示空状态。
        return if (goal?.level == SKIPPED_PLACEMENT_LEVEL) {
            loadZeroBasisResultState(repos, goal)
        } else {
            PlacementResultUiState(loaded = true)
        }
    }
    val purpose = goal?.let { Purpose.primary(it.purposes) } ?: Purpose.EXAM
    val course = loadOrNull { repos.courses.courseForLevel(placement.estimate.level, purpose) }
    val outline = course?.let { loadOrNull { repos.courses.outline(it.id) } }
    val found = outline?.let { findLesson(it, placement.startLessonId) }
    val plan = loadOrNull { repos.study.weeklyPlan() } ?: placement.plan
    return placementResultState(
        result = placement,
        courseId = course?.id.orEmpty(),
        courseTitle = course?.title ?: LocalizedText.Empty,
        unitTitle = found?.first?.title ?: LocalizedText.Empty,
        lessonTitle = found?.second?.title ?: LocalizedText.Empty,
        dailyMinutes = goal?.dailyMinutes,
        plan = plan,
    )
}

/**
 * 「完全零基础」结果页：没有定级结果，按 HSK 1 推荐课程与第一课，并让结果页引导先看拼音表。
 * 课程 / 大纲取不到时仍返回 loaded，页面按「开始学习」降级，不崩。
 */
private suspend fun loadZeroBasisResultState(repos: Repositories, goal: Goal): PlacementResultUiState {
    val purpose = Purpose.primary(goal.purposes)
    val course = loadOrNull { repos.courses.courseForLevel(SKIPPED_PLACEMENT_LEVEL, purpose) }
    val outline = course?.let { loadOrNull { repos.courses.outline(it.id) } }
    val found = outline?.let(::firstLesson)
    val plan = loadOrNull { repos.study.weeklyPlan() }
    return PlacementResultUiState(
        loaded = true,
        zeroBasis = true,
        level = SKIPPED_PLACEMENT_LEVEL,
        canDo = LevelProfiles.of(SKIPPED_PLACEMENT_LEVEL)?.canDo ?: LocalizedText.Empty,
        courseId = course?.id.orEmpty(),
        courseTitle = course?.title ?: LocalizedText.Empty,
        startLessonId = found?.second?.id.orEmpty(),
        startUnitTitle = found?.first?.title ?: LocalizedText.Empty,
        startLessonTitle = found?.second?.title ?: LocalizedText.Empty,
        plan = weekPlanUi(plan),
        dailyMinutes = goal.dailyMinutes,
    )
}

/** 课程大纲里的第一课（按单元、课的 order）；没有课时为 null。 */
private fun firstLesson(outline: CourseOutline): Pair<CourseUnit, LessonOutline>? =
    outline.units.sortedBy { it.order }.firstNotNullOfOrNull { unit ->
        unit.lessons.sortedBy { it.order }.firstOrNull()?.let { lesson -> unit to lesson }
    }

/** 按单元、课的 order 排序找课，返回它所属的单元；找不到时为 null。 */
internal fun findLesson(outline: CourseOutline, lessonId: String): Pair<CourseUnit, LessonOutline>? {
    if (lessonId.isEmpty()) return null
    return outline.units.sortedBy { it.order }.firstNotNullOfOrNull { unit ->
        unit.lessons.sortedBy { it.order }.firstOrNull { it.id == lessonId }?.let { unit to it }
    }
}

/** 辅助请求失败按 null 降级；协程取消照常抛出，不吞掉。 */
internal suspend fun <T> loadOrNull(block: suspend () -> T): T? = try {
    block()
} catch (e: CancellationException) {
    throw e
} catch (_: Exception) {
    null
}

private const val KIND_PLACEMENT = "placement"
private const val KIND_QUICK = "quick"
