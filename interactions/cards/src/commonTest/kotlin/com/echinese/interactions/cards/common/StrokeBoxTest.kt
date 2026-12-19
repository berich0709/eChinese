package com.echinese.interactions.cards.common

import androidx.compose.ui.unit.dp
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class StrokeBoxTest {
    @Test
    fun 不超过两个字用64dp大格() {
        val one = strokeBoxSpec("茶")
        assertEquals(listOf("茶"), one.chars)
        assertEquals(64.dp, one.cell)
        assertTrue(one.large)
        assertEquals(64.dp, strokeBoxSpec("菜单").cell)
    }

    @Test
    fun 三个字以上用28dp小格() {
        val spec = strokeBoxSpec("服务员")
        assertEquals(listOf("服", "务", "员"), spec.chars)
        assertEquals(28.dp, spec.cell)
        assertFalse(spec.large)
    }

    @Test
    fun 空白被去掉_空文本保留一个空格子() {
        assertEquals(listOf("我", "们"), strokeBoxSpec(" 我 们 ").chars)
        val blank = strokeBoxSpec("   ")
        assertEquals(listOf(""), blank.chars)
        assertEquals(64.dp, blank.cell)
        assertTrue(blank.large)
    }
}
