package com.echinese.feature.exam.prep

import com.echinese.core.designsystem.i18n.problems
import com.echinese.core.model.Langs
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/**
 * B-20：备考页模考行的「看报告」入口——只有做过的卷（有分数和交卷时间）才显示，
 * 没做过的卷仍只能整行点进去开考；入口文案三语齐全。数据用 [testMockPapers]，不联网。
 */
class PrepMockReportTest {
    @Test
    fun 只有做过的模考才有报告入口() {
        val mocks = mockRows(testMockPapers)
        assertEquals(listOf("mock-hsk3-1"), mocks.filter(::showReport).map { it.id })
        assertEquals(1, mocks.count(::showReport))
    }

    @Test
    fun 缺分数或交卷时间不显示报告入口() {
        val taken = MockPaperUi(id = "mock-hsk3-1", lastScore = 138.0, lastAtMs = MOCK_AT_MS)
        assertTrue(showReport(taken))
        assertFalse(showReport(taken.copy(lastScore = null)))
        assertFalse(showReport(taken.copy(lastAtMs = null)))
        assertFalse(showReport(MockPaperUi(id = "mock-hsk3-1")))
    }

    @Test
    fun 看报告文案三语齐全() {
        assertTrue(PrepStrings.problems().isEmpty(), PrepStrings.problems().toString())
        assertEquals("Laporan", PrepStrings.forLang(Langs.ID)["exam.prep.mock_report"])
        assertEquals("Report", PrepStrings.forLang(Langs.EN)["exam.prep.mock_report"])
        assertEquals("报告", PrepStrings.forLang(Langs.ZH)["exam.prep.mock_report"])
    }
}
