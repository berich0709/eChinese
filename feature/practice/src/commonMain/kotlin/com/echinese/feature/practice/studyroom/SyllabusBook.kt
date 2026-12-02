package com.echinese.feature.practice.studyroom

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import com.echinese.core.data.api.Repositories
import com.echinese.core.designsystem.components.shelf.BookFilterUi
import com.echinese.core.designsystem.components.shelf.BookTabUi
import com.echinese.core.designsystem.components.text.EText
import com.echinese.core.designsystem.components.text.TextStyles
import com.echinese.core.designsystem.i18n.LocalExplainLang
import com.echinese.core.designsystem.i18n.LocalStrings
import com.echinese.core.designsystem.i18n.Strings
import com.echinese.core.designsystem.slot.BookStatus
import com.echinese.core.designsystem.slot.BookType
import com.echinese.core.designsystem.tokens.LocalTokens
import com.echinese.core.model.ext.Navigator
import com.echinese.core.model.course.PlayIds
import com.echinese.core.model.route.Route
import com.echinese.core.model.studyroom.BookSpec
import com.echinese.core.model.syllabus.KnowledgePoint
import com.echinese.core.model.syllabus.LevelProfile
import com.echinese.core.model.syllabus.LevelProfiles
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/*
 * 资料层的「HSK 考纲」（BookSpec.type = syllabus）。
 *
 * 数据：目标级别（或 BookSpec.params.level）的考纲考点，章节 = 词汇 / 汉字 / 语法 / 题型；
 * 每行带掌握度与「第 n 课学过 / 会学」（B-1 的算法，大纲来自当前级别课程）。
 * 封面进度 = 词汇 / 汉字 / 语法的已掌握比例；「练这些」照知识库 PointsEntry 的写法，
 * 从当前级别课程里给每行考点各取一道可判分的题，播放 id 用 PlayIds.items("points", 题 id)。
 */

/** 考纲的 id（= StudyRoomConfig.DEFAULT 里的 BookSpec.id）。 */
internal const val SYLLABUS_BOOK_ID = "syllabus"

/** 页面自己的筛选状态（当前章节 + 词汇章节的分组方式）。 */
internal data class SyllabusFilters(
    val chapter: SyllabusChapter = SyllabusChapter.Words,
    val group: SyllabusGroup = SyllabusGroup.Lesson,
)

/** 考纲的整页状态（不可变）；[rows] 在主题分组时含分组标题行。 */
internal data class SyllabusBookState(
    val loaded: Boolean = false,
    val level: Int = 0,
    val chapter: SyllabusChapter = SyllabusChapter.Words,
    val group: SyllabusGroup = SyllabusGroup.Lesson,
    val rows: List<BookRowData> = emptyList(),
    val progress: BookProgress = BookProgress(),
)

internal class SyllabusBookModel(
    private val repos: Repositories,
    private val book: BookSpec,
) {
    private val filters = MutableStateFlow(SyllabusFilters())

    val state: Flow<SyllabusBookState> = flow {
        emit(SyllabusBookState())
        val level = syllabusLevel(book, studyLevel(repos))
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
            studyRoomFlowOf({ repos.syllabus.points(level, null) }, emptyList()),
            studyRoomFlowOf({ repos.study.knowledgeStates() }, emptyMap()),
            progress,
            filters,
        ) { points, states, lessonProgress, filter ->
            val lessons = bookLessons(outline, lessonProgress)
            SyllabusBookState(
                loaded = true,
                level = level,
                chapter = filter.chapter,
                group = filter.group,
                rows = syllabusRowsFor(points, states, lessons, filter, qtypes, strings, lang),
                progress = bookProgress(points, states),
            )
        }
            .distinctUntilChanged()
            .collect { emit(it) }
    }

    fun selectChapter(chapter: SyllabusChapter) {
        // 切走再切回词汇章节时保留上次的分组方式；只有词汇章节显示分组筛选。
        filters.update { it.copy(chapter = chapter) }
    }

    /** 词汇章节的分组：按课 / 按主题。 */
    fun selectGroup(group: SyllabusGroup) {
        filters.update { it.copy(group = group) }
    }

    /** 「练这些」：当前章节的行 → 每行一道可判分的题；题型章节不练。 */
    suspend fun practice(): PracticeTarget? {
        val filter = filters.value
        if (filter.chapter == SyllabusChapter.Qtypes) return null
        val level = syllabusLevel(book, studyLevel(repos))
        val points = loadStudyRoomOrNull { repos.syllabus.points(level, null).first() }.orEmpty()
        val states = loadStudyRoomOrNull { repos.study.knowledgeStates().first() }.orEmpty()
        val strings = studyRoomStrings(repos)
        val lang = repos.settings.settings.value.uiLang
        val rows = syllabusRowsFor(points, states, emptyMap(), filter, emptyList(), strings, lang)
        return practiceTargetForPoints(repos, rows.filter { !it.header }.map { it.id })
    }
}

