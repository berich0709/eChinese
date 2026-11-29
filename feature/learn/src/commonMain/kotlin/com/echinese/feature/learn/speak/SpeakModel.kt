package com.echinese.feature.learn.speak

import com.echinese.core.data.api.Repositories
import com.echinese.core.model.LocalizedText
import com.echinese.core.model.course.CourseOutline
import com.echinese.core.model.course.LessonOutline
import com.echinese.core.model.course.SectionKind
import com.echinese.core.model.study.Goal
import com.echinese.core.model.study.Purpose
import com.echinese.core.model.syllabus.KnowledgePoint
import com.echinese.core.model.syllabus.PointKind
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.update

/*
 * 口语 Tab 的状态与分组逻辑（纯函数 + 一个只读仓库的 Model）。
 *
 * 话题 = 考纲里的 KnowledgePoint.Topic；话题下的情景对话 = 课程大纲里「dialogue 环节所属的课」：
 * CourseOutline → 单元 CourseUnit.topicIds → 该单元里 sections 含 kind = dialogue 的课。
 * 单元没有 topicIds（或 topicIds 在考纲里找不到）时用单元标题当话题；没有对话环节的单元不出现。
 * 级别从课程仓库里有课程的级别取，默认目标级别；筛选状态是不可变数据，界面只读 [SpeakUiState]。
 */

/** 一条情景对话：一课里的 dialogue 环节（点开后由课时播放器播 [SectionKind.DIALOGUE]）。 */
internal data class SpeakDialogueUi(
    val lessonId: String,
    val title: LocalizedText = LocalizedText.Empty,
    /** 这一课的场景说明（大纲 scene，数据里的内容）。 */
    val scene: LocalizedText = LocalizedText.Empty,
    /** dialogue 环节预计分钟（环节没给时退回整课预计分钟）。 */
    val minutes: Int = 0,
)

/** 一个话题组：标题来自 Topic（没有时用单元标题），下面按课序排情景对话。 */
internal data class SpeakTopicUi(
    val id: String,
    val title: LocalizedText = LocalizedText.Empty,
    val dialogues: List<SpeakDialogueUi> = emptyList(),
) {
    /** 组内对话的预计总时长（分钟）。 */
    val minutes: Int get() = dialogues.sumOf { it.minutes }
}

/** 口语页的不可变状态；[loaded] 为 false 时只显示壳层，不渲染假数据。 */
internal data class SpeakUiState(
    val loaded: Boolean = false,
    /** 没有目标：整页一张引导卡（没有目标就不知道默认级别）。 */
    val goalMissing: Boolean = false,
    val level: Int = 0,
    /** 有课程可用的级别（按升序），用于 ⇄ 切换。 */
    val levels: List<Int> = emptyList(),
    /** 当前级别对应的课程 id；点情景对话时拼 LessonRoute 用。 */
    val courseId: String = "",
    val topics: List<SpeakTopicUi> = emptyList(),
) {
    val dialogueCount: Int get() = topics.sumOf { it.dialogues.size }
}

/** HSK 级别范围（口语只允许在 1–9 里切换）。 */
internal const val MIN_SPEAK_LEVEL = 1
internal const val MAX_SPEAK_LEVEL = 9

/** 单元没有可用话题时的组 id 前缀（不会和 Topic 的 T- 前缀冲突）。 */
internal const val UNIT_TOPIC_PREFIX = "unit:"

/**
 * 把课程大纲与考纲话题拼成话题分组（纯函数，单测直接调用）。
 *
 * - 单元按 order、课按 order 排，不依赖仓库返回顺序；
 * - 只收 sections 里有 [SectionKind.DIALOGUE] 的课；整个单元没有对话时不出现；
 * - 一个单元有多个 topicIds 时取第一个在考纲里找得到且有标题的 Topic 当话题（不把同一课重复放进多个话题）；
 *   找不到时该单元用单元标题自成一组；
 * - 多个单元落在同一个话题时合并成一组，课按单元顺序累加。
 */
internal fun speakTopics(outline: CourseOutline?, topicPoints: List<KnowledgePoint>): List<SpeakTopicUi> {
    if (outline == null) return emptyList()
    val knownTopics = topicPoints.filterIsInstance<KnowledgePoint.Topic>().associateBy { it.id }
    val dialogues = LinkedHashMap<String, MutableList<SpeakDialogueUi>>()
    val titles = LinkedHashMap<String, LocalizedText>()
    outline.units.sortedBy { it.order }.forEach { unit ->
        val unitDialogues = unit.lessons.sortedBy { it.order }.mapNotNull { lesson -> dialogueUi(lesson) }
        if (unitDialogues.isEmpty()) return@forEach
        val topic = unit.topicIds.firstNotNullOfOrNull { id ->
            knownTopics[id]?.takeIf { it.title != LocalizedText.Empty }
        }
        val groupId = topic?.id ?: (UNIT_TOPIC_PREFIX + unit.id)
        titles.getOrPut(groupId) { topic?.title ?: unit.title }
        dialogues.getOrPut(groupId) { mutableListOf() } += unitDialogues
    }
    return dialogues.map { (id, rows) -> SpeakTopicUi(id = id, title = titles.getValue(id), dialogues = rows) }
}

