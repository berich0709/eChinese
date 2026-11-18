package com.echinese.feature.exam.run

import com.echinese.core.model.Langs
import com.echinese.core.model.LocalizedText
import com.echinese.core.model.content.Step
import com.echinese.core.model.exam.Group
import com.echinese.core.model.exam.Paper
import com.echinese.core.model.exam.Section
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class ConfirmLogicTest {
    private fun item(id: String) = Step(id = id, type = "single_choice")

    private fun group(id: String, vararg itemIds: String) =
        Group(id = id, items = itemIds.map(::item))

    private fun section(id: String, vararg groups: Group) =
        Section(id = id, title = LocalizedText.of(Langs.ZH to id), groups = groups.toList())

    /** 两个分部：听力 3 题、阅读 2 题。 */
    private val twoSections = Paper(
        id = "p-test",
        subjectId = "hsk",
        title = LocalizedText.of(Langs.ID to "Simulasi", Langs.ZH to "模考"),
        sections = listOf(
            section("listening", group("g1", "a", "b", "c")),
            section("reading", group("g2", "d", "e")),
        ),
    )

    @Test
    fun 考试中拦截返回交卷后放行() {
        assertTrue(interceptBack(finished = false))
        assertFalse(interceptBack(finished = true))

        assertEquals(ConfirmKind.Exit, backConfirmation(finished = false, practice = false)?.kind)
        assertNull(backConfirmation(finished = true, practice = false))
    }

    @Test
    fun 退出确认区分考试和练习说明() {
        val exam = exitConfirmation(practice = false)
        assertEquals(ConfirmKind.Exit, exam.kind)
        assertEquals("exam.confirm.exit_title", exam.titleKey)
        assertEquals("exam.confirm.exit_message", exam.messageKey)
        assertEquals("exam.confirm.exit_stay", exam.primaryKey)
        assertEquals("exam.confirm.exit_leave", exam.dangerKey)
        assertEquals(0, exam.unanswered)

        assertEquals("exam.confirm.exit_practice", exitConfirmation(practice = true).messageKey)
    }

    @Test
    fun 整卷提交确认统计所有分部未答() {
        val spec = submitConfirmation(twoSections, answered = setOf("a", "d"))
        assertEquals(ConfirmKind.Submit, spec.kind)
        assertEquals(3, spec.unanswered)
        assertEquals("exam.confirm.submit_title", spec.titleKey)
        assertEquals("exam.confirm.submit_message", spec.messageKey)
        assertEquals("exam.confirm.submit_check", spec.primaryKey)
        assertEquals("exam.confirm.submit_confirm", spec.dangerKey)
    }

    @Test
    fun 全部答完时提交文案不再提示未答() {
        val spec = submitConfirmation(twoSections, answered = setOf("a", "b", "c", "d", "e"))
        assertEquals(0, spec.unanswered)
        assertEquals("exam.confirm.submit_message_none", spec.messageKey)
    }

    @Test
    fun 交本部分只统计本分部未答() {
        val first = sectionConfirmation(twoSections, answered = setOf("a", "d"), section = 0)
        assertEquals(ConfirmKind.SubmitSection, first.kind)
        assertEquals(2, first.unanswered)
        assertEquals("exam.confirm.section_title", first.titleKey)
        assertEquals("exam.confirm.section_message", first.messageKey)
        assertEquals("exam.confirm.submit_check", first.primaryKey)
        assertEquals("exam.confirm.section_confirm", first.dangerKey)

        val second = sectionConfirmation(twoSections, answered = setOf("a", "d"), section = 1)
        assertEquals(1, second.unanswered)
    }

    @Test
    fun 本分部全部答完时文案说明不能再修改() {
        val spec = sectionConfirmation(twoSections, answered = setOf("a", "b", "c"), section = 0)
        assertEquals(0, spec.unanswered)
        assertEquals("exam.confirm.section_message_none", spec.messageKey)
    }

    @Test
    fun 未知分部没有未答题() {
        val spec = sectionConfirmation(twoSections, answered = emptySet(), section = 9)
        assertEquals(0, spec.unanswered)
        assertEquals("exam.confirm.section_message_none", spec.messageKey)
    }
}
