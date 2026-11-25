package com.echinese.feature.exam.quick

import com.echinese.core.data.api.CourseRepository
import com.echinese.core.data.api.LocalProgress
import com.echinese.core.data.api.PaperRepository
import com.echinese.core.data.api.SettingsRepository
import com.echinese.core.model.content.Course
import com.echinese.core.model.content.NodeTree
import com.echinese.core.model.content.Step
import com.echinese.core.model.exam.Paper
import com.echinese.core.model.exam.PlacementOutcome
import com.echinese.core.model.route.Route
import com.echinese.engine.exam.api.ExamResult
import com.echinese.engine.exam.api.SectionResult
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.first
import kotlinx.serialization.json.JsonPrimitive
import kotlin.random.Random

/*
 * 快速水平测试的纯逻辑：从定级卷随机抽题组成临时卷、找课程第一课、把定级结果写成本机学习起点。
 * 不读 Compose，随机源由调用方传入，方便在 commonTest 里固定种子覆盖取题数量和分部。
 */

private const val SUBJECT_ID = "hsk"
private const val NODE_TYPE_LESSON = "lesson"

/** 一次快速测试要用到的数据：临时卷 + 跳过时从哪门课的哪一课开始。 */
internal data class QuickCheckPlan(
    val paper: Paper,
    val courseId: String,
    val firstLessonNodeId: String?,
)

/**
 * 从定级卷里按分部轮询抽 [count] 道题，保留题目所在的分部与题组（材料一起保留），
 * 计时改为 untimed、翻页改为 free。题目不够时返回全部；count <= 0 时返回空卷。
 */
internal fun quickCheckPaper(source: Paper, count: Int, random: Random = Random.Default): Paper {
    if (count <= 0) return source.copy(sections = emptyList(), timing = UNTIMED, navigation = FREE, durationSec = null)
    val perSection = source.sections.map { section ->
        section.groups.flatMapIndexed { groupIndex, group ->
            group.items.mapIndexed { itemIndex, step -> Pick(groupIndex, itemIndex, step) }
        }.shuffled(random)
    }
    val order = source.sections.indices.shuffled(random)
    val picked = MutableList(source.sections.size) { mutableListOf<Pick>() }
    var total = 0
    while (total < count) {
        var added = false
        for (sectionIndex in order) {
            val next = perSection[sectionIndex].getOrNull(picked[sectionIndex].size) ?: continue
            picked[sectionIndex].add(next)
            total++
            added = true
            if (total == count) break
        }
        if (!added) break
    }
    val sections = source.sections.mapIndexedNotNull { sectionIndex, section ->
        val byGroup = picked[sectionIndex].groupBy { it.groupIndex }
        if (byGroup.isEmpty()) return@mapIndexedNotNull null
        val groups = section.groups.mapIndexedNotNull { groupIndex, group ->
            val items = byGroup[groupIndex]?.sortedBy { it.itemIndex }?.map { it.step } ?: return@mapIndexedNotNull null
            group.copy(items = items)
        }
        section.copy(groups = groups, durationSec = null)
    }
    return source.copy(
        timing = UNTIMED,
        navigation = FREE,
        durationSec = null,
        sections = sections,
    )
}

private data class Pick(val groupIndex: Int, val itemIndex: Int, val step: Step)

/** 各分部得分率，交给服务端换定级结果。 */
internal fun quickCheckSectionRates(result: ExamResult): Map<String, Float> = sectionScoreRates(result.sections)

/**
 * 分部得分率 = 得分 / 满分，收敛到 0..1；满分为 0（或负数）时按 0 处理，
 * 避免除零把 NaN / Infinity 传给服务端。定级测试删掉后由快速测试继续使用。
 */
internal fun sectionScoreRates(sections: List<SectionResult>): Map<String, Float> =
    sections.associate { section ->
        val rate = if (section.max <= 0) 0f else section.score.toFloat() / section.max
        section.sectionId to rate.coerceIn(0f, 1f)
    }

