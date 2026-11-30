package com.echinese.feature.practice.studyroom

import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import com.echinese.core.data.api.Repositories
import com.echinese.core.designsystem.i18n.LocalStrings
import com.echinese.core.designsystem.slot.BookStatus
import com.echinese.core.designsystem.slot.BookType
import com.echinese.core.model.ext.Navigator
import com.echinese.core.model.route.Route
import com.echinese.core.model.study.KnowledgeState
import com.echinese.core.model.studyroom.BookSpec
import com.echinese.core.model.syllabus.KnowledgePoint
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.mapLatest

/*
 * 积累层的「错题本」（BookSpec.type = mistakes）。
 *
 * 数据：knowledgeStates() 里 lastWrongItemId != null 且掌握度 < 0.8 的考点（最近答错、还没掌握），
 * 按最近更新时间倒序；考点内容（汉字 / 拼音 / 释义）与所属课来自考纲和当前课程大纲。
 * 「练这些」走复习页的错题来源（Route.ReviewRoute("wrong")），与学习页的错题重做同一条路径。
 */

/** 错题本：最近一次答错、还没到「掌握」的考点，按最近更新时间倒序（任务卡 B-1）。 */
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

/** 错题本的整页数据：[total] 是最近答错过的考点数（含已经重做对、不再列出的），[rows] 是待重做的行。 */
internal data class MistakesBookState(
    val loaded: Boolean = false,
    val total: Int = 0,
    val rows: List<BookRowData> = emptyList(),
)

internal class MistakesBookModel(private val repos: Repositories) {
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
        combine(studyRoomFlowOf({ repos.study.knowledgeStates() }, emptyMap()), progress) { states, lessonsProgress ->
            states to lessonsProgress
        }
            .mapLatest { (states, lessonsProgress) ->
                val lessons = bookLessons(outline, lessonsProgress)
                val ids = mistakeStates(states).map { it.pointId }
                val points = loadStudyRoomOrNull { repos.syllabus.pointsByIds(ids) }.orEmpty()
                MistakesBookState(
                    loaded = true,
                    total = states.values.count { it.lastWrongItemId != null },
                    rows = mistakeRows(states, points.associateBy { it.id }, lessons),
                )
            }
            .distinctUntilChanged()
            .collect { emit(it) }
    }
}

/** 积累层的「错题本」插件：书架上的封面状态和点开后的页面。 */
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
        MistakesBookPage(book = book, state = state, nav = nav)
    }
}

@Composable
internal fun MistakesBookPage(book: BookSpec, state: MistakesBookState, nav: Navigator) {
    val s = LocalStrings.current
    BookTemplatePage(
        book = book,
        caption = s.format("studyroom.book.mistakes.caption", state.total, state.rows.size),
        progress = null,
        rows = state.rows,
        practiceCount = state.rows.size,
        onBack = { nav.back() },
        onPractice = { nav.go(Route.ReviewRoute(REVIEW_SOURCE_WRONG)) },
        onPoint = { pointId -> nav.go(Route.PointRoute(pointId)) },
    )
}
