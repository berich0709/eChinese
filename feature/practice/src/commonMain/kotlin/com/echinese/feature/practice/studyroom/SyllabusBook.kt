package com.echinese.feature.practice.studyroom

import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import com.echinese.core.data.api.Repositories
import com.echinese.core.designsystem.components.shelf.BookTabUi
import com.echinese.core.designsystem.i18n.LocalStrings
import com.echinese.core.designsystem.slot.BookStatus
import com.echinese.core.designsystem.slot.BookType
import com.echinese.core.model.ext.Navigator
import com.echinese.core.model.course.PlayIds
import com.echinese.core.model.route.Route
import com.echinese.core.model.studyroom.BookSpec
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

/** 页面自己的筛选状态（当前章节）。 */
internal data class SyllabusFilters(val chapter: SyllabusChapter = SyllabusChapter.Words)

/** 考纲的整页状态（不可变）。 */
internal data class SyllabusBookState(
    val loaded: Boolean = false,
    val level: Int = 0,
    val chapter: SyllabusChapter = SyllabusChapter.Words,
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
                rows = if (filter.chapter == SyllabusChapter.Qtypes) {
                    qtypeRows(qtypes, states, strings, lang)
                } else {
                    syllabusRows(points, states, lessons, filter.chapter)
                },
                progress = bookProgress(points, states),
            )
        }
            .distinctUntilChanged()
            .collect { emit(it) }
    }

    fun selectChapter(chapter: SyllabusChapter) {
        filters.update { it.copy(chapter = chapter) }
    }

    /** 「练这些」：当前章节的行 → 每行一道可判分的题；题型章节不练。 */
    suspend fun practice(): PracticeTarget? {
        val chapter = filters.value.chapter
        if (chapter == SyllabusChapter.Qtypes) return null
        val level = syllabusLevel(book, studyLevel(repos))
        val points = loadStudyRoomOrNull { repos.syllabus.points(level, null).first() }.orEmpty()
        val states = loadStudyRoomOrNull { repos.study.knowledgeStates().first() }.orEmpty()
        val rows = syllabusRows(points, states, emptyMap(), chapter)
        return practiceTargetForPoints(repos, rows.map { it.id })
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
) {
    val s = LocalStrings.current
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
        practiceCount = state.rows.size,
        tabs = SyllabusChapter.CHAPTERS.map { chapter ->
            BookTabUi(
                id = chapter.key,
                label = s["studyroom.syllabus.chapter.${chapter.key}"],
                selected = chapter == state.chapter,
            )
        },
        onBack = { nav.back() },
        onPractice = onPractice,
        onPoint = { pointId -> nav.go(Route.PointRoute(pointId)) },
        onTab = { tabId -> SyllabusChapter.CHAPTERS.firstOrNull { it.key == tabId }?.let(onChapter) },
        showPractice = state.chapter != SyllabusChapter.Qtypes,
        emptyText = s["studyroom.syllabus.empty"],
    )
}

/** 章节的文案键（单测用）。 */
internal fun syllabusChapterLabelKey(chapter: SyllabusChapter): String = "studyroom.syllabus.chapter.${chapter.key}"
