package com.echinese.feature.practice.studyroom

import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import com.echinese.core.data.api.Repositories
import com.echinese.core.designsystem.components.shelf.BookFilterUi
import com.echinese.core.designsystem.components.shelf.BookTabUi
import com.echinese.core.designsystem.i18n.LocalStrings
import com.echinese.core.designsystem.slot.BookStatus
import com.echinese.core.designsystem.slot.BookType
import com.echinese.core.model.ext.Navigator
import com.echinese.core.model.route.Route
import com.echinese.core.model.study.KnowledgeState
import com.echinese.core.model.studyroom.BookSpec
import com.echinese.core.model.syllabus.KnowledgePoint
import com.echinese.core.platform.api.Clock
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
 * 积累层的「生词本」（BookSpec.type = words）。
 *
 * 数据：已有作答（reps > 0）的 word 类考点（任务卡 B-1），章节按级别（HSK 1 / 2 / 3…），
 * 筛选 全部 / 没学 / 薄弱 / 已掌握（「全部」是原型的筛选条第一项，卡里只列了后三种）。
 * 「练这些」走复习页的到期来源（Route.ReviewRoute("due")），与学习页的今日复习同一条路径。
 *
 * 三档的判定（生词本里每一行都答过题，所以「没学」= 答过但掌握度还在薄弱线以下，还没学会）：
 * - 没学：掌握度 < 0.5（[WEAK_LIMIT]）；
 * - 薄弱：0.5 ≤ 掌握度 < 0.8（[MASTERED_LIMIT]）；
 * - 已掌握：已熟悉或掌握度 ≥ 0.8（[KnowledgeState.mastered]）。
 */

/** 生词本的筛选档位；[key] 用于文案键 studyroom.words.filter.<key>。 */
internal enum class WordFilter(val key: String) {
    All("all"),
    New("new"),
    Weak("weak"),
    Mastered("mastered"),
    ;

    companion object {
        /** 筛选条顺序：全部 / 没学 / 薄弱 / 已掌握（与原型 .fil 一致）。 */
        val FILTERS: List<WordFilter> = listOf(All, New, Weak, Mastered)
    }
}

/** 页面自己的筛选状态（不可变，单向数据流）。 */
internal data class WordsFilters(val level: Int? = null, val filter: WordFilter = WordFilter.All)

/** 生词本视图：章节、选中章节、各档数量、当前筛选的行与页头统计。 */
internal data class WordsView(
    val levels: List<Int> = emptyList(),
    val level: Int = 0,
    val counts: Map<WordFilter, Int> = emptyMap(),
    val rows: List<BookRowData> = emptyList(),
    /** 已有作答的词数（跨级别）。 */
    val total: Int = 0,
    val mastered: Int = 0,
    /** 还没掌握的词数（薄弱 + 没学），页头「薄弱 n」用它。 */
    val weak: Int = 0,
    /** 到期待复习的词数（due ≤ 现在）。 */
    val due: Int = 0,
)

/** 一行词属于哪一档（掌握度分档见文件头注释）。 */
internal fun wordFilterOf(state: KnowledgeState?): WordFilter = when {
    state == null -> WordFilter.New
    state.mastered -> WordFilter.Mastered
    state.mastery < WEAK_LIMIT -> WordFilter.New
    state.mastery < MASTERED_LIMIT -> WordFilter.Weak
    else -> WordFilter.Mastered
}

/** 到期：有下次复习时间且已经到点（「已熟悉」的考点 due 为 null）。 */
internal fun isDue(state: KnowledgeState?, nowMs: Long): Boolean =
    state?.due?.let { due -> due <= nowMs } == true

/**
 * 生词本的整页计算（纯函数，单测直接覆盖）：
 * 1. 只收已有作答（reps > 0）的 word 类考点；
 * 2. 章节 = 这些词出现过的级别，升序；默认章节是当前级别（[preferredLevel]），没有时用第一个；
 * 3. 各档数量只算当前章节；行按所属课的顺序（与原型一致，找不到课的排最后），课相同按汉字；
 * 4. 页头统计按全部级别（「学过的词一共多少、掌握多少、多少到期」）。
 */
internal fun wordsBookView(
    points: List<KnowledgePoint>,
    states: Map<String, KnowledgeState>,
    lessons: Map<String, BookLesson>,
    filters: WordsFilters,
    nowMs: Long,
    preferredLevel: Int = 0,
): WordsView {
    val words = points.filterIsInstance<KnowledgePoint.Word>()
        .filter { word -> (states[word.id]?.reps ?: 0) > 0 }
        .sortedWith(compareBy({ it.level }, { it.hanzi }))
    val levels = words.map { it.level }.distinct().sorted()
    val level = filters.level?.takeIf { it in levels }
        ?: levels.firstOrNull { it == preferredLevel }
        ?: levels.firstOrNull()
        ?: 0
    val inLevel = words.filter { it.level == level }
    val counts = WordFilter.FILTERS.associateWith { filter ->
        if (filter == WordFilter.All) {
            inLevel.size
        } else {
            inLevel.count { word -> wordFilterOf(states[word.id]) == filter }
        }
    }
    val rows = inLevel
        .filter { word -> filters.filter == WordFilter.All || wordFilterOf(states[word.id]) == filters.filter }
        .sortedWith(compareBy({ lessons[it.id]?.order ?: Int.MAX_VALUE }, { it.hanzi }))
        .mapNotNull { word -> bookRow(word, states[word.id], lessons) }
    return WordsView(
        levels = levels,
        level = level,
        counts = counts,
        rows = rows,
        total = words.size,
        mastered = words.count { word -> states[word.id]?.mastered == true },
        weak = words.count { word -> states[word.id]?.mastered != true },
        due = words.count { word -> isDue(states[word.id], nowMs) },
    )
}

