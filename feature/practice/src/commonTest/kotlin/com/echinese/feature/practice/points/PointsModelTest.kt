package com.echinese.feature.practice.points

import com.echinese.core.designsystem.i18n.problems
import com.echinese.core.model.Langs
import com.echinese.core.model.course.CourseOutline
import com.echinese.core.model.course.CourseUnit
import com.echinese.core.model.syllabus.KnowledgePoint
import com.echinese.core.model.study.KnowledgeState
import com.echinese.core.model.course.LessonOutline
import com.echinese.core.model.course.PlayIds
import com.echinese.core.model.syllabus.PointKind
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * V-14 知识库（P18）：掌握状态分组与筛选计数、所属课查找、列表行内容、
 * 「练这些」按筛选取最多 10 个考点的题并生成 PlayIds。
 * 仓库用 [pointsRepositories] 的假数据，不联网。
 */
class PointsModelTest {
    @Test
    fun 文案三语一致() {
        assertTrue(PointsStrings.problems().isEmpty(), PointsStrings.problems().toString())
    }

    @Test
    fun 掌握状态分组按未学薄弱学习中已掌握() {
        assertEquals(PointStatus.New, pointStatus(null))
        assertEquals(PointStatus.Weak, pointStatus(state("W-1", 0.0)))
        assertEquals(PointStatus.Weak, pointStatus(state("W-1", 0.49)))
        assertEquals(PointStatus.Learning, pointStatus(state("W-1", 0.5)))
        assertEquals(PointStatus.Learning, pointStatus(state("W-1", 0.79)))
        assertEquals(PointStatus.Mastered, pointStatus(state("W-1", 0.8)))
        // 「已熟悉」即使掌握度低也算已掌握（与 KnowledgeState.mastered 一致）。
        assertEquals(PointStatus.Mastered, pointStatus(state("W-1", 0.1, familiar = true)))
    }

    @Test
    fun 筛选计数在全部与各状态之间一致() {
        val words = words(7)
        val states = mapOf(
            "W-1" to state("W-1", 0.2),
            "W-2" to state("W-2", 0.49),
            "W-3" to state("W-3", 0.5),
            "W-4" to state("W-4", 0.79),
            "W-5" to state("W-5", 0.8),
            "W-6" to state("W-6", 0.1, familiar = true),
        )

        val view = pointsView(words, states, emptySet(), PointKind.WORD, null, PointStatus.All, emptyMap())

        assertEquals(7, view.counts[PointStatus.All])
        assertEquals(2, view.counts[PointStatus.Weak])
        assertEquals(2, view.counts[PointStatus.Learning])
        assertEquals(2, view.counts[PointStatus.Mastered])
        assertEquals(1, view.counts[PointStatus.New])
        assertEquals(7, view.rows.size)
    }

    @Test
    fun 筛选列表只显示选中的掌握状态() {
        val words = words(5)
        val states = mapOf(
            "W-1" to state("W-1", 0.2),
            "W-2" to state("W-2", 0.6),
            "W-3" to state("W-3", 0.9),
        )

        val weak = pointsView(words, states, emptySet(), PointKind.WORD, null, PointStatus.Weak, emptyMap())
        val learning = pointsView(words, states, emptySet(), PointKind.WORD, null, PointStatus.Learning, emptyMap())
        val new = pointsView(words, states, emptySet(), PointKind.WORD, null, PointStatus.New, emptyMap())

        assertEquals(listOf("W-1"), weak.rows.map { it.id })
        assertEquals(listOf("W-2"), learning.rows.map { it.id })
        assertEquals(listOf("W-4", "W-5"), new.rows.map { it.id })
    }

    @Test
    fun 课筛选收窄列表并按课重算计数() {
        val lessons = pointLessons(pointsOutline())

        val view = pointsView(pointsWords(), emptyMap(), emptySet(), PointKind.WORD, "L-3-03", PointStatus.All, lessons)

        assertEquals(listOf("W-4", "W-5"), view.rows.map { it.id })
        assertEquals(2, view.counts[PointStatus.All])
        assertEquals(listOf(1, 2, 3, 4), view.lessons.map { it.order })
        assertEquals(listOf(1, 1, 2, 1), view.lessons.map { it.count })
    }

