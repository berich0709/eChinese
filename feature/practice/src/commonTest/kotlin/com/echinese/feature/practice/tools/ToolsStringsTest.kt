package com.echinese.feature.practice.tools

import com.echinese.core.designsystem.i18n.Strings
import com.echinese.core.designsystem.i18n.problems
import com.echinese.core.model.Langs
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class ToolsStringsTest {
    @Test
    fun 文案三语一致() {
        assertTrue(ToolsStrings.problems().isEmpty(), ToolsStrings.problems().toString())
    }

    @Test
    fun 工具分组与拼音表文案可查() {
        val id = Strings(Langs.ID, listOf(ToolsStrings))
        assertEquals("Alat", id["practice.tools.section"])
        assertEquals("Tabel pinyin", id["practice.tools.pinyin"])
        assertEquals("Nada 1", id.format("practice.tools.tone.label", 1))
        val zh = Strings(Langs.ZH, listOf(ToolsStrings))
        assertEquals("拼音表", zh["practice.tools.pinyin"])
        assertEquals("第 3 声", zh.format("practice.tools.tone.label", 3))
    }
}
