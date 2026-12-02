package com.echinese.feature.practice.studyroom

import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import com.echinese.core.data.api.Repositories
import com.echinese.core.designsystem.components.basic.ChipTone
import com.echinese.core.designsystem.components.shelf.BookTabUi
import com.echinese.core.designsystem.i18n.LocalStrings
import com.echinese.core.designsystem.i18n.Strings
import com.echinese.core.designsystem.slot.AiSlot
import com.echinese.core.designsystem.slot.BookStatus
import com.echinese.core.designsystem.slot.BookType
import com.echinese.core.model.ai.AiSlots
import com.echinese.core.model.course.Item
import com.echinese.core.model.ext.Navigator
import com.echinese.core.model.route.Route
import com.echinese.core.model.study.KnowledgeState
import com.echinese.core.model.study.LessonProgress
import com.echinese.core.model.studyroom.BookSpec
import com.echinese.core.model.syllabus.KnowledgePoint
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.mapLatest
import kotlinx.coroutines.flow.update

/*
 * 积累层的「错题本」（BookSpec.type = mistakes）。
 *
 * 数据：knowledgeStates() 里 lastWrongItemId != null 的考点（最近答错过），含已经复习（已掌握）的；
 * 章节「按课 / 按题型」两种分组，状态只有「待复习 / 已复习」，不显示分数或 XP。
 * 按题型分组用最近那道错题的 qtypeId，题型名来自考纲 questionTypes；找不到时归入「其他」。
 * 行展开后放 AI 插槽 notebook.item（payload 含 pointId / lastWrongItemId），宿主由 shell 提供。
 * 「练这些」走复习页的错题来源（Route.ReviewRoute("wrong")），与学习页的错题重做同一条路径。
 */

/** 错题本：最近一次答错、还没到「掌握」的考点，按最近更新时间倒序（任务卡 B-1；封面待重做数用它）。 */
internal fun mistakeStates(states: Map<String, KnowledgeState>): List<KnowledgeState> =
    states.values
        .filter { state -> state.lastWrongItemId != null && state.mastery < MASTERED_LIMIT }
        .sortedWith(compareByDescending<KnowledgeState> { it.updatedAt }.thenBy { it.pointId })

/** 错题本的行：掌握状态 → 行（考点内容取不到时跳过，不显示半行）。 */
internal fun mistakeRows(
    states: Map<String, KnowledgeState>,
    points: Map<String, KnowledgePoint>,
    lessons: Map<String, BookLesson>,
): List<BookRowData> = mistakeStates(states).mapNotNull { state ->
    points[state.pointId]?.let { point -> bookRow(point, state, lessons) }
}

/** 错题本的整页状态：[total] 是最近答错过的考点数（含已经复习的），[pending] 是还没复习的。 */
internal data class MistakesBookState(
    val loaded: Boolean = false,
    val total: Int = 0,
    val pending: Int = 0,
    val chapter: MistakesChapter = MistakesChapter.Lesson,
    val rows: List<BookRowData> = emptyList(),
    /** 行 id（考点 id）→ 最近答错的那道题，行展开时给 AI 插槽用。 */
    val wrongItemIds: Map<String, String> = emptyMap(),
    val expandedId: String? = null,
)

/** 页面自己的筛选状态（当前章节）。 */
internal data class MistakesFilters(
    val chapter: MistakesChapter = MistakesChapter.Lesson,
    val expandedId: String? = null,
)

internal class MistakesBookModel(private val repos: Repositories) {
    private val filters = MutableStateFlow(MistakesFilters())

    @OptIn(ExperimentalCoroutinesApi::class)
    val state: Flow<MistakesBookState> = flow {
        val level = studyLevel(repos)
        val course = loadStudyRoomOrNull { repos.courses.courseForLevel(level, studyPurpose(repos)) }
        val outline = course?.let { loadStudyRoomOrNull { repos.courses.outline(it.id) } }
        val progress = if (course == null) {
            flowOf(emptyList())
        } else {
            studyRoomFlowOf({ repos.study.lessonProgress(course.id) }, emptyList())
        }
        val qtypes = loadStudyRoomOrNull { repos.syllabus.questionTypes(level) }.orEmpty()
        val strings = studyRoomStrings(repos)
        val lang = repos.settings.settings.value.uiLang
        combine(
            studyRoomFlowOf({ repos.study.knowledgeStates() }, emptyMap()),
            progress,
            filters,
        ) { states, lessonsProgress, filter -> MistakesInput(states, lessonsProgress, filter) }
            .mapLatest { input ->
                val lessons = bookLessons(outline, input.lessonProgress)
                val wrongStates = input.states.values.filter { it.lastWrongItemId != null }
                val points = loadStudyRoomOrNull {
                    repos.syllabus.pointsByIds(wrongStates.map { it.pointId })
                }.orEmpty().associateBy { it.id }
                val items = loadStudyRoomOrNull {
                    repos.courses.items(wrongStates.mapNotNull { it.lastWrongItemId }.distinct())
                }.orEmpty()
                val entries = mistakeEntries(input.states, lessons, qtypeOfItem(items))
                MistakesBookState(
                    loaded = true,
                    total = entries.size,
                    pending = entries.count { !it.reviewed },
                    chapter = input.filter.chapter,
                    rows = mistakeRows(
                        entries = entries,
                        chapter = input.filter.chapter,
                        points = points,
                        states = input.states,
                        lessons = lessons,
                        qtypes = qtypes,
                        strings = strings,
                        lang = lang,
                        expandedId = input.filter.expandedId,
                    ),
                    wrongItemIds = entries.associate { it.pointId to it.lastWrongItemId },
                    expandedId = input.filter.expandedId,
                )
            }
            .distinctUntilChanged()
            .collect { emit(it) }
    }