    @Test
    fun 课筛选里不存在的课自动失效() {
        val lessons = pointLessons(pointsOutline())

        // L-3-05 只有语法点，词汇列表里没有它，按全部显示。
        val view = pointsView(pointsWords(), emptyMap(), emptySet(), PointKind.WORD, "L-3-05", PointStatus.All, lessons)

        assertEquals(5, view.rows.size)
    }

    @Test
    fun 所属课取大纲里最早的一课() {
        val outline = CourseOutline(
            id = "hsk3",
            level = 3,
            units = listOf(
                CourseUnit(
                    id = "U-3-2",
                    order = 2,
                    lessons = listOf(LessonOutline(id = "L-3-09", order = 9, newPointIds = listOf("W-1"))),
                ),
                CourseUnit(
                    id = "U-3-1",
                    order = 1,
                    lessons = listOf(
                        LessonOutline(id = "L-3-07", order = 7, newPointIds = listOf("W-2")),
                        LessonOutline(id = "L-3-01", order = 1, newPointIds = listOf("W-1")),
                    ),
                ),
            ),
        )

        val lessons = pointLessons(outline)

        assertEquals("L-3-01", lessons["W-1"]?.id)
        assertEquals(1, lessons["W-1"]?.order)
        // 只在 order 7 那一课，按单元 / 课顺序查找不受列表顺序影响。
        assertEquals("L-3-07", lessons["W-2"]?.id)
        assertNull(lessons["W-9"])
        assertTrue(pointLessons(null).isEmpty())
    }

    @Test
    fun 收藏类别只显示收藏的考点且跨类别() {
        val all = pointsWords() + pointsChars() + pointsGrammar()

        val view = pointsView(
            points = all,
            states = emptyMap(),
            favorites = setOf("W-2", "C-1", "G-1"),
            kind = FAVORITE_KIND,
            lessonId = null,
            status = PointStatus.All,
            lessons = pointLessons(pointsOutline()),
        )

        assertEquals(listOf("W-2", "C-1", "G-1"), view.rows.map { it.id })
        assertEquals(listOf(PointKind.WORD, PointKind.CHAR, PointKind.GRAMMAR), view.rows.map { it.kind })
    }

    @Test
    fun 列表行按类别取标题拼音与释义() {
        val word = assertNotNull(pointRow(testWord("W-1", "碗", "wǎn", "mangkuk"), state("W-1", 0.35)))
        assertEquals("碗", word.label)
        assertEquals("wǎn", word.hint)
        assertEquals("mangkuk", word.meaning[Langs.ID])
        assertEquals(35, word.percent)
        assertEquals(PointKind.WORD, word.kind)

        val char = assertNotNull(pointRow(testChar("C-1", "碗", listOf("wǎn")), state("C-1", 0.5)))
        assertEquals("碗", char.label)
        assertEquals("wǎn", char.hint)
        assertEquals("", char.meaning[Langs.ID])
        assertEquals(50, char.percent)

        val grammarPoint = testGrammar("G-1", "因为……所以……", "Sebab dan akibat", "Pakai 因为.", "Setara karena.")
        val grammar = assertNotNull(pointRow(grammarPoint, null))
        assertEquals("因为……所以……", grammar.label)
        assertEquals("", grammar.hint)
        assertEquals("Sebab dan akibat", grammar.title[Langs.ID])
        assertEquals("Pakai 因为.", grammar.meaning[Langs.ID])
        assertEquals(0.0, grammar.mastery)
        assertFalse(grammar.mastered)
    }

