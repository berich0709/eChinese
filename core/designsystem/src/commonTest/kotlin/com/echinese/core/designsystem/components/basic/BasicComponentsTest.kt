package com.echinese.core.designsystem.components.basic

import com.echinese.core.designsystem.tokens.Skins
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class BasicComponentsTest {
    private val colors = Skins.default.colors

    @Test
    fun 胶囊标签五种语义取色来自token() {
        assertEquals(ChipStyle(colors.okBg, colors.okDark, null), chipStyle(ChipTone.Free, colors))
        assertEquals(ChipStyle(colors.goldSoft, colors.goldDark, null), chipStyle(ChipTone.Prem, colors))
        assertEquals(ChipStyle(colors.goldSoft, colors.goldDark, colors.gold), chipStyle(ChipTone.Pend, colors))
        assertEquals(ChipStyle(colors.brandSoft, colors.brandInk, null), chipStyle(ChipTone.Brand, colors))
        assertEquals(ChipStyle(colors.line, colors.muted, null), chipStyle(ChipTone.Grey, colors))
    }

    @Test
    fun 只有待批改标签带虚线描边() {
        ChipTone.entries.forEach { tone ->
            val style = chipStyle(tone, colors)
            if (tone == ChipTone.Pend) {
                assertEquals(colors.gold, style.border)
            } else {
                assertNull(style.border)
            }
        }
    }

    @Test
    fun 待批改标签与付费标签同底但多一条金色虚线() {
        val prem = chipStyle(ChipTone.Prem, colors)
        val pend = chipStyle(ChipTone.Pend, colors)
        assertEquals(prem.container, pend.container)
        assertEquals(prem.content, pend.content)
        assertNull(prem.border)
        assertEquals(colors.gold, pend.border)
    }

    @Test
    fun 进度越界和NaN都收敛到0到1() {
        assertEquals(0f, progressFraction(-0.5f))
        assertEquals(0f, progressFraction(0f))
        assertEquals(0.45f, progressFraction(0.45f))
        assertEquals(1f, progressFraction(1f))
        assertEquals(1f, progressFraction(2.5f))
        assertEquals(0f, progressFraction(Float.NaN))
        assertEquals(1f, progressFraction(Float.POSITIVE_INFINITY))
        assertEquals(0f, progressFraction(Float.NEGATIVE_INFINITY))
    }

    @Test
    fun 进度取色默认使用品牌色与分隔线() {
        assertNotEquals(colors.brand, colors.line)
        assertTrue(colors.onBrand.copy(alpha = 0.35f).alpha < 1f)
    }
}
