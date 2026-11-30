package com.echinese.feature.practice.studyroom

import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import com.echinese.core.data.api.Repositories
import com.echinese.core.designsystem.components.input.ETextField
import com.echinese.core.designsystem.components.shelf.BookTabUi
import com.echinese.core.designsystem.i18n.LocalStrings
import com.echinese.core.designsystem.slot.BookStatus
import com.echinese.core.designsystem.slot.BookType
import com.echinese.core.model.course.PlayIds
import com.echinese.core.model.ext.Navigator
import com.echinese.core.model.route.Route
import com.echinese.core.model.studyroom.BookSpec
import com.echinese.core.model.syllabus.KnowledgePoint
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
 * 资料层的「词典」（BookSpec.type = dictionary）。
 *
 * 数据：repos.syllabus 所有级别的 word / char 考点（后端按级别分页，客户端逐级取一次再在本地查）；
 * 顶部搜索框：汉字、拼音（不带声调）、印尼语释义都能搜；空搜索时按级别列出（章节 = HSK 级别）。
 * 点一行进词条页 Route.PointRoute；封面说明「考纲 n 词」；「练这些」照知识库写法。
 */

/** 词典的 id（= StudyRoomConfig.DEFAULT 里的 BookSpec.id）。 */
internal const val DICTIONARY_BOOK_ID = "dictionary"

/** 页面自己的筛选状态：搜索词 + 选中级别（空搜索时按级别列出）。 */
internal data class DictionaryFilters(val query: String = "", val level: Int? = null)

/** 词典的整页状态（不可变）。 */
internal data class DictionaryBookState(
    val loaded: Boolean = false,
    val view: DictionaryView = DictionaryView(),
)

internal class DictionaryBookModel(private val repos: Repositories) {
    private val filters = MutableStateFlow(DictionaryFilters())

    val state: Flow<DictionaryBookState> = flow {
        emit(DictionaryBookState())
        val preferred = studyLevel(repos)
        val course = loadStudyRoomOrNull { repos.courses.courseForLevel(preferred, studyPurpose(repos)) }
        val outline = course?.let { loadStudyRoomOrNull { repos.courses.outline(it.id) } }
        val progress = if (course == null) {
            flowOf(emptyList())
        } else {
            studyRoomFlowOf({ repos.study.lessonProgress(course.id) }, emptyList())
        }
        val points = loadDictionaryPoints()
        combine(
            studyRoomFlowOf({ repos.study.knowledgeStates() }, emptyMap()),
            progress,
            filters,
        ) { states, lessonProgress, filter ->
            DictionaryBookState(
                loaded = true,
                view = dictionaryView(
                    points = points,
                    states = states,
                    lessons = bookLessons(outline, lessonProgress),
                    query = filter.query,
                    selectedLevel = filter.level,
                    preferredLevel = preferred,
                ),
            )
        }
            .distinctUntilChanged()
            .collect { emit(it) }
    }

    fun selectQuery(query: String) {
        filters.update { it.copy(query = query) }
    }

    fun selectLevel(level: Int) {
        filters.update { it.copy(level = level) }
    }

    /** 「练这些」：当前结果里的考点，每个取一道可判分的题。 */
    suspend fun practice(): PracticeTarget? {
        val filter = filters.value
        val preferred = studyLevel(repos)
        val points = loadDictionaryPoints()
        val states = loadStudyRoomOrNull { repos.study.knowledgeStates().first() }.orEmpty()
        val rows = dictionaryView(
            points = points,
            states = states,
            lessons = emptyMap(),
            query = filter.query,
            selectedLevel = filter.level,
            preferredLevel = preferred,
        ).rows
        return practiceTargetForPoints(repos, rows.map { it.id })
    }

    /** 所有级别的词和字：先问服务端有哪些级别，没有时按 1–9 兜底；逐级取一轮再合并去重。 */
    private suspend fun loadDictionaryPoints(): List<KnowledgePoint> {
        val declared = loadStudyRoomOrNull { repos.syllabus.levels() }.orEmpty()
            .map { it.level }
            .filter { it in 1..MAX_REFERENCE_LEVEL }
        val levels = if (declared.isEmpty()) (1..MAX_REFERENCE_LEVEL).toList() else declared.distinct().sorted()
        return levels
            .flatMap { level -> loadStudyRoomOrNull { repos.syllabus.points(level, null).first() }.orEmpty() }
            .filter { point -> point is KnowledgePoint.Word || point is KnowledgePoint.Char }
            .distinctBy { it.id }
    }
}

/** 资料层的「词典」插件：书架上的封面状态和点开后的页面。 */
class DictionaryBook(private val repos: Repositories) : BookType {
    override val type = DICTIONARY_BOOK_ID

    override suspend fun status(book: BookSpec): BookStatus {
        val levels = loadStudyRoomOrNull { repos.syllabus.levels() }.orEmpty()
        val words = levels.maxOfOrNull { it.wordCount } ?: 0
        val s = studyRoomStrings(repos)
        return BookStatus(caption = s.format("studyroom.dictionary.caption", words))
    }

    @Composable
    override fun Content(book: BookSpec, nav: Navigator) {
        val model = remember(repos, book.id) { DictionaryBookModel(repos) }
        val state by model.state.collectAsState(DictionaryBookState())
        val scope = rememberCoroutineScope()
        DictionaryBookPage(
            book = book,
            state = state,
            nav = nav,
            onQuery = model::selectQuery,
            onLevel = model::selectLevel,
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
internal fun DictionaryBookPage(
    book: BookSpec,
    state: DictionaryBookState,
    nav: Navigator,
    onQuery: (String) -> Unit,
    onLevel: (Int) -> Unit,
    onPractice: () -> Unit,
) {
    val s = LocalStrings.current
    val view = state.view
    BookTemplatePage(
        book = book,
        caption = s.format("studyroom.book.dictionary.caption", view.totalWords),
        progress = null,
        rows = view.rows,
        practiceCount = view.rows.size,
        tabs = if (view.showLevels) {
            view.levels.map { level ->
                BookTabUi(id = level.toString(), label = s.format("studyroom.level", level), selected = level == view.level)
            }
        } else {
            emptyList()
        },
        onBack = { nav.back() },
        onPractice = onPractice,
        onPoint = { pointId -> nav.go(Route.PointRoute(pointId)) },
        onTab = { tabId -> tabId.toIntOrNull()?.let(onLevel) },
        search = {
            ETextField(
                value = view.query,
                onValueChange = onQuery,
                placeholder = s["studyroom.dictionary.search"],
            )
        },
        emptyText = s["studyroom.dictionary.empty"],
    )
}