/** 当前课程：设置里的 id 优先，否则第一门主线课，最后退回第一门课。 */
internal fun pickQuickCourse(courses: List<Course>, currentId: String?): Course? =
    courses.firstOrNull { it.id == currentId } ?: courses.firstOrNull { it.kind == "main" } ?: courses.firstOrNull()

/** 课程第一课：按单元分组后的第一个 lesson 节点；没有 lesson 时退回第一个节点。 */
internal fun firstLessonNodeId(tree: NodeTree): String? {
    val ordered = tree.children(null).flatMap { unit -> tree.children(unit.id) }
    return ordered.firstOrNull { it.type == NODE_TYPE_LESSON }?.id ?: ordered.firstOrNull()?.id
}

/** 载入定级卷、当前课程和第一课；失败时返回 null，页面显示可关闭的错误页而不是崩溃。 */
internal suspend fun loadQuickCheckPlan(
    papers: PaperRepository,
    courses: CourseRepository,
    settings: SettingsRepository,
    count: Int,
): QuickCheckPlan? = try {
    val source = papers.placementPaper()
    val courseList = courses.courses(SUBJECT_ID).first()
    val course = pickQuickCourse(courseList, settings.settings.value.currentCourseId)
    val tree = course?.let { courses.tree(it.id).first() }
    QuickCheckPlan(
        paper = quickCheckPaper(source, count),
        courseId = course?.id.orEmpty(),
        firstLessonNodeId = tree?.let(::firstLessonNodeId),
    )
} catch (e: CancellationException) {
    throw e
} catch (_: Exception) {
    null
}

/** 跳过测试：直接把当前课程第一课设为起点，并把当前课程写回设置。 */
internal suspend fun startQuickCheckFromFirstLesson(
    settings: SettingsRepository,
    localProgress: LocalProgress,
    plan: QuickCheckPlan,
): Boolean {
    val nodeId = plan.firstLessonNodeId ?: return false
    localProgress.startFrom(plan.courseId, nodeId)
    settings.update { it.copy(currentCourseId = plan.courseId) }
    return true
}

/** 交卷后：按服务端建议课程 / 起始节点设定本机进度；没有节点时退到该课程第一课。 */
internal suspend fun applyQuickCheckOutcome(
    courses: CourseRepository,
    settings: SettingsRepository,
    localProgress: LocalProgress,
    outcome: PlacementOutcome,
): Boolean {
    val nodeId = outcome.startNodeId ?: firstLessonFor(courses, outcome.courseId) ?: return false
    localProgress.startFrom(outcome.courseId, nodeId)
    settings.update { it.copy(currentCourseId = outcome.courseId) }
    return true
}

/**
 * 结果页「开始学习」要直接打开的课时：起点节点本身就是 lesson / review 时取 payload.lessonId。
 * 节点不是课时（例如测验）、没有 lessonId 或取不到课程树时返回 null，调用方退回学习路径。
 */
internal suspend fun quickCheckLessonRoute(
    courses: CourseRepository,
    outcome: PlacementOutcome,
): Route.LessonRoute? {
    if (outcome.courseId.isBlank()) return null
    val nodeId = outcome.startNodeId ?: firstLessonFor(courses, outcome.courseId) ?: return null
    val node = try {
        courses.tree(outcome.courseId).first().nodes.firstOrNull { it.id == nodeId }
    } catch (e: CancellationException) {
        throw e
    } catch (_: Exception) {
        null
    } ?: return null
    val lessonId = (node.payload["lessonId"] as? JsonPrimitive)
        ?.takeIf { it.isString }
        ?.content
        ?.takeIf { it.isNotBlank() }
        ?: return null
    return Route.LessonRoute(outcome.courseId, nodeId, lessonId)
}

private suspend fun firstLessonFor(courses: CourseRepository, courseId: String): String? = try {
    firstLessonNodeId(courses.tree(courseId).first())
} catch (e: CancellationException) {
    throw e
} catch (_: Exception) {
    null
}

private const val UNTIMED = "untimed"
private const val FREE = "free"
