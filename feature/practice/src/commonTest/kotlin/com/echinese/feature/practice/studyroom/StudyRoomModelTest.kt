package com.echinese.feature.practice.studyroom

import androidx.compose.runtime.Composable
import com.echinese.core.data.api.Repositories
import com.echinese.core.designsystem.slot.BookStatus
import com.echinese.core.designsystem.slot.BookType
import com.echinese.core.model.ext.Navigator
import com.echinese.core.model.study.Purpose
import com.echinese.core.model.studyroom.BookSpec
import com.echinese.core.model.studyroom.ShelfKind
import com.echinese.core.model.studyroom.StudyRoomConfig
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * B-1 书房首页的整页状态：书架按后端配置 + 注册的书分三层、书桌按规则推荐一件事。
 * 用测试 repos（HSK 3 考级学员：生词本 8 词、错题 3 道、收藏 3 条）。
 */
class StudyRoomModelTest {
    private fun model(
        repos: Repositories,
        review: FakeReviewItems = FakeReviewItems(),
        books: List<BookType> = studyRoomBooks(repos),
    ): StudyRoomModel = StudyRoomModel(repos, review, books)

    private fun StudyRoomModel.loaded(): StudyRoomUiState = runBlocking { state.first { it.loaded } }

    @Test
    fun 积累层按注册顺序排三本书() {
        val state = model(studyRoomRepositories()).loaded()
        assertEquals(listOf(ShelfKind.Accumulate), state.shelves.map { it.kind })
        val shelf = state.shelves.single()
        assertEquals(listOf("mistakes", "words", "favorites"), shelf.books.map { it.id })
        assertEquals(3, shelf.books.size)
        assertTrue(shelf.books.all { it.caption != null })
    }

    @Test
    fun 每本书的封面状态来自它自己的插件() {
        val state = model(studyRoomRepositories()).loaded()
        val books = state.shelves.single().books
        val mistakes = books.first { it.id == "mistakes" }
        assertEquals("3 soal perlu diulang", mistakes.caption)
        assertTrue(mistakes.bookmark)
        assertEquals(null, mistakes.progress)

        val words = books.first { it.id == "words" }
        assertEquals("8 kata · 2 jatuh tempo", words.caption)
        assertEquals(3f / 8f, words.progress)

        val favorites = books.first { it.id == "favorites" }
        assertEquals("3 item", favorites.caption)
        assertNull(favorites.progress)
    }

    @Test
    fun 书桌在有到期和错题时推荐复习去重后的题数() {
        val state = model(studyRoomRepositories()).loaded()
        assertEquals(DeskTarget.Review(3), state.desk?.target)
        assertNull(state.desk?.qtypeName)
    }

    @Test
    fun 只有错题没有到期题时推荐错题复习() {
        val repos = studyRoomRepositories()
        val state = model(repos, review = FakeReviewItems(due = emptyList(), wrong = listOf("it-1", "it-2"))).loaded()
        assertEquals(DeskTarget.Review(2, REVIEW_SOURCE_WRONG), state.desk?.target)
    }

    @Test
    fun 没有复习题时考级目的推荐最弱题型的专项() {
        val repos = studyRoomRepositories()
        val state = model(repos, review = FakeReviewItems(due = emptyList(), wrong = emptyList())).loaded()
        val desk = DeskTarget.Drills(3)
        assertEquals(desk, state.desk?.target)
        // 没有预计分数时没有题型名，界面用兜底标题。
        assertNull(state.desk?.qtypeName)
    }

    @Test
    fun 没有复习题且非考级目的时推荐生词本() {
        val repos = studyRoomRepositories(goal = com.echinese.core.model.study.Goal(level = 3, purposes = listOf(Purpose.WORK)))
        val state = model(repos, review = FakeReviewItems(due = emptyList(), wrong = emptyList())).loaded()
        assertEquals(DeskTarget.Book("words"), state.desk?.target)
    }

    @Test
    fun 没有目标时按考级和当前课程级别取书架() {
        val repos = studyRoomRepositories(goal = null)
        val state = model(repos).loaded()
        // 当前课程 hsk3（settings.currentCourseId），考级目的。
        assertEquals(listOf("mistakes", "words", "favorites"), state.shelves.single().books.map { it.id })
    }

    @Test
    fun 一层超过三本时只画三本_展开全部后画全部() {
        val fourBooks = StudyRoomConfig(
            StudyRoomConfig.DEFAULT.books.filter { it.shelf == ShelfKind.Accumulate } + BookSpec(
                id = "mistakes-review",
                type = "mistakes",
                shelf = ShelfKind.Accumulate,
                title = com.echinese.core.model.LocalizedText.of("id" to "Ulangi", "en" to "Redo", "zh" to "再练"),
                tone = "red",
                order = 3,
            ),
        )
        val repos = studyRoomRepositories(config = fourBooks)
        val collapsed = model(repos).loaded().shelves.single()
        assertEquals(4, collapsed.books.size)
        assertEquals(3, collapsed.visible.size)
        assertTrue(collapsed.canExpand)

        val expandedModel = model(repos)
        expandedModel.toggleShelf(ShelfKind.Accumulate)
        val expanded = expandedModel.loaded().shelves.single()
        assertEquals(4, expanded.visible.size)
        assertTrue(expanded.expanded)
    }

    @Test
    fun 书的封面状态读取失败时这一本照常显示但不带说明() {
        val repos = studyRoomRepositories()
        val broken = object : BookType {
            override val type = "mistakes"
            override suspend fun status(book: BookSpec): BookStatus = error("boom")
            @Composable
            override fun Content(book: BookSpec, nav: Navigator) = Unit
        }
        val books = studyRoomBooks(repos).filterNot { it.type == "mistakes" } + broken
        val state = model(repos, books = books).loaded()
        val mistakes = state.shelves.single().books.first { it.id == "mistakes" }
        assertNull(mistakes.caption)
        assertTrue(!mistakes.bookmark)
    }

    @Test
    fun 没有注册任何书时不显示书架() {
        val repos = studyRoomRepositories()
        val state = model(repos, books = emptyList()).loaded()
        assertTrue(state.shelves.isEmpty())
        assertEquals(DeskTarget.Review(3), state.desk?.target)
    }
}
