package com.echinese.engine.step.kit

import kotlin.test.Test
import kotlin.test.assertEquals

/** 拼音借邻空：只压缩到字格 + 邻空的宽度，绝不放大，也不撑开字距。 */
class PinyinLabelTest {
    @Test
    fun 拼音放得下时保持原比例() {
        assertEquals(1f, pinyinFitScale(naturalWidthPx = 80f, fitWidthPx = 100f))
        assertEquals(1f, pinyinFitScale(naturalWidthPx = 100f, fitWidthPx = 100f))
    }

    @Test
    fun 拼音超过邻空宽度时等比压缩() {
        assertEquals(0.8f, pinyinFitScale(naturalWidthPx = 100f, fitWidthPx = 80f), 0.0001f)
    }

    @Test
    fun 空文本和非法宽度不缩放() {
        assertEquals(1f, pinyinFitScale(naturalWidthPx = 0f, fitWidthPx = 80f))
        assertEquals(1f, pinyinFitScale(naturalWidthPx = 100f, fitWidthPx = 0f))
        assertEquals(1f, pinyinFitScale(naturalWidthPx = -1f, fitWidthPx = -1f))
    }
}
