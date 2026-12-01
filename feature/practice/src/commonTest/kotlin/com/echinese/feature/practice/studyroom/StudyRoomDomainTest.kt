package com.echinese.feature.practice.studyroom

import com.echinese.core.designsystem.components.shelf.CoverTone
import com.echinese.core.model.route.Route
import com.echinese.core.model.study.Purpose
import com.echinese.core.model.studyroom.ShelfKind
import com.echinese.core.model.studyroom.StudyRoomConfig
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * B-1 书房首页的领域逻辑：书架分层、封面色、书桌推荐、所属课。
 * 用内置默认书架（[StudyRoomConfig.DEFAULT]）+ 本卡注册的三个 BookType（mistakes / words / favorites）。
 */
class StudyRoomDomainTest {
    private val registered = setOf("mistakes", "words", "favorites")

    @Test
    fun 默认书架按学习目的和级别过滤后分层() {
        val specs = StudyRoomConfig.DEFAULT.booksFor(Purpose.EXAM, 3)
        val sections = shelfSections(specs, registered)
        assertEquals(listOf(ShelfKind.Accumulate), sections.map { it.kind })
        assertEquals(listOf("mistakes", "words", "favorites"), sections.single().books.map { it.id })
    }

    @Test
    fun 没有注册插件的书不显示且空层不出现() {
        val specs = StudyRoomConfig.DEFAULT.booksFor(Purpose.EXAM, 3)
        // 本卡只注册了生词本：错题本、收藏也不显示；资料 / 训练整层没有可显示的书，不出现。
        val sections = shelfSections(specs, setOf("words"))
        assertEquals(listOf(ShelfKind.Accumulate), sections.map { it.kind })
        assertEquals(listOf("words"), sections.single().books.map { it.id })
    }

    @Test
    fun 职场目的看不到考级专属的书() {
        val specs = StudyRoomConfig.DEFAULT.booksFor(Purpose.WORK, 3)
        val types = setOf("mistakes", "words", "favorites", "syllabus", "drills", "papers", "dictionary", "pinyin", "placement")
        val books = shelfSections(specs, types).flatMap { section -> section.books }.map { it.id }
        // syllabus / drills / papers 只对考级显示。
        assertTrue("syllabus" !in books)
        assertTrue("drills" !in books)
        assertTrue("papers" !in books)
        assertTrue("dictionary" in books)
    }

    @Test
    fun 层内的顺序按配置里的order() {
        val specs = StudyRoomConfig.DEFAULT.booksFor(Purpose.EXAM, 3)
        val books = shelfSections(specs, registered).single().books
        assertEquals(books.sortedBy { it.order }.map { it.id }, books.map { it.id })
    }

    @Test
    fun 封面色按配置映射_不认识的值按墨色() {
        assertEquals(CoverTone.Red, coverTone("red"))
        assertEquals(CoverTone.Green, coverTone("green"))
        assertEquals(CoverTone.Ochre, coverTone("ochre"))
        assertEquals(CoverTone.Ink, coverTone("ink"))
        assertEquals(CoverTone.Ink, coverTone("purple"))
    }

    @Test
    fun 书桌推荐_有到期题时先复习到期和错题的总数() {
        assertEquals(DeskTarget.Review(3), deskTarget(dueIds = setOf("a", "b", "c"), wrongIds = emptySet(), purpose = Purpose.EXAM, level = 3))
        assertEquals(DeskTarget.Review(2), deskTarget(dueIds = setOf("a"), wrongIds = setOf("b"), purpose = Purpose.WORK, level = 2))
        assertEquals(DeskTarget.Review(3), deskTarget(dueIds = setOf("a"), wrongIds = setOf("b", "c"), purpose = Purpose.HERITAGE, level = 1))
    }

    @Test
    fun 书桌推荐_只有错题时跳错题复习而不是到期() {
        assertEquals(
            DeskTarget.Review(2, REVIEW_SOURCE_WRONG),
            deskTarget(dueIds = emptySet(), wrongIds = setOf("a", "b"), purpose = Purpose.EXAM, level = 3),
        )
        assertEquals(Route.ReviewRoute("wrong"), DeskTarget.Review(2, REVIEW_SOURCE_WRONG).route())
    }

    @Test
    fun 书桌推荐_没有复习题时考级目的给最弱题型的专项() {
        assertEquals(DeskTarget.Drills(3), deskTarget(dueIds = emptySet(), wrongIds = emptySet(), purpose = Purpose.EXAM, level = 3))
        assertEquals(DeskTarget.Drills(1), deskTarget(dueIds = emptySet(), wrongIds = emptySet(), purpose = Purpose.EXAM, level = 1))
    }

    @Test
    fun 书桌推荐_没有复习题的其他目的打开生词本() {
        assertEquals(DeskTarget.Book("words"), deskTarget(dueIds = emptySet(), wrongIds = emptySet(), purpose = Purpose.WORK, level = 3))
        assertEquals(DeskTarget.Book("words"), deskTarget(dueIds = emptySet(), wrongIds = emptySet(), purpose = Purpose.HERITAGE, level = 3))
    }

    @Test
    fun 书桌推荐的路由_复习到期_专项按级别_书按id() {
        assertEquals(Route.ReviewRoute("due"), DeskTarget.Review(4).route())
        assertEquals(Route.DrillsRoute(3), DeskTarget.Drills(3).route())
        assertEquals(Route.BookRoute("words"), DeskTarget.Book("words").route())
    }

    @Test
    fun 所属课取大纲里第一门包含该考点的课() {
        val lessons = bookLessons(studyRoomOutline(), studyRoomProgress())
        assertEquals(1, lessons.getValue("W-1").order)
        assertTrue(lessons.getValue("W-1").learned)
        // 第五课还没学：会学。
        assertEquals(5, lessons.getValue("W-5").order)
        assertFalse(lessons.getValue("W-5").learned)
        // HSK 2 的词不在 HSK 3 的大纲里。
        assertNull(lessons["W-6"])
    }

    @Test
    fun 没有大纲时不显示所属课() {
        assertTrue(bookLessons(null, studyRoomProgress()).isEmpty())
    }

    @Test
    fun 行的薄弱标记按掌握线() {
        val lessons = bookLessons(studyRoomOutline(), studyRoomProgress())
        val points = studyRoomPoints().associateBy { it.id }
        val states = studyRoomStates()
        val weak = bookRow(points.getValue("W-3"), states["W-3"], lessons)!!
        assertEquals(0.3, weak.mastery)
        assertTrue(weak.weak)
        val mastered = bookRow(points.getValue("W-1"), states["W-1"], lessons)!!
        assertFalse(mastered.weak)
    }
}