/** 生词本的整页状态（不可变）。 */
internal data class WordsBookState(
    val loaded: Boolean = false,
    val view: WordsView = WordsView(),
    val filter: WordFilter = WordFilter.All,
)

internal class WordsBookModel(
    private val repos: Repositories,
    private val clock: Clock,
) {
    private val filters = MutableStateFlow(WordsFilters())

    @OptIn(ExperimentalCoroutinesApi::class)
    val state: Flow<WordsBookState> = flow {
        val level = studyLevel(repos)
        val course = loadStudyRoomOrNull { repos.courses.courseForLevel(level, studyPurpose(repos)) }
        val outline = course?.let { loadStudyRoomOrNull { repos.courses.outline(it.id) } }
        val progress = if (course == null) {
            flowOf(emptyList())
        } else {
            studyRoomFlowOf({ repos.study.lessonProgress(course.id) }, emptyList())
        }
        combine(
            studyRoomFlowOf({ repos.study.knowledgeStates() }, emptyMap()),
            progress,
            filters,
        ) { states, lessonsProgress, filter -> Triple(states, lessonsProgress, filter) }
            .mapLatest { (states, lessonsProgress, filter) ->
                val lessons = bookLessons(outline, lessonsProgress)
                val ids = states.values.filter { it.reps > 0 }.map { it.pointId }
                val points = loadStudyRoomOrNull { repos.syllabus.pointsByIds(ids) }.orEmpty()
                WordsBookState(
                    loaded = true,
                    view = wordsBookView(points, states, lessons, filter, clock.nowMs(), level),
                    filter = filter.filter,
                )
            }
            .distinctUntilChanged()
            .collect { emit(it) }
    }

    /** 切章节：只换选中级别，筛选档位保留。 */
    fun selectLevel(level: Int) {
        filters.update { it.copy(level = level) }
    }

    fun selectFilter(filter: WordFilter) {
        filters.update { it.copy(filter = filter) }
    }
}

/** 积累层的「生词本」插件：书架上的封面状态和点开后的页面。 */
class WordsBook(
    private val repos: Repositories,
    private val clock: Clock,
) : BookType {
    override val type = WORDS_BOOK_ID

    override suspend fun status(book: BookSpec): BookStatus {
        val states = loadStudyRoomOrNull { repos.study.knowledgeStates().first() }.orEmpty()
        val ids = states.values.filter { it.reps > 0 }.map { it.pointId }
        val words = loadStudyRoomOrNull { repos.syllabus.pointsByIds(ids) }.orEmpty()
            .filterIsInstance<KnowledgePoint.Word>()
        val nowMs = clock.nowMs()
        val due = words.count { word -> isDue(states[word.id], nowMs) }
        val mastered = words.count { word -> states[word.id]?.mastered == true }
        val s = studyRoomStrings(repos)
        return BookStatus(
            caption = s.format("studyroom.words.caption", words.size, due),
            progress = if (words.isEmpty()) null else mastered.toFloat() / words.size,
            bookmark = due > 0,
        )
    }

    @Composable
    override fun Content(book: BookSpec, nav: Navigator) {
        val model = remember(repos, clock, book.id) { WordsBookModel(repos, clock) }
        val state by model.state.collectAsState(WordsBookState())
        WordsBookPage(book = book, state = state, nav = nav, onLevel = model::selectLevel, onFilter = model::selectFilter)
    }
}

@Composable
internal fun WordsBookPage(
    book: BookSpec,
    state: WordsBookState,
    nav: Navigator,
    onLevel: (Int) -> Unit,
    onFilter: (WordFilter) -> Unit,
) {
    val s = LocalStrings.current
    val view = state.view
    BookTemplatePage(
        book = book,
        caption = s.format("studyroom.book.words.caption", view.total, view.mastered, view.weak),
        progress = if (view.total <= 0) null else view.mastered.toFloat() / view.total,
        rows = view.rows,
        practiceCount = view.rows.size,
        tabs = view.levels.map { level ->
            BookTabUi(id = level.toString(), label = s.format("studyroom.words.level", level), selected = level == view.level)
        },
        filters = WordFilter.FILTERS.map { filter ->
            BookFilterUi(
                id = filter.key,
                label = s["studyroom.words.filter.${filter.key}"],
                selected = filter == state.filter,
            )
        },
        onBack = { nav.back() },
        onPractice = { nav.go(Route.ReviewRoute(REVIEW_SOURCE_DUE)) },
        onPoint = { pointId -> nav.go(Route.PointRoute(pointId)) },
        onTab = { tabId -> tabId.toIntOrNull()?.let(onLevel) },
        onFilter = { filterId -> WordFilter.FILTERS.firstOrNull { it.key == filterId }?.let(onFilter) },
    )
}
