package com.echinese.feature.exam.run

import com.echinese.core.model.Langs
import com.echinese.core.model.LocalizedText
import com.echinese.core.model.content.Step
import com.echinese.core.model.content.StemBlock
import com.echinese.core.model.exam.Group
import com.echinese.core.model.exam.Paper
import com.echinese.core.model.exam.Section
import com.echinese.core.model.ext.Position
import com.echinese.core.model.ext.TimerState
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class ExamRunLogicTest {
    private fun item(id: String) = Step(id = id, type = "single_choice")

    private fun group(id: String, vararg itemIds: String, material: List<StemBlock> = emptyList()) =
        Group(id = id, material = material, items = itemIds.map(::item))

    private fun section(id: String, vararg groups: Group) =
        Section(id = id, title = LocalizedText.of(Langs.ZH to id), groups = groups.toList())

    private fun paper(vararg sections: Section) = Paper(
        id = "p-test",
        subjectId = "hsk",
        title = LocalizedText.of(Langs.ID to "Simulasi", Langs.ZH to "模考"),
        sections = sections.toList(),
    )

    /** 两个分部：听力 2 题、阅读 1 题。 */
    private val twoSections = paper(
        section("listening", group("g1", "a", "b")),
        section("reading", group("g2", "c")),
    )

    @Test
    fun 倒计时格式为分秒() {
        assertEquals("0:00", formatCountdown(0))
        assertEquals("0:45", formatCountdown(45))
        assertEquals("1:15", formatCountdown(75))
        assertEquals("12:34", formatCountdown(754))
        assertEquals("0:00", formatCountdown(-3))
    }

    @Test
    fun 剩余一分钟含六十秒变红() {
        assertTrue(isLastMinute(60))
        assertTrue(isLastMinute(0))
        assertFalse(isLastMinute(61))
    }

    @Test
    fun 不计时试卷不显示倒计时() {
        assertFalse(hasCountdown(TimerState(remainingSec = emptyMap(), activeKey = "paper")))
        assertTrue(hasCountdown(TimerState(remainingSec = mapOf("paper" to 1800), activeKey = "paper")))
        assertTrue(hasCountdown(TimerState(remainingSec = mapOf("listening" to 45), activeKey = "listening")))
    }

    @Test
    fun 下一题在分部末题变为交本部分() {
        assertEquals(ExamFooterAction.Next, footerAction(twoSections, Position(0, 0, 0)))
        assertEquals(ExamFooterAction.SubmitSection, footerAction(twoSections, Position(0, 0, 1)))
    }

    @Test
    fun 整卷末题变为交卷() {
        assertEquals(ExamFooterAction.Submit, footerAction(twoSections, Position(1, 0, 0)))
        // 自由翻页（不按分部交卷）：跨分部直接下一题，只有最后一题交卷
        assertEquals(ExamFooterAction.Next, footerAction(twoSections, Position(0, 0, 1), sectionSubmit = false))
        assertEquals(ExamFooterAction.Submit, footerAction(paper(section("only", group("g", "a"))), Position(0, 0, 0)))
    }

    @Test
    fun 分部末题的按钮文案键() {
        assertEquals("exam.run.next", footerLabelKey(footerAction(twoSections, Position(0, 0, 0))))
        assertEquals("exam.run.submit_section", footerLabelKey(footerAction(twoSections, Position(0, 0, 1))))
        assertEquals("exam.run.submit", footerLabelKey(footerAction(twoSections, Position(1, 0, 0))))
    }

    @Test
    fun 第一题禁用上一题其余题可用() {
        assertFalse(previousEnabled(twoSections, Position(0, 0, 0)))
        assertTrue(previousEnabled(twoSections, Position(0, 0, 1)))
        assertTrue(previousEnabled(twoSections, Position(1, 0, 0)))
    }

    @Test
    fun 题号在分部内重新计数() {
        assertEquals(1, sectionQuestionNumber(twoSections, Position(0, 0, 0)))
        assertEquals(2, sectionQuestionNumber(twoSections, Position(0, 0, 1)))
        assertEquals(1, sectionQuestionNumber(twoSections, Position(1, 0, 0)))
        assertEquals(2, sectionItemCount(twoSections, 0))
        assertEquals(1, sectionItemCount(twoSections, 1))
        assertEquals(3, totalItemCount(twoSections))
    }

    @Test
    fun 部分序号用分部下标而不是题组序号() {
        assertEquals(1, partNumber(Position(0, 0, 0)))
        // 同一个分部里的不同题组仍然是第 1 部分。
        assertEquals(1, partNumber(Position(0, 2, 5)))
        assertEquals(2, partNumber(Position(1, 0, 0)))
        assertEquals(3, partNumber(Position(2, 1, 0)))
    }

    @Test
    fun 空题组不占题目位置() {
        val sparse = paper(
            section("one", group("g1", "a"), group("empty")),
            section("two", group("g2", "b")),
        )
        assertEquals(2, totalItemCount(sparse))
        assertEquals(Position(1, 0, 0), positionsOf(sparse).last())
        assertEquals(ExamFooterAction.SubmitSection, footerAction(sparse, Position(0, 0, 0)))
    }

    @Test
    fun 分部标签中文加界面语言() {
        val title = LocalizedText.of(Langs.ZH to "听力", Langs.ID to "Mendengar", Langs.EN to "Listening")
        assertEquals("听力 · Mendengar", sectionTabLabel(title, Langs.ID))
        assertEquals("听力 · Listening", sectionTabLabel(title, Langs.EN))
        assertEquals("听力", sectionTabLabel(title, Langs.ZH))
    }

    @Test
    fun 头部标题组合等级和试卷名() {
        assertEquals("HSK 4 · Simulasi", paperHeading(twoSections.copy(level = "HSK 4"), Langs.ID))
        assertEquals("Simulasi", paperHeading(twoSections, Langs.ID))
    }

    @Test
    fun 头部标题已含级别时不再重复拼级别() {
        val titled = twoSections.copy(
            level = "HSK 3",
            title = LocalizedText.of(
                Langs.ID to "Simulasi 1 · HSK 3",
                Langs.EN to "Mock test 1 · HSK 3",
                Langs.ZH to "模考 1 · HSK 3",
            ),
        )

        assertEquals("Simulasi 1 · HSK 3", paperHeading(titled, Langs.ID))
        assertEquals("Mock test 1 · HSK 3", paperHeading(titled, Langs.EN))
        assertEquals("模考 1 · HSK 3", paperHeading(titled, Langs.ZH))
        // 标题不含级别时仍然拼上。
        assertEquals("HSK 3 · Simulasi", paperHeading(twoSections.copy(level = "HSK 3"), Langs.ID))
    }

    @Test
    fun 音频材料不进入普通题干列() {
        val audio = StemBlock(type = "audio")
        val text = StemBlock(type = "text")
        val mixed = Group(id = "g", material = listOf(audio, text), items = listOf(item("a")))
        assertEquals(listOf(text), materialWithoutAudio(mixed))
        assertEquals(listOf(audio), materialAudio(mixed))
    }

    @Test
    fun 题号指令为空时只显示题号() {
        assertEquals("3.", questionLabel(3, null))
        assertEquals("3.", questionLabel(3, "   "))
        assertEquals("3. Baca, lalu jawab", questionLabel(3, "Baca, lalu jawab"))
    }
}