/** 资料层的「HSK 考纲」插件：书架上的封面状态和点开后的页面。 */
class SyllabusBook(private val repos: Repositories) : BookType {
    override val type = SYLLABUS_BOOK_ID

    override suspend fun status(book: BookSpec): BookStatus {
        val level = syllabusLevel(book, studyLevel(repos))
        val points = loadStudyRoomOrNull { repos.syllabus.points(level, null).first() }.orEmpty()
        val states = loadStudyRoomOrNull { repos.study.knowledgeStates().first() }.orEmpty()
        val progress = bookProgress(points, states)
        val s = studyRoomStrings(repos)
        return BookStatus(
            caption = s.format("studyroom.syllabus.caption", progress.percent),
            progress = if (progress.total <= 0) null else progress.fraction,
        )
    }

    @Composable
    override fun Content(book: BookSpec, nav: Navigator) {
        val model = remember(repos, book.id) { SyllabusBookModel(repos, book) }
        val state by model.state.collectAsState(SyllabusBookState())
        val scope = rememberCoroutineScope()
        SyllabusBookPage(
            book = book,
            state = state,
            nav = nav,
            onChapter = model::selectChapter,
            onGroup = model::selectGroup,
            onPractice = {
                scope.launch {
                    model.practice()?.let { target ->
                        nav.go(Route.LessonRoute(target.courseId, PlayIds.NODE, target.playId))
                    }
                }
            },
        )
    }
}

@Composable
internal fun SyllabusBookPage(
    book: BookSpec,
    state: SyllabusBookState,
    nav: Navigator,
    onChapter: (SyllabusChapter) -> Unit,
    onPractice: () -> Unit,
    onGroup: (SyllabusGroup) -> Unit = {},
) {
    val s = LocalStrings.current
    val profile = LevelProfiles.of(state.level)
    BookTemplatePage(
        book = book,
        caption = s.format(
            "studyroom.book.syllabus.caption",
            state.progress.total,
            state.progress.mastered,
            state.progress.weak,
        ),
        progress = if (state.progress.total <= 0) null else state.progress.fraction,
        rows = state.rows,
        practiceCount = state.rows.count { !it.header },
        tabs = SyllabusChapter.CHAPTERS.map { chapter ->
            BookTabUi(
                id = chapter.key,
                label = s["studyroom.syllabus.chapter.${chapter.key}"],
                selected = chapter == state.chapter,
            )
        },
        filters = if (state.chapter == SyllabusChapter.Words) {
            SyllabusGroup.GROUPS.map { group ->
                BookFilterUi(
                    id = group.key,
                    label = s["studyroom.syllabus.group.${group.key}"],
                    selected = group == state.group,
                )
            }
        } else {
            emptyList()
        },
        onBack = { nav.back() },
        onPractice = onPractice,
        onPoint = { pointId -> nav.go(Route.PointRoute(pointId)) },
        onTab = { tabId -> SyllabusChapter.CHAPTERS.firstOrNull { it.key == tabId }?.let(onChapter) },
        onFilter = { groupId -> SyllabusGroup.GROUPS.firstOrNull { it.key == groupId }?.let(onGroup) },
        showPractice = state.chapter != SyllabusChapter.Qtypes,
        emptyText = s["studyroom.syllabus.empty"],
        headerExtra = profile?.let { levelProfile -> { SyllabusProfileHeader(levelProfile) } },
    )
}