    fun selectChapter(chapter: MistakesChapter) {
        filters.update { it.copy(chapter = chapter, expandedId = null) }
    }

    /** 点行尾「展开 / 收起」：同一时间只展开一行。 */
    fun toggleExpanded(pointId: String) {
        filters.update { current ->
            current.copy(expandedId = if (current.expandedId == pointId) null else pointId)
        }
    }
}

/** 题 id → 题型 id（只保留有 qtypeId 的题）。 */
private fun qtypeOfItem(items: List<Item>): Map<String, String> =
    items.mapNotNull { item -> item.qtypeId?.let { item.id to it } }.toMap()

/** combine 里一起拿到的三份输入。 */
private data class MistakesInput(
    val states: Map<String, KnowledgeState>,
    val lessonProgress: List<LessonProgress>,
    val filter: MistakesFilters,
)

/**
 * 分组 → 列表行：每组先一行标题（标题 + 「n 道」），再是组内错题行。
 * 已经复习的行加「已复习」标签、待复习的行加「待复习」标签（用 token 语义色，不写死颜色）。
 */
private fun mistakeRows(
    entries: List<MistakeEntry>,
    chapter: MistakesChapter,
    points: Map<String, KnowledgePoint>,
    states: Map<String, KnowledgeState>,
    lessons: Map<String, BookLesson>,
    qtypes: List<KnowledgePoint.QuestionType>,
    strings: Strings,
    lang: String,
    expandedId: String?,
): List<BookRowData> {
    val qtypeNames = qtypes.associate { it.id to it.name }
    return mistakeGroups(entries, chapter).flatMap { group ->
        val title = when (chapter) {
            MistakesChapter.Lesson -> group.lessonOrder
                ?.let { order -> strings.format("studyroom.mistakes.group.lesson", order) }

            MistakesChapter.Qtype -> group.qtypeId
                ?.let { qtypeId -> qtypeNames[qtypeId]?.get(lang) }
                ?.takeIf { it.isNotBlank() }
        } ?: strings["studyroom.mistakes.group.other"]
        val header = BookRowData(
            id = "group:${group.key}",
            hanzi = title,
            meta = strings.format("studyroom.mistakes.group.count", group.entries.size),
            header = true,
        )
        val rows = group.entries.mapNotNull { entry ->
            val point = points[entry.pointId] ?: return@mapNotNull null
            bookRow(point, states[entry.pointId], lessons)?.copy(
                tagKey = mistakeStatusKey(entry),
                tagTone = if (entry.reviewed) ChipTone.Grey else ChipTone.Pend,
                expandable = true,
                expanded = entry.pointId == expandedId,
                wide = true,
            )
        }
        listOf(header) + rows
    }
}

/** 资料层的「错题本」插件：书架上的封面状态和点开后的页面。 */
class MistakesBook(private val repos: Repositories) : BookType {
    override val type = MISTAKES_BOOK_ID

    override suspend fun status(book: BookSpec): BookStatus {
        val states = loadStudyRoomOrNull { repos.study.knowledgeStates().first() }.orEmpty()
        val pending = mistakeStates(states).size
        val s = studyRoomStrings(repos)
        return BookStatus(
            caption = s.format("studyroom.mistakes.caption", pending),
            // 金色书签 = 这本书里有待办（原型：错题本、生词本有书签，收藏没有）。
            bookmark = pending > 0,
        )
    }

    @Composable
    override fun Content(book: BookSpec, nav: Navigator) {
        val model = remember(repos, book.id) { MistakesBookModel(repos) }
        val state by model.state.collectAsState(MistakesBookState())
        MistakesBookPage(
            book = book,
            state = state,
            nav = nav,
            onChapter = model::selectChapter,
            onExpand = model::toggleExpanded,
        )
    }
}

@Composable
internal fun MistakesBookPage(
    book: BookSpec,
    state: MistakesBookState,
    nav: Navigator,
    onChapter: (MistakesChapter) -> Unit = {},
    onExpand: (String) -> Unit = {},
) {
    val s = LocalStrings.current
    BookTemplatePage(
        book = book,
        caption = s.format("studyroom.book.mistakes.caption", state.total, state.pending),
        progress = null,
        rows = state.rows,
        practiceCount = state.pending,
        tabs = MistakesChapter.CHAPTERS.map { chapter ->
            BookTabUi(
                id = chapter.key,
                label = s["studyroom.mistakes.chapter.${chapter.key}"],
                selected = chapter == state.chapter,
            )
        },
        onBack = { nav.back() },
        onPractice = { nav.go(Route.ReviewRoute(REVIEW_SOURCE_WRONG)) },
        onPoint = { pointId -> nav.go(Route.PointRoute(pointId)) },
        onTab = { tabId -> MistakesChapter.CHAPTERS.firstOrNull { it.key == tabId }?.let(onChapter) },
        onExpand = onExpand,
        rowExtra = { pointId ->
            state.wrongItemIds[pointId]?.let { itemId ->
                AiSlot(AiSlots.NOTEBOOK_ITEM, notebookPayload(pointId, itemId))
            }
        },
    )
}
