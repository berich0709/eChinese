package com.echinese.engine.step.kit

import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.sp
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

/** 规范第 4 节拼音排版规则：全小写、字号 0.55em。 */
class PinyinTextRulesTest {
    @Test
    fun 拼音显示全小写_句首人名也小写() {
        assertEquals("wǒ jiào xiǎo míng", PinyinTextRules.display("  Wǒ Jiào Xiǎo Míng  "))
        assertEquals("běi", PinyinTextRules.display("Běi"))
        assertEquals("lǜ", PinyinTextRules.display("LǛ"))
    }

    @Test
    fun 空或空白拼音按没有拼音处理() {
        assertNull(PinyinTextRules.display(null))
        assertNull(PinyinTextRules.display("   "))
    }

    @Test
    fun 拼音字号是所在汉字字号的零点五五倍() {
        val style = PinyinTextRules.style(TextStyle(fontSize = 20.sp))
        assertEquals(11f, style.fontSize.value, 0.01f)
        assertEquals(13.2f, style.lineHeight.value, 0.01f)
    }

    @Test
    fun 汉字样式没写字号时沿用传入的拼音基础样式() {
        val base = TextStyle(fontSize = 12.sp, lineHeight = 15.sp)
        assertEquals(base, PinyinTextRules.style(TextStyle(), base))
    }
}