/**
 * 考纲书名头下方的级别扉页（sop/21 第 02 节「级别用能力描述」）：
 * 「约 n 词 · m 个语法点」+ 这一级能做什么（LevelProfiles 的 canDo，按讲解语言显示）。
 */
@Composable
private fun SyllabusProfileHeader(profile: LevelProfile) {
    val t = LocalTokens.current
    val s = LocalStrings.current
    val explain = LocalExplainLang.current
    val canDo = profile.canDo[explain].trim()
    Column(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = t.spacing.page, vertical = t.spacing.xs),
        verticalArrangement = Arrangement.spacedBy(t.spacing.xs),
    ) {
        EText(
            text = syllabusProfileLine(profile, s),
            style = TextStyles.Small,
            color = t.colors.brandInk,
            maxLines = 1,
        )
        if (canDo.isNotBlank()) {
            EText(
                text = canDo,
                style = TextStyles.Small,
                color = t.colors.muted,
                maxLines = 2,
            )
        }
    }
}

/** 级别扉页的第一行「约 n 词 · m 个语法点」；独立成纯函数方便单测。 */
internal fun syllabusProfileLine(profile: LevelProfile, strings: Strings): String =
    strings.format("studyroom.syllabus.profile", profile.words, profile.grammarPoints)

/**
 * 当前筛选下的行：题型章节用题型行；词汇章节按主题时每组前加标题行（主题名 + 已掌握 / 总数）；
 * 其余（按课）沿用 B-2 的 [syllabusRows]。
 */
private fun syllabusRowsFor(
    points: List<KnowledgePoint>,
    states: Map<String, com.echinese.core.model.study.KnowledgeState>,
    lessons: Map<String, BookLesson>,
    filter: SyllabusFilters,
    qtypes: List<KnowledgePoint.QuestionType>,
    strings: Strings,
    lang: String,
): List<BookRowData> = when {
    filter.chapter == SyllabusChapter.Qtypes -> qtypeRows(qtypes, states, strings, lang)
    filter.chapter == SyllabusChapter.Words && filter.group == SyllabusGroup.Topic ->
        wordTopicRows(points, states, lessons, strings, lang)

    else -> syllabusRows(points, states, lessons, filter.chapter)
}

/** 词汇按主题分组：每组一行标题（主题名 + 已掌握 / 总数），再是组内词行。 */
private fun wordTopicRows(
    points: List<KnowledgePoint>,
    states: Map<String, com.echinese.core.model.study.KnowledgeState>,
    lessons: Map<String, BookLesson>,
    strings: Strings,
    lang: String,
): List<BookRowData> {
    val words = points.filterIsInstance<KnowledgePoint.Word>()
    val topics = points.filterIsInstance<KnowledgePoint.Topic>()
    return topicGroups(words, states, topics, lessons).flatMap { group ->
        val title = group.topicId
            ?.let { topicId -> topics.firstOrNull { it.id == topicId }?.title?.get(lang) }
            ?.takeIf { it.isNotBlank() }
            ?: strings["studyroom.syllabus.topic.other"]
        val header = BookRowData(
            id = "topic:${group.topicId ?: GROUP_OTHER}",
            hanzi = title,
            meta = strings.format("studyroom.syllabus.topic_progress", group.mastered, group.total),
            header = true,
        )
        listOf(header) + group.rows
    }
}

/** 章节的文案键（单测用）。 */
internal fun syllabusChapterLabelKey(chapter: SyllabusChapter): String = "studyroom.syllabus.chapter.${chapter.key}"

/** 词汇分组方式的文案键（单测用）。 */
internal fun syllabusGroupLabelKey(group: SyllabusGroup): String = "studyroom.syllabus.group.${group.key}"
