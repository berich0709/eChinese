package com.echinese.feature.learn.lessonpage

import com.echinese.core.designsystem.i18n.DesignStrings
import com.echinese.core.designsystem.i18n.Strings
import com.echinese.core.model.LangCode
import com.echinese.core.model.Langs
import com.echinese.core.model.LocalizedText
import com.echinese.core.model.course.CourseOutline
import com.echinese.core.model.course.CourseSummary
import com.echinese.core.model.course.CourseUnit
import com.echinese.core.model.course.LessonOutline
import com.echinese.core.model.course.SectionOutline
import com.echinese.core.model.syllabus.KnowledgePoint
import com.echinese.feature.learn.catalog.catalogRepositories
import com.echinese.feature.learn.catalog.knowledge
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/**
 * 12-18 真机回归 ②：课页「掌握 x / y」与「本课学什么」必须同一来源。
 * 本课考点只认大纲 newPointIds（后端课的字词由 LearnCourseContent 从课程字词快照组出来），
 * 分母永远等于列表条数，没有考点时两处都不显示数字。
 */
class CourseLessonPointsTest {

    private fun text(zh: String) = LocalizedText.of(Langs.ID to zh, Langs.EN to zh, Langs.ZH to zh)

    private fun strings(lang: LangCode) = Strings(lang, listOf(LessonPageStrings, DesignStrings))

    private fun word(id: String, hanzi: String, pinyin: String) =
        KnowledgePoint.Word(id = id, level = 1, hanzi = hanzi, pinyin = pinyin)

    private fun outline(newPointIds: List<String>, estMinutes: Int = 0): LessonOutline = LessonOutline(
        id = "ls_h1l2",
        order = 2,
        title = text("我是学生"),
        estMinutes = estMinutes,
        newPointIds = newPointIds,
    )

    @Test
    fun 大纲newPointIds决定本课学什么且不列考纲外的点() {
        val state = courseLessonState(
            lesson = outline(listOf("W-菜单")),
            progress = null,
            states = emptyMap(),
            points = listOf(
                word("W-菜单", "菜单", "càidān"),
                word("W-米饭", "米饭", "mǐfàn"),
            ),
        )

        assertEquals(listOf("菜单"), state.words.map { it.hanzi })
        assertEquals(1, state.pointCount)
    }

    @Test
    fun 考纲查不到的id不占分母且没有考点时两处都不显示数字() {
        val missing = courseLessonState(
            lesson = outline(listOf("kp_shi", "kp_xuesheng"), estMinutes = 12),
            progress = null,
            states = emptyMap(),
            points = emptyList(),
        )
        assertTrue(missing.words.isEmpty())
        assertEquals(0, missing.pointCount)
        assertEquals("约 12 分钟", heroMeta(missing, strings(Langs.ZH)))
        assertFalse(heroMeta(missing, strings(Langs.ZH)).contains("掌握"))

        val noTime = courseLessonState(outline(emptyList()), null, emptyMap(), emptyList())
        assertEquals(0, noTime.pointCount)
        assertEquals("", heroMeta(noTime, strings(Langs.ZH)))
    }

    @Test
    fun 掌握数与列表条数同一来源() {
        val state = courseLessonState(
            lesson = outline(listOf("kp_shi", "kp_xuesheng", "kp_laoshi"), estMinutes = 12),
            progress = null,
            states = mapOf(
                "kp_shi" to knowledge("kp_shi", 0.9),
                "kp_xuesheng" to knowledge("kp_xuesheng", 0.2),
            ),
            points = listOf(
                word("kp_shi", "是", "shì"),
                word("kp_xuesheng", "学生", "xuésheng"),
            ),
        )

        // 大纲有 3 个 id，考纲只返回 2 个：分母跟列表条数一致，不把没列出来的 id 算进去。
        assertEquals(listOf("是", "学生"), state.words.map { it.hanzi })
        assertEquals(1, state.mastered)
        assertEquals(2, state.pointCount)
        assertEquals(state.words.size + state.chars.size + state.grammar.size, state.pointCount)
        assertEquals("约 12 分钟 · 掌握 1 / 2", heroMeta(state, strings(Langs.ZH)))
    }

