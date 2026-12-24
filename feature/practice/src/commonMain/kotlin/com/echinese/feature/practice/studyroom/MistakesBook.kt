package com.echinese.feature.practice.studyroom

import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import com.echinese.core.data.api.Repositories
import com.echinese.core.data.learning.CloudLearningApi
import com.echinese.core.data.learning.CloudMistakeEntryDto
import com.echinese.core.data.learning.CloudMistakeStatus
import com.echinese.core.designsystem.components.basic.ChipTone
import com.echinese.core.designsystem.components.shelf.BookTabUi
import com.echinese.core.designsystem.i18n.LocalStrings
import com.echinese.core.designsystem.i18n.Strings
import com.echinese.core.designsystem.slot.AiSlot
import com.echinese.core.designsystem.slot.BookStatus
import com.echinese.core.designsystem.slot.BookType
import com.echinese.core.model.ai.AiSlots
import com.echinese.core.model.course.Item
import com.echinese.core.model.course.LessonOutline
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
import kotlinx.coroutines.launch

/*
 * 积累层的「错题本」（BookSpec.type = mistakes）。
 *
 * - REQ-022：已登录非游客且注入 [CloudLearningApi] 并返回非空云端三源错题时，展示课内 / 模考 / 摸底标签并支持标记已掌握 / 归档；
 * - 404 / 离线 / 游客 / 云端空时 100% 无缝回退本地错题本（含 REQ-010 兜底行与 AI 插槽 notebook.item）。
 */

/** 错题本：最近一次答错、还没到「掌握」的考点，按最近更新时间倒序（任务卡 B-1）。 */
internal fun mistakeStates(states: Map<String, KnowledgeState>): List<KnowledgeState> =
    states.values
        .filter { state -> state.lastWrongItemId != null && state.mastery < MASTERED_LIMIT && !state.mastered }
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
    /** 兜底行（考点内容取不到，REQ-010）的 id：点行去错题重做，而不是考点详情。 */
    val fallbackIds: Set<String> = emptySet(),
    /** REQ-022：云端三源错题本模式（已登录且服务端返回非空错题时启用）。 */
    val cloudMode: Boolean = false,
    val cloudMistakes: List<CloudMistakeEntryDto> = emptyList(),
    val cloudSourceFilter: String? = null,
    val cloudUpdatingIds: Set<String> = emptySet(),
)

/** 页面自己的筛选状态（当前章节）。 */
internal data class MistakesFilters(
    val chapter: MistakesChapter = MistakesChapter.Lesson,
    val expandedId: String? = null,
)

