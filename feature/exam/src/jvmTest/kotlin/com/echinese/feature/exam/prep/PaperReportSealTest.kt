package com.echinese.feature.exam.prep

import com.echinese.core.designsystem.components.seal.SealTone
import com.echinese.core.model.study.PaperResult
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

/** XLG-CS-2：成绩报告的圆章只在有及格线时出现，达到线盖通过章、没达到盖未通过章。 */
class PaperReportSealTest {

    private fun result(total: Double): PaperResult = PaperResult(
        paperId = "mock-hsk3-1",
        total = total,
        totalMax = 300.0,
        atMs = 1L,
    )

    @Test
    fun `达到及格线盖通过章`() {
        assertEquals(SealTone.Pass, reportSealTone(result(180.0), 180.0))
        assertEquals(SealTone.Pass, reportSealTone(result(200.0), 180.0))
    }

    @Test
    fun `低于及格线盖未通过章`() {
        assertEquals(SealTone.Fail, reportSealTone(result(138.0), 180.0))
        assertEquals(SealTone.Fail, reportSealTone(result(179.9), 180.0))
    }

    @Test
    fun `没有及格线或没有成绩时不盖印章`() {
        assertNull(reportSealTone(result(200.0), null))
        assertNull(reportSealTone(null, 180.0))
    }
}
