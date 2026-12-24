package com.echinese.core.designsystem.components.basic

import com.echinese.core.designsystem.tokens.Skins
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals

class StatusBadgeTest {
    @Test
    fun allSixFigmaBadgeTonesMapToDistinctSemanticColors() {
        val c = Skins.porcelain.colors
        val mapped = BadgeTone.entries.associateWith { badgeColors(it, c) }
        assertEquals(c.brandSoft, mapped[BadgeTone.Brand]?.background)
        assertEquals(c.goldSoft, mapped[BadgeTone.Gold]?.background)
        assertEquals(c.badBg, mapped[BadgeTone.Danger]?.background)
        assertEquals(c.examSoft, mapped[BadgeTone.Exam]?.background)
        assertEquals(c.aiSoft, mapped[BadgeTone.Ai]?.background)
        assertEquals(c.okBg, mapped[BadgeTone.Ok]?.background)
        assertNotEquals(mapped[BadgeTone.Brand], mapped[BadgeTone.Danger])
    }
}