internal class MistakesBookModel(
    private val repos: Repositories,
    private val cloudLearning: CloudLearningApi? = null,
) {
    private val filters = MutableStateFlow(MistakesFilters())
    private val cloud = MutableStateFlow(CloudMistakesState())

    @OptIn(ExperimentalCoroutinesApi::class)
    val state: Flow<MistakesBookState> = flow {
        loadInitialCloudMistakes()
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
            cloud,
        ) { states, lessonsProgress, filter, cloudState ->
            MistakesInput(states, lessonsProgress, filter, cloudState)
        }
            .mapLatest { input ->
                if (input.cloud.active) {
                    val nonArchived = input.cloud.items.filterNot { it.status == CloudMistakeStatus.ARCHIVED }
                    MistakesBookState(
                        loaded = true,
                        total = nonArchived.size,
                        pending = nonArchived.count { it.status == CloudMistakeStatus.ACTIVE },
                        chapter = input.filter.chapter,
                        cloudMode = true,
                        cloudMistakes = filterCloudMistakes(input.cloud.items, input.cloud.sourceFilter),
                        cloudSourceFilter = input.cloud.sourceFilter,
                        cloudUpdatingIds = input.cloud.updatingIds,
                    )
                } else {
                    val lessons = withLessonIds(bookLessons(outline, input.lessonProgress), outline)
                    val wrongStates = input.states.values.filter { it.lastWrongItemId != null }
                    val points = loadStudyRoomOrNull {
                        repos.syllabus.pointsByIds(wrongStates.map { it.pointId })
                    }.orEmpty().associateBy { it.id }
                    val items = loadStudyRoomOrNull {
                        repos.courses.items(wrongStates.mapNotNull { it.lastWrongItemId }.distinct())
                    }.orEmpty()
                    val entries = mistakeEntries(input.states, lessons, qtypeOfItem(items))
                    val context = MistakeRowContext(points, items.associateBy { it.id }, outlineLessons(outline), strings, lang)
                    MistakesBookState(
                        loaded = true,
                        total = entries.size,
                        pending = entries.count { !it.reviewed },
                        chapter = input.filter.chapter,
                        rows = mistakeRows(
                            entries = entries,
                            chapter = input.filter.chapter,
                            context = context,
                            states = input.states,
                            lessons = lessons,
                            qtypes = qtypes,
                            expandedId = input.filter.expandedId,
                        ),
                        wrongItemIds = entries.associate { it.pointId to it.lastWrongItemId },
                        expandedId = input.filter.expandedId,
                        fallbackIds = entries.map { it.pointId }.filter { it !in points }.toSet(),
                    )
                }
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

    /** 云端错题按来源筛选（null 表示全部）。 */
    fun selectCloudSource(sourceKind: String?) {
        cloud.update { it.copy(sourceFilter = sourceKind) }
    }

    /** 更新单条云端错题状态（mastered / archived）；失败静默保持原状。 */
    suspend fun updateCloudStatus(mistakeId: String, status: String): Boolean {
        val api = cloudLearning ?: return false
        cloud.update { it.copy(updatingIds = it.updatingIds + mistakeId) }
        return try {
            val updated = loadStudyRoomOrNull { api.updateMistakeStatus(mistakeId, status) } ?: return false
            cloud.update { current ->
                current.copy(
                    items = current.items.map { item -> if (item.id == mistakeId) updated else item },
                )
            }
            true
        } finally {
            cloud.update { it.copy(updatingIds = it.updatingIds - mistakeId) }
        }
    }

    private suspend fun loadInitialCloudMistakes() {
        val api = cloudLearning ?: return
        val session = repos.account.session.value
        if (session == null || session.guest) return
        val locale = repos.settings.settings.value.explainLang
        val remote = loadStudyRoomOrNull {
            api.mistakes(locale = locale, limit = CloudLearningApi.MAX_PAGE_LIMIT)
        }
        val items = remote?.items.orEmpty()
        if (items.isNotEmpty()) {
            cloud.value = CloudMistakesState(active = true, items = items)
        }
    }
}

/** 题 id → 题型 id（只保留有 qtypeId 的题）。 */
private fun qtypeOfItem(items: List<Item>): Map<String, String> =
    items.mapNotNull { item -> item.qtypeId?.let { item.id to it } }.toMap()

/** 生成错题行要用的内容：考点、错题本身（兜底标题）、大纲里的课（兜底课名）与文案。 */
private class MistakeRowContext(
    val points: Map<String, KnowledgePoint>,
    val items: Map<String, Item>,
    val outlineLessons: Map<String, LessonOutline>,
    val strings: Strings,
    val lang: String,
)

/** combine 里一起拿到的输入。 */
private data class MistakesInput(
    val states: Map<String, KnowledgeState>,
    val lessonProgress: List<LessonProgress>,
    val filter: MistakesFilters,
    val cloud: CloudMistakesState,
)

/**
 * 分组 → 列表行：每组先一行标题（标题 + 「n 道」），再是组内错题行。
 * 已经复习的行加「已复习」标签、待复习的行加「待复习」标签（用 token 语义色，不写死颜色）。
 */
private fun mistakeRows(
    entries: List<MistakeEntry>,
    chapter: MistakesChapter,
    context: MistakeRowContext,
    states: Map<String, KnowledgeState>,
    lessons: Map<String, BookLesson>,
    qtypes: List<KnowledgePoint.QuestionType>,
    expandedId: String?,
): List<BookRowData> {
    val strings = context.strings
    val lang = context.lang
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
        // REQ-010：每条错题都有一行，考点内容取不到时用题干摘要 / 课名兜底，与分组计数一致。
        val rows = group.entries.map { entry ->
            context.points[entry.pointId]?.let { point -> bookRow(point, states[entry.pointId], lessons) }?.copy(
                tagKey = mistakeStatusKey(entry),
                tagTone = if (entry.reviewed) ChipTone.Grey else ChipTone.Pend,
                expandable = true,
                expanded = entry.pointId == expandedId,
                wide = true,
            ) ?: fallbackMistakeRow(
                entry = entry,
                item = context.items[entry.lastWrongItemId],
                lesson = context.outlineLessons[entry.pointId],
                strings = strings,
                lang = lang,
                expandedId = expandedId,
            )
        }
        listOf(header) + rows
    }
}

