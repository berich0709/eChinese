package com.echinese.app.platform

import com.echinese.core.model.Langs
import kotlin.test.Test
import kotlin.test.assertEquals

/** Q-09：系统语言 → 设备上报的语言主标签（zh / id / en，其余用印尼语）。 */
class DeviceLanguageTagTest {
    @Test
    fun `中文与英文跟随系统`() {
        assertEquals(Langs.ZH, languageTagFor("zh"))
        assertEquals(Langs.EN, languageTagFor("en"))
    }

    @Test
    fun `印尼语新旧代码都映射到 id`() {
        assertEquals(Langs.ID, languageTagFor("id"))
        assertEquals(Langs.ID, languageTagFor("in"))
    }

    @Test
    fun `不支持的语言用印尼语`() {
        assertEquals(Langs.ID, languageTagFor("fr"))
        assertEquals(Langs.ID, languageTagFor("ja"))
        assertEquals(Langs.ID, languageTagFor(""))
        assertEquals(Langs.ID, languageTagFor(null))
    }

    @Test
    fun `大小写与空白不影响判断`() {
        assertEquals(Langs.ZH, languageTagFor(" ZH "))
        assertEquals(Langs.EN, languageTagFor("En"))
    }
}