    @Test
    fun 汉字行去重隐藏的字不计入分母() {
        val lesson = outline(listOf("W-杯", "C-杯"))
        val points = listOf(
            word("W-杯", "杯", "bēi"),
            KnowledgePoint.Char(id = "C-杯", level = 3, char = "杯", pinyin = listOf("bēi")),
        )

        val state = courseLessonState(
            lesson = lesson,
            progress = null,
            states = mapOf("C-杯" to knowledge("C-杯", 0.9)),
            points = points,
        )

        // 汉字行被词行占用的「杯」不显示，也就不计入分母；只有显示出来的词算掌握。
        assertEquals(listOf("杯"), state.words.map { it.hanzi })
        assertTrue(state.chars.isEmpty())
        assertEquals(1, state.pointCount)
        assertEquals(0, state.mastered)
    }

    @Test
    fun 查不到任何掌握状态时头图显示本课生词数三语() {
        val points = listOf(
            word("kp_ni", "你", "nǐ"),
            word("kp_hao", "好", "hǎo"),
        )
        val state = courseLessonState(
            lesson = outline(listOf("kp_ni", "kp_hao"), estMinutes = 12),
            progress = null,
            states = emptyMap(),
            points = points,
        )

        assertFalse(state.masteryKnown)
        assertEquals("约 12 分钟 · 本课 2 个生词", heroMeta(state, strings(Langs.ZH)))
        assertEquals("about 12 min · This lesson has 2 new words", heroMeta(state, strings(Langs.EN)))
        assertEquals("±12 menit · Pelajaran ini punya 2 kosakata baru", heroMeta(state, strings(Langs.ID)))
        assertEquals("本课 2 个生词", heroMeta(state.copy(estMinutes = 0), strings(Langs.ZH)))

        // 只要列出的考点里查得到一条掌握状态，就仍显示「掌握 x / y」。
        val known = courseLessonState(
            lesson = outline(listOf("kp_ni", "kp_hao"), estMinutes = 12),
            progress = null,
            states = mapOf("kp_ni" to knowledge("kp_ni", 0.9)),
            points = points,
        )
        assertTrue(known.masteryKnown)
        assertEquals("约 12 分钟 · 掌握 1 / 2", heroMeta(known, strings(Langs.ZH)))
    }

    @Test
    fun 我是学生按大纲entries列出六个词() = runTest {
        val words = listOf(
            Triple("kp_shi000000001", "是", "shì"),
            Triple("kp_xuesheng0001", "学生", "xuésheng"),
            Triple("kp_laoshi000001", "老师", "lǎoshī"),
            Triple("kp_zhongguo0001", "中国", "Zhōngguó"),
            Triple("kp_hanyu0000001", "汉语", "Hànyǔ"),
            Triple("kp_xuexi0000001", "学习", "xuéxí"),
        )
        val outline = CourseOutline(
            id = "cr_h1",
            level = 1,
            units = listOf(
                CourseUnit(
                    id = "un_h1u200000000",
                    order = 1,
                    title = text("第二单元"),
                    lessons = listOf(
                        LessonOutline(
                            id = "ls_h1l400000000",
                            order = 4,
                            title = text("我是学生"),
                            estMinutes = 12,
                            newPointIds = words.map { it.first },
                            sections = listOf(
                                SectionOutline(
                                    kind = "se_h1l4s1000000",
                                    summary = text("学一学"),
                                    itemCount = 2,
                                    estMinutes = 4,
                                ),
                            ),
                        ),
                    ),
                ),
            ),
        )
        val repos = catalogRepositories(
            course = CourseSummary(id = "cr_h1", level = 1, title = text("HSK 1 · 问候与自我介绍")),
            outline = outline,
            progress = emptyList(),
            states = emptyMap(),
            points = words.map { (id, hanzi, pinyin) -> word(id, hanzi, pinyin) },
        )

        val state = CourseLessonModel(repos, "cr_h1", "ls_h1l400000000").state.first()

        assertEquals(listOf("是", "学生", "老师", "中国", "汉语", "学习"), state.words.map { it.hanzi })
        assertEquals(listOf("shì", "xuésheng", "lǎoshī", "Zhōngguó", "Hànyǔ", "xuéxí"), state.words.map { it.pinyin })
        assertEquals(6, state.pointCount)
        assertFalse(state.masteryKnown)
        assertEquals("约 12 分钟 · 本课 6 个生词", heroMeta(state, strings(Langs.ZH)))
    }
}