/** 资料层的「错题本」插件：书架上的封面状态和点开后的页面。 */
class MistakesBook(
    private val repos: Repositories,
    private val cloudLearning: CloudLearningApi? = null,
) : BookType {
    override val type = MISTAKES_BOOK_ID

    override suspend fun status(book: BookSpec): BookStatus {
        val session = repos.account.session.value
        val cloudPending = if (session != null && !session.guest && cloudLearning != null) {
            loadStudyRoomOrNull {
                cloudLearning.mistakes(status = CloudMistakeStatus.ACTIVE, limit = CloudLearningApi.MAX_PAGE_LIMIT)
            }?.items?.takeIf { it.isNotEmpty() }?.count { it.status == CloudMistakeStatus.ACTIVE }
        } else {
            null
        }
        val pending = cloudPending ?: run {
            val states = loadStudyRoomOrNull { repos.study.knowledgeStates().first() }.orEmpty()
            // REQ-010：封面计数与页面 pending 同一口径（去重后的错题里还没复习的）。
            mistakePendingCount(states)
        }
        val s = studyRoomStrings(repos)
        return BookStatus(
            caption = s.format("studyroom.mistakes.caption", pending),
            // 金色书签 = 这本书里有待办（原型：错题本、生词本有书签，收藏没有）。
            bookmark = pending > 0,
        )
    }

    @Composable
    override fun Content(book: BookSpec, nav: Navigator) {
        val model = remember(repos, book.id, cloudLearning) { MistakesBookModel(repos, cloudLearning) }
        val state by model.state.collectAsState(MistakesBookState())
        val scope = rememberCoroutineScope()
        MistakesBookPage(
            book = book,
            state = state,
            nav = nav,
            onChapter = model::selectChapter,
            onExpand = model::toggleExpanded,
            onCloudSource = model::selectCloudSource,
            onCloudStatus = { id, status -> scope.launch { model.updateCloudStatus(id, status) } },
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
    onCloudSource: (String?) -> Unit = {},
    onCloudStatus: (String, String) -> Unit = { _, _ -> },
) {
    val s = LocalStrings.current
    BookTemplatePage(
        book = book,
        caption = s.format("studyroom.book.mistakes.caption", state.total, state.pending),
        progress = null,
        rows = state.rows,
        practiceCount = state.pending,
        tabs = if (state.cloudMode) {
            emptyList()
        } else {
            MistakesChapter.CHAPTERS.map { chapter ->
                BookTabUi(
                    id = chapter.key,
                    label = s["studyroom.mistakes.chapter.${chapter.key}"],
                    selected = chapter == state.chapter,
                )
            }
        },
        filters = if (state.cloudMode) cloudSourceFilters(state.cloudSourceFilter, s) else emptyList(),
        onBack = { nav.back() },
        onPractice = { nav.go(Route.ReviewRoute(REVIEW_SOURCE_WRONG)) },
        onPoint = { pointId ->
            // 兜底行没有考点详情：直接去错题重做（与「练这些」同一条路径）。
            nav.go(if (pointId in state.fallbackIds) Route.ReviewRoute(REVIEW_SOURCE_WRONG) else Route.PointRoute(pointId))
        },
        onTab = { tabId -> MistakesChapter.CHAPTERS.firstOrNull { it.key == tabId }?.let(onChapter) },
        onFilter = { filterId -> onCloudSource(if (filterId == CLOUD_SOURCE_ALL) null else filterId) },
        onExpand = onExpand,
        rowExtra = { pointId ->
            state.wrongItemIds[pointId]?.let { itemId ->
                AiSlot(AiSlots.NOTEBOOK_ITEM, notebookPayload(pointId, itemId))
            }
        },
        body = if (state.cloudMode) {
            {
                CloudMistakesBody(
                    items = state.cloudMistakes,
                    updatingIds = state.cloudUpdatingIds,
                    emptyText = s["studyroom.book.empty"],
                    onMarkMastered = { id -> onCloudStatus(id, CloudMistakeStatus.MASTERED) },
                    onArchive = { id -> onCloudStatus(id, CloudMistakeStatus.ARCHIVED) },
                )
            }
        } else {
            null
        },
    )
}
