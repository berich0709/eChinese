package com.echinese.feature.practice.studyroom

import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import com.echinese.core.data.api.Repositories
import com.echinese.core.designsystem.i18n.LocalStrings
import com.echinese.core.designsystem.slot.BookStatus
import com.echinese.core.designsystem.slot.BookType
import com.echinese.core.model.course.CourseOutline
import com.echinese.core.model.course.PlayIds
import com.echinese.core.model.ext.Navigator
import com.echinese.core.model.route.Route
import com.echinese.core.model.studyroom.BookSpec
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.mapLatest
import kotlinx.coroutines.launch

/*
 * 积累层的「收藏」（BookSpec.type = favorites）。
 *
 * 数据：study.favorites() 的考点（跨级别，按收藏顺序），内容与掌握度用 pointsByIds + knowledgeStates 补齐。
 * 「练这些」照知识库 PointsEntry 的写法：当前级别课程内容里给每个收藏的考点各取一道可判分的题，
 * 播放 id 用 PlayIds.items("points", 题 id)，交给课时播放器（Route.LessonRoute）。
 */

/** 收藏的整页数据（行 = 收藏的考点，跨级别）。 */
internal data class FavoritesBookState(
    val loaded: Boolean = false,
    val rows: List<BookRowData> = emptyList(),
)

/** 「练这些」的播放目标：课程 id + PlayIds.items 生成的播放 id。 */
internal data class FavoritesPractice(val courseId: String, val playId: String)

internal class FavoritesBookModel(private val repos: Repositories) {
    @OptIn(ExperimentalCoroutinesApi::class)
    val state: Flow<FavoritesBookState> = flow {
        val level = studyLevel(repos)
        val course = loadStudyRoomOrNull { repos.courses.courseForLevel(level, studyPurpose(repos)) }
        val outline = course?.let { loadStudyRoomOrNull { repos.courses.outline(it.id) } }
        val progress = if (course == null) {
            flowOf(emptyList())
        } else {
            studyRoomFlowOf({ repos.study.lessonProgress(course.id) }, emptyList())
        }
        combine(
            studyRoomFlowOf({ repos.study.favorites() }, emptySet()),
            studyRoomFlowOf({ repos.study.knowledgeStates() }, emptyMap()),
            progress,
        ) { favorites, states, lessonsProgress -> Triple(favorites, states, lessonsProgress) }
            .mapLatest { (favorites, states, lessonsProgress) ->
                val points = loadStudyRoomOrNull { repos.syllabus.pointsByIds(favorites.toList()) }.orEmpty()
                val lessons = bookLessons(outline, lessonsProgress)
                FavoritesBookState(
                    loaded = true,
                    rows = points.mapNotNull { point -> bookRow(point, states[point.id], lessons) },
                )
            }
            .distinctUntilChanged()
            .collect { emit(it) }
    }

    /**
     * 「练这些」：按收藏顺序取最多 [MAX_FAVORITES_PRACTICE] 个考点，每个考点从当前级别课程里取第一道可判分的题。
     * 一道题都找不到时返回 null（按钮置灰，点了也不跳转）。
     */
    suspend fun practice(): FavoritesPractice? {
        val level = studyLevel(repos)
        val course = loadStudyRoomOrNull { repos.courses.courseForLevel(level, studyPurpose(repos)) } ?: return null
        val outline = loadStudyRoomOrNull { repos.courses.outline(course.id) } ?: return null
        val favorites = loadStudyRoomOrNull { repos.study.favorites().first() }.orEmpty()
        val itemIds = favoriteItemIds(favorites.toList(), outline)
        if (itemIds.isEmpty()) return null
        return FavoritesPractice(course.id, PlayIds.items(PRACTICE_KEY, itemIds))
    }

    /** 收藏顺序里有题可做的考点 → 题 id（第一道可判分的题；找不到的考点跳过）。 */
    private suspend fun favoriteItemIds(pointIds: List<String>, outline: CourseOutline): List<String> {
        val wanted = pointIds.take(MAX_FAVORITES_PRACTICE).toSet()
        if (wanted.isEmpty()) return emptyList()
        val found = LinkedHashMap<String, String>()
        val lessons = outline.units.sortedBy { it.order }.flatMap { unit -> unit.lessons.sortedBy { it.order } }
        for (lesson in lessons) {
            val content = loadStudyRoomOrNull { repos.courses.lesson(lesson.id) } ?: continue
            for (item in content.sections.flatMap { it.items }) {
                // 只取可判分的题：展示类步骤不适合放进练习队列。
                if (item.scoring == null || item.primaryPointId !in wanted) continue
                found.putIfAbsent(item.primaryPointId, item.id)
            }
            if (found.keys.containsAll(wanted)) break
        }
        return pointIds.mapNotNull { found[it] }.distinct()
    }
}

/** 积累层的「收藏」插件：书架上的封面状态和点开后的页面。 */
class FavoritesBook(private val repos: Repositories) : BookType {
    override val type = FAVORITES_BOOK_ID

    override suspend fun status(book: BookSpec): BookStatus {
        val favorites = loadStudyRoomOrNull { repos.study.favorites().first() }.orEmpty()
        val s = studyRoomStrings(repos)
        return BookStatus(caption = s.format("studyroom.favorites.caption", favorites.size))
    }

    @Composable
    override fun Content(book: BookSpec, nav: Navigator) {
        val model = remember(repos, book.id) { FavoritesBookModel(repos) }
        val state by model.state.collectAsState(FavoritesBookState())
        val scope = rememberCoroutineScope()
        val s = LocalStrings.current
        BookTemplatePage(
            book = book,
            caption = s.format("studyroom.book.favorites.caption", state.rows.size),
            progress = null,
            rows = state.rows,
            practiceCount = state.rows.size,
            onBack = { nav.back() },
            onPractice = {
                scope.launch {
                    model.practice()?.let { target ->
                        nav.go(Route.LessonRoute(target.courseId, PlayIds.NODE, target.playId))
                    }
                }
            },
            onPoint = { pointId -> nav.go(Route.PointRoute(pointId)) },
        )
    }
}

/** 收藏「练这些」的来源 key（与知识库共用同一个题组来源）。 */
private const val PRACTICE_KEY = "points"

/** 「练这些」最多带几个收藏考点（与知识库一致）。 */
private const val MAX_FAVORITES_PRACTICE = 10