    @Test
    fun 列表行忽略不认识的话题与题型并收敛掌握度() {
        assertNull(pointRow(KnowledgePoint.Unknown(id = "X-1", level = 3), null))
        assertNull(pointRow(KnowledgePoint.Topic(id = "T-1", level = 3), null))

        val row = assertNotNull(pointRow(testWord("W-1", "碗", "wǎn", "mangkuk"), state("W-1", 1.4)))
        assertEquals(1.0, row.mastery)
        assertEquals(100, row.percent)
    }

    @Test
    fun 整页状态汇总仓库数据() = runTest {
        val state = PointsModel(fullPointsRepositories(), 3, PointKind.WORD).state.first()

        assertTrue(state.loaded)
        assertFalse(state.favorite)
        assertEquals(3, state.level)
        assertEquals(PointKind.WORD, state.kind)
        assertEquals("hsk3", state.courseId)
        assertEquals(5, state.count)
        assertEquals(5, state.countOf(PointStatus.All))
        assertEquals(listOf(2, 2, 1, 0), PointStatus.FILTERS.drop(1).map { state.countOf(it) })
        assertEquals(listOf(1, 2, 3, 4), state.lessons.map { it.order })
        assertEquals(listOf("W-1", "W-2", "W-3", "W-4", "W-5"), state.rows.map { it.id })
        assertTrue(state.practiceEnabled)
    }

    @Test
    fun 切换到薄弱后只留薄弱词() = runTest {
        val model = PointsModel(fullPointsRepositories(), 3, PointKind.WORD)

        model.selectStatus(PointStatus.Weak)
        val state = model.state.first()

        assertEquals(PointStatus.Weak, state.status)
        assertEquals(listOf("W-1", "W-5"), state.rows.map { it.id })
        assertEquals(2, state.count)
        // 各状态的数量不受当前筛选影响（仍是整页的 5 / 2 / 2 / 1 / 0）。
        assertEquals(5, state.countOf(PointStatus.All))
    }

    @Test
    fun 切换类别会清空课筛选() = runTest {
        val model = PointsModel(fullPointsRepositories(), 3, PointKind.WORD)

        model.selectLesson("L-3-05")
        model.selectKind(PointKind.CHAR)
        val charState = model.state.first()
        assertNull(charState.lessonId)
        assertEquals(listOf("C-1", "C-2", "C-3", "C-4", "C-5", "C-6"), charState.rows.map { it.id })

        model.selectKind(PointKind.GRAMMAR)
        val grammarState = model.state.first()
        assertEquals(listOf("G-1", "G-2"), grammarState.rows.map { it.id })
    }

    @Test
    fun 收藏类别整页只显示收藏() = runTest {
        val state = PointsModel(fullPointsRepositories(), 3, FAVORITE_KIND).state.first()

        assertTrue(state.favorite)
        assertEquals(FAVORITE_KIND, state.kind)
        assertEquals(listOf("W-1", "G-1", LOW_LEVEL_WORD_ID), state.rows.map { it.id })
        assertEquals(3, state.count)
        assertTrue(state.practiceEnabled)
    }

    @Test
    fun 收藏页跨级别显示低级别的词() = runTest {
        val repos = fullPointsRepositories()

        // 目标级别 HSK 3 的词汇列表里没有 HSK 2 的「你好」。
        val words = PointsModel(repos, 3, PointKind.WORD).state.first()
        assertFalse(words.rows.any { it.id == LOW_LEVEL_WORD_ID })

        // 收藏页按收藏 id 取考点（pointsByIds），低级别收藏也要显示。
        val favorites = PointsModel(repos, 3, FAVORITE_KIND).state.first()
        val low = assertNotNull(favorites.rows.firstOrNull { it.id == LOW_LEVEL_WORD_ID })
        assertEquals("你好", low.label)
        assertEquals("nǐ hǎo", low.hint)
    }

    @Test
    fun 收藏页不显示级别标签() = runTest {
        val repos = fullPointsRepositories()

        val favorite = PointsModel(repos, 3, FAVORITE_KIND).state.first()
        val words = PointsModel(repos, 3, PointKind.WORD).state.first()

        assertFalse(favorite.showLevelChip)
        assertTrue(words.showLevelChip)
    }