/** 一课 → 一条情景对话；没有 dialogue 环节时返回 null。 */
private fun dialogueUi(lesson: LessonOutline): SpeakDialogueUi? {
    val section = lesson.sections.firstOrNull { it.kind == SectionKind.DIALOGUE } ?: return null
    return SpeakDialogueUi(
        lessonId = lesson.id,
        title = lesson.title,
        scene = lesson.scene,
        minutes = if (section.estMinutes > 0) section.estMinutes else lesson.estMinutes,
    )
}

/** 把大纲与话题拼成整页状态（纯函数，单测直接调用）。 */
internal fun speakUiState(
    level: Int,
    levels: List<Int>,
    courseId: String,
    outline: CourseOutline?,
    topicPoints: List<KnowledgePoint>,
): SpeakUiState = SpeakUiState(
    loaded = true,
    level = level,
    levels = levels,
    courseId = courseId,
    topics = speakTopics(outline, topicPoints),
)

/** 默认级别：目标级别有课程就用它；否则用不超过目标的最高级别；都没有时用第一个。 */
internal fun defaultSpeakLevel(goalLevel: Int, levels: List<Int>): Int {
    if (levels.isEmpty()) return goalLevel.coerceIn(MIN_SPEAK_LEVEL, MAX_SPEAK_LEVEL)
    return when {
        goalLevel in levels -> goalLevel
        else -> levels.lastOrNull { it <= goalLevel } ?: levels.first()
    }
}

/** ⇄ 切换：在 [levels] 里循环；当前级别不在列表里时回到第一个。 */
internal fun nextSpeakLevel(levels: List<Int>, current: Int): Int {
    if (levels.isEmpty()) return current
    val index = levels.indexOf(current)
    return if (index < 0) levels.first() else levels[(index + 1) % levels.size]
}

/**
 * 口语页的 Model：目标变化时重新取级别、课程与大纲；级别筛选变化只重取当前级别的数据。
 * 任何一次读仓库失败都按空数据降级，不阻塞整页；协程取消照常抛出。
 */
internal class SpeakModel(private val repos: Repositories) {
    private val levelFilter = MutableStateFlow<Int?>(null)

    @OptIn(ExperimentalCoroutinesApi::class)
    val state: Flow<SpeakUiState> = repos.study.goal()
        .flatMapLatest { goal ->
            if (goal == null) flowOf(SpeakUiState(loaded = true, goalMissing = true)) else speakFlow(goal)
        }
        .distinctUntilChanged()

    /** 切级别；下一次取数按新级别重新取课程与大纲。 */
    fun selectLevel(level: Int) {
        if (level !in MIN_SPEAK_LEVEL..MAX_SPEAK_LEVEL) return
        levelFilter.update { level }
    }

    private fun speakFlow(goal: Goal): Flow<SpeakUiState> = flow {
        val levels = loadSpeakOrNull { repos.courses.courses() }.orEmpty()
            .map { course -> course.level }
            .filter { level -> level in MIN_SPEAK_LEVEL..MAX_SPEAK_LEVEL }
            .distinct()
            .sorted()
        val fallbackLevel = defaultSpeakLevel(goal.level, levels)
        emitAll(
            levelFilter.flatMapLatest { selected ->
                val level = selected?.takeIf { it in levels } ?: fallbackLevel
                flow {
                    val purpose = Purpose.primary(goal.purposes)
                    val course = loadSpeakOrNull { repos.courses.courseForLevel(level, purpose) }
                    if (course == null) {
                        emit(SpeakUiState(loaded = true, level = level, levels = levels))
                    } else {
                        val outline = loadSpeakOrNull { repos.courses.outline(course.id) }
                        val topics = loadSpeakOrNull {
                            repos.syllabus.points(level, PointKind.TOPIC).first()
                        }.orEmpty()
                        emit(speakUiState(level, levels, course.id, outline, topics))
                    }
                }
            },
        )
    }
}

/** 辅助请求失败返回 null；协程取消照常抛出。 */
private suspend fun <T> loadSpeakOrNull(block: suspend () -> T): T? = try {
    block()
} catch (error: CancellationException) {
    throw error
} catch (_: Exception) {
    null
}
