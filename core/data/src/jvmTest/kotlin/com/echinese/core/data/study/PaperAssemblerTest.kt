package com.echinese.core.data.study

import com.echinese.core.model.v2.PaperGroup
import com.echinese.core.model.v2.PaperPart
import com.echinese.core.model.v2.PaperV2
import kotlin.test.Test
import kotlin.test.assertEquals

class PaperAssemblerTest {
    private val paper = PaperV2(
        id = "mock-hsk3-1",
        kind = "mock",
        level = 3,
        timing = "paper_total",
        parts = listOf(PaperPart(id = "p1", part = "listening", groups = listOf(PaperGroup(id = "g1")))),
    )

    @Test
    fun 分部没写时长时用试卷列表的整卷时长() {
        val play = paper.toPaper(totalMax = 300, passLine = null, totalDurationSec = 1800)
        assertEquals("paper_total", play.timing)
        assertEquals(1800, play.durationSec)
    }

    @Test
    fun 都没有时长时仍降级为不限时() {
        assertEquals("untimed", paper.toPaper(totalMax = 300, passLine = null).timing)
    }
}
