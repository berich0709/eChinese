package com.echinese.core.designsystem.components.shelf

import com.echinese.core.designsystem.tokens.Skins
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class BookCoverTest {
    @Test
    fun 没有进度时不画进度条() {
        assertNull(coverProgress(null))
    }

    @Test
    fun 进度夹在0到1之间() {
        assertEquals(0f, coverProgress(-0.5f))
        assertEquals(0f, coverProgress(0f))
        assertEquals(0.45f, coverProgress(0.45f))
        assertEquals(1f, coverProgress(1f))
        assertEquals(1f, coverProgress(2.5f))
    }

    @Test
    fun 进度是NaN时按0处理() {
        assertEquals(0f, coverProgress(Float.NaN))
    }

    @Test
    fun 进度是无穷时收敛到边界() {
        assertEquals(1f, coverProgress(Float.POSITIVE_INFINITY))
        assertEquals(0f, coverProgress(Float.NEGATIVE_INFINITY))
    }

    @Test
    fun 小封面只取书名首两字() {
        assertEquals("错题", miniCoverTitle("错题本"))
        assertEquals("Bu", miniCoverTitle("Buku salah"))
        assertEquals("", miniCoverTitle("   "))
    }

    @Test
    fun 封面四色都来自token() {
        val colors = Skins.default.colors
        assertEquals(colors.coverRed, coverBackground(CoverTone.Red, colors))
        assertEquals(colors.coverGreen, coverBackground(CoverTone.Green, colors))
        assertEquals(colors.coverInk, coverBackground(CoverTone.Ink, colors))
        assertEquals(colors.coverOchre, coverBackground(CoverTone.Ochre, colors))
    }

}
