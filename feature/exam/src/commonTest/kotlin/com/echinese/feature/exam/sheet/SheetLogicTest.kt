package com.echinese.feature.exam.sheet

import com.echinese.core.model.Langs
import com.echinese.core.model.LocalizedText
import com.echinese.core.model.exam.Paper
import com.echinese.core.model.ext.Position
import com.echinese.engine.exam.api.ItemMark
import com.echinese.engine.exam.api.SheetCell
import com.echinese.engine.exam.navigation.ForwardOnlyNavigation
import com.echinese.engine.exam.navigation.FreeNavigation
import com.echinese.engine.exam.navigation.SectionLockedNavigation
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class SheetLogicTest {
    private fun cell(
        itemId: String,
        number: Int,
        position: Position,
        mark: ItemMark = ItemMark.Unanswered,
    ): SheetCell = SheetCell(itemId = itemId, number = number, position = position, mark = mark)

    private fun paper(navigation: String): Paper = Paper(
        id = "p-test",
        subjectId = "hsk",
        title = LocalizedText.Empty,
        navigation = navigation,
    )

    private val current = Position(0, 0, 1)

    @Test
    fun 格子状态覆盖已答未答标记当前与锁定() {
        val answered = sheetCellUi(
            cell("q1", 1, Position(0, 0, 0), ItemMark.Answered),
            current = current,
            locked = false,
        )
        assertFalse(answered.current)
        assertTrue(answered.enabled)
        assertEquals(ItemMark.Answered, answered.mark)

        val unanswered = sheetCellUi(
            cell("q2", 2, Position(0, 0, 1)),
            current = current,
            locked = false,
        )
        assertTrue(unanswered.current)
        assertTrue(unanswered.enabled)
        assertEquals(ItemMark.Unanswered, unanswered.mark)

        // 标记和当前可以同时成立：截图里第 2 题既是标记题也是当前题。
        val flaggedCurrent = sheetCellUi(
            cell("q2", 2, Position(0, 0, 1), ItemMark.Flagged),
            current = current,
            locked = false,
        )
        assertTrue(flaggedCurrent.current)
        assertTrue(flaggedCurrent.enabled)
        assertEquals(ItemMark.Flagged, flaggedCurrent.mark)

        val locked = sheetCellUi(
            cell("q3", 3, Position(1, 0, 0), ItemMark.Answered),
            current = current,
            locked = true,
        )
        assertFalse(locked.current)
        assertFalse(locked.enabled)
    }

    @Test
    fun 未答数量只统计当前分部和未作答的题() {
        val cells = listOf(
            cell("q1", 1, Position(0, 0, 0), ItemMark.Answered),
            cell("q2", 2, Position(0, 0, 1)),
            cell("q3", 3, Position(0, 0, 2), ItemMark.Flagged),
            cell("q4", 4, Position(1, 0, 0)),
            cell("q5", 5, Position(1, 0, 1), ItemMark.Answered),
        )
        assertEquals(2, unansweredCount(cells, answered = setOf("q1", "q5"), section = 0))
        assertEquals(1, unansweredCount(cells, answered = setOf("q1", "q5"), section = 1))
        assertEquals(0, unansweredCount(cells, answered = setOf("q1", "q2", "q3"), section = 0))
        assertEquals(0, unansweredCount(cells, answered = emptySet(), section = 2))
    }

    @Test
    fun 底部按钮文字随翻页策略变化() {
        assertTrue(SectionLockedNavigation.sectionSubmit)
        assertEquals("exam.sheet.submit_section", sheetSubmitLabelKey(SectionLockedNavigation.sectionSubmit))

        for (policy in listOf(FreeNavigation, ForwardOnlyNavigation)) {
            assertFalse(policy.sectionSubmit)
            assertEquals("exam.sheet.submit", sheetSubmitLabelKey(policy.sectionSubmit))
        }
    }

    @Test
    fun 已交和未开放的分部锁定() {
        // 已交分部：即使不是当前分部也锁定。
        assertTrue(sheetSectionLocked(0, currentSection = 1, submittedSections = setOf(0), sectionSubmit = true))
        // 分部交卷策略下，后续分部未开放。
        assertTrue(sheetSectionLocked(2, currentSection = 1, submittedSections = emptySet(), sectionSubmit = true))
        // 当前分部可以作答。
        assertFalse(sheetSectionLocked(1, currentSection = 1, submittedSections = emptySet(), sectionSubmit = true))
        // 自由翻页 / 只能往后翻：所有分部都可以点。
        assertFalse(sheetSectionLocked(2, currentSection = 1, submittedSections = emptySet(), sectionSubmit = false))
    }

    @Test
    fun 只能往后翻时当前题之前的格子不可点() {
        val forward = paper(ForwardOnlyNavigation.type)
        assertFalse(
            sheetCellEnabled(
                paper = forward,
                position = Position(0, 0, 0),
                current = Position(0, 0, 1),
                submittedSections = emptySet(),
                locked = false,
            ),
        )
        assertTrue(
            sheetCellEnabled(
                paper = forward,
                position = Position(0, 0, 1),
                current = Position(0, 0, 1),
                submittedSections = emptySet(),
                locked = false,
            ),
        )
        assertTrue(
            sheetCellEnabled(
                paper = forward,
                position = Position(1, 0, 0),
                current = Position(0, 0, 1),
                submittedSections = emptySet(),
                locked = false,
            ),
        )
    }

    @Test
    fun 分部标题是中文点界面语言加题号范围() {
        val title = LocalizedText.of(
            Langs.ID to "Mendengar",
            Langs.EN to "Listening",
            Langs.ZH to "听力",
        )
        assertEquals("听力 · Mendengar 1–2", sheetSectionTitle(title, Langs.ID, first = 1, last = 2))
        assertEquals("听力 · Listening 46–90", sheetSectionTitle(title, Langs.EN, first = 46, last = 90))
        assertEquals("听力 91–100", sheetSectionTitle(title, Langs.ZH, first = 91, last = 100))
    }
}