    @Test
    fun 练这些按考点顺序取题并生成播放id() = runTest {
        val target = assertNotNull(PointsModel(fullPointsRepositories(), 3, PointKind.WORD).practice())

        assertEquals("hsk3", target.courseId)
        val parsed = assertIs<PlayIds.Target.Items>(PlayIds.parse(target.playId))
        assertEquals(PRACTICE_KEY, parsed.key)
        assertEquals(listOf("Q-1", "Q-2", "Q-3", "Q-4", "Q-5"), parsed.itemIds)
    }

    @Test
    fun 练这些跟着当前筛选走() = runTest {
        val model = PointsModel(fullPointsRepositories(), 3, PointKind.WORD)

        model.selectStatus(PointStatus.Weak)
        val target = assertNotNull(model.practice())
        val parsed = assertIs<PlayIds.Target.Items>(PlayIds.parse(target.playId))

        assertEquals(listOf("Q-1", "Q-5"), parsed.itemIds)
    }

    @Test
    fun 练这些最多取十个考点() = runTest {
        val words = List(12) { index -> testWord("W-$index", "字", "zì", "kata") }
        val lessons = (0 until 12).associate { index ->
            "L-$index" to testLesson("L-$index", listOf(testPointItem("Q-$index", "W-$index")))
        }
        val outline = CourseOutline(
            id = "hsk3",
            level = 3,
            units = listOf(
                CourseUnit(
                    id = "U-3-1",
                    order = 1,
                    lessons = (0 until 12).map { index ->
                        LessonOutline(id = "L-$index", order = index + 1, newPointIds = listOf("W-$index"))
                    },
                ),
            ),
        )
        val repos = pointsRepositories(words = words, outline = outline, lessons = lessons)

        val target = assertNotNull(PointsModel(repos, 3, PointKind.WORD).practice())
        val parsed = assertIs<PlayIds.Target.Items>(PlayIds.parse(target.playId))

        assertEquals(MAX_PRACTICE_POINTS, parsed.itemIds.size)
        assertEquals("Q-0", parsed.itemIds.first())
    }

    @Test
    fun 没有可判分的题时练这些置灰且不播放() = runTest {
        val repos = pointsRepositories(
            words = listOf(testWord("W-1", "碗", "wǎn", "mangkuk")),
            lessons = mapOf("L-3-04" to testLesson("L-3-04", listOf(testShowItem("Q-demo", "W-1")))),
        )
        val model = PointsModel(repos, 3, PointKind.WORD)

        val state = model.state.first()
        assertFalse(state.practiceEnabled)
        assertNull(model.practice())
    }

    @Test
    fun 收藏只有低级别时练这些置灰() = runTest {
        val repos = pointsRepositories(
            words = listOf(lowLevelWord()),
            favorites = setOf(LOW_LEVEL_WORD_ID),
        )
        val model = PointsModel(repos, 3, FAVORITE_KIND)

        val state = model.state.first()
        assertEquals(listOf(LOW_LEVEL_WORD_ID), state.rows.map { it.id })
        assertFalse(state.practiceEnabled)
        assertNull(model.practice())
    }

    @Test
    fun 没有课程时不能播放() = runTest {
        val repos = pointsRepositories(words = pointsWords(), course = null)
        val model = PointsModel(repos, 3, PointKind.WORD)

        val state = model.state.first()
        assertEquals("", state.courseId)
        assertFalse(state.practiceEnabled)
        assertNull(model.practice())
    }

    private fun words(count: Int): List<KnowledgePoint> =
        List(count) { index -> KnowledgePoint.Word(id = "W-${index + 1}", level = 3, hanzi = "字", pinyin = "zì") }

    private fun state(pointId: String, mastery: Double, familiar: Boolean = false): KnowledgeState =
        KnowledgeState(pointId = pointId, mastery = mastery, familiar = familiar)
}
