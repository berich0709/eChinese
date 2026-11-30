package com.echinese.feature.practice.studyroom

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import com.echinese.core.data.api.Repositories
import com.echinese.core.designsystem.components.shelf.BookTabUi
import com.echinese.core.designsystem.i18n.LocalStrings
import com.echinese.core.designsystem.slot.BookStatus
import com.echinese.core.designsystem.slot.BookType
import com.echinese.core.model.ext.Navigator
import com.echinese.core.model.route.Route
import com.echinese.core.model.study.KnowledgeState
import com.echinese.core.model.studyroom.BookSpec
import com.echinese.core.model.syllabus.KnowledgePoint
import com.echinese.core.model.syllabus.PointKind
import com.echinese.feature.practice.explore.ExploreCharUi
import com.echinese.feature.practice.explore.HanziGrid
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.update

/*
 * 资料层的「汉字表」（BookSpec.type = hanzi）：复用探索页的字表（3 列格子：字、拼音、掌握度），
 * 外面套书的统一模板（书名头 + 级别章节），只查不练，所以不显示底部「练这些」。
 */

/** 汉字表的 id（= StudyRoomConfig.DEFAULT 里的 BookSpec.id）。 */
internal const val HANZI_BOOK_ID = "hanzi"

/** 页面自己的筛选状态（当前级别）。 */
internal data class HanziFilters(val level: Int? = null)

/** 汉字表的整页状态（不可变）。 */
internal data class HanziBookState(
    val loaded: Boolean = false,
    val level: Int = 0,
    val levels: List<Int> = emptyList(),
    val chars: List<ExploreCharUi> = emptyList(),
    val progress: BookProgress = BookProgress(),
)

/** 选中级别：筛选值有效就用它，否则用目标级别，再否则用第一个有字的级别。 */
internal fun hanziLevel(selected: Int?, levels: List<Int>, preferred: Int): Int =
    selected?.takeIf { it in levels } ?: preferred.takeIf { it in levels } ?: levels.firstOrNull() ?: preferred

/** 一个级别的字 → 字表格子；多个读音用「 / 」连接，空读音跳过。 */
internal fun hanziChars(points: List<KnowledgePoint>, states: Map<String, KnowledgeState>): List<ExploreCharUi> =
    points.filterIsInstance<KnowledgePoint.Char>().map { point ->
        ExploreCharUi(
            id = point.id,
            char = point.char,
            pinyin = point.pinyin.filter { it.isNotBlank() }.joinToString(PINYIN_SEPARATOR),
            mastery = (states[point.id]?.mastery ?: 0.0).coerceIn(0.0, 1.0),
            mastered = states[point.id]?.mastered == true,
        )
    }

internal class HanziBookModel(private val repos: Repositories) {
    private val filters = MutableStateFlow(HanziFilters())

    @OptIn(ExperimentalCoroutinesApi::class)
    val state: Flow<HanziBookState> = flow {
        emit(HanziBookState())
        val preferred = studyLevel(repos)
        val declared = loadStudyRoomOrNull { repos.syllabus.levels() }.orEmpty()
            .filter { info -> info.charCount > 0 }
            .map { info -> info.level }
            .filter { level -> level in 1..MAX_REFERENCE_LEVEL }
            .distinct()
            .sorted()
        val levels = declared.ifEmpty { listOf(preferred) }
        combine(
            filters.flatMapLatest { filter ->
                val level = hanziLevel(filter.level, levels, preferred)
                studyRoomFlowOf({ repos.syllabus.points(level, PointKind.CHAR) }, emptyList())
            },
            studyRoomFlowOf({ repos.study.knowledgeStates() }, emptyMap()),
            filters,
        ) { points, states, filter ->
            HanziBookState(
                loaded = true,
                level = hanziLevel(filter.level, levels, preferred),
                levels = levels,
                chars = hanziChars(points, states),
                progress = bookProgress(points, states),
            )
        }
            .distinctUntilChanged()
            .collect { emit(it) }
    }

    fun selectLevel(level: Int) {
        filters.update { it.copy(level = level) }
    }
}

/** 资料层的「汉字表」插件：书架上的封面状态和点开后的页面。 */
class HanziBook(private val repos: Repositories) : BookType {
    override val type = HANZI_BOOK_ID

    override suspend fun status(book: BookSpec): BookStatus {
        val level = studyLevel(repos)
        val points = loadStudyRoomOrNull { repos.syllabus.points(level, PointKind.CHAR).first() }.orEmpty()
        val states = loadStudyRoomOrNull { repos.study.knowledgeStates().first() }.orEmpty()
        val progress = bookProgress(points, states)
        val s = studyRoomStrings(repos)
        return BookStatus(
            caption = s.format("studyroom.hanzi.caption", progress.total, progress.mastered),
            progress = if (progress.total <= 0) null else progress.fraction,
        )
    }

    @Composable
    override fun Content(book: BookSpec, nav: Navigator) {
        val model = remember(repos, book.id) { HanziBookModel(repos) }
        val state by model.state.collectAsState(HanziBookState())
        HanziBookPage(book = book, state = state, nav = nav, onLevel = model::selectLevel)
    }
}

@Composable
internal fun HanziBookPage(
    book: BookSpec,
    state: HanziBookState,
    nav: Navigator,
    onLevel: (Int) -> Unit,
) {
    val s = LocalStrings.current
    val progress = state.progress
    BookTemplatePage(
        book = book,
        caption = s.format("studyroom.book.hanzi.caption", progress.total, progress.mastered, progress.weak),
        progress = if (progress.total <= 0) null else progress.fraction,
        rows = emptyList(),
        practiceCount = 0,
        onBack = { nav.back() },
        onPractice = {},
        onPoint = {},
        tabs = state.levels.map { level ->
            BookTabUi(id = level.toString(), label = s.format("studyroom.level", level), selected = level == state.level)
        },
        onTab = { tabId -> tabId.toIntOrNull()?.let(onLevel) },
        showPractice = false,
        body = {
            HanziGrid(
                chars = state.chars,
                onPoint = { pointId -> nav.go(Route.PointRoute(pointId)) },
                modifier = Modifier.fillMaxSize(),
            )
        },
    )
}
