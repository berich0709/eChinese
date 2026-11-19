package com.echinese.engine.lesson.ui

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** M-22：连对标签的显示规则——3 连对起显示，答错清零后不再显示。 */
class ComboLabelTest {
    @Test
    fun 连对少于三次不显示标签() {
        assertFalse(comboLabelVisible(0))
        assertFalse(comboLabelVisible(1))
        assertFalse(comboLabelVisible(2))
    }

    @Test
    fun 连对三次及以上显示标签() {
        assertTrue(comboLabelVisible(ComboLabelThreshold))
        assertTrue(comboLabelVisible(3))
        assertTrue(comboLabelVisible(4))
        assertTrue(comboLabelVisible(10))
    }

    @Test
    fun 负数连对不显示标签() {
        assertFalse(comboLabelVisible(-1))
    }

    @Test
    fun 阈值是三次() {
        assertEquals(3, ComboLabelThreshold, "连对标签从 3 连对开始显示")
    }
}
