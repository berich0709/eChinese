package com.echinese.core.data.settings

import com.echinese.core.model.Langs
import com.echinese.core.model.account.UserSettings
import kotlin.test.Test
import kotlin.test.assertEquals

/** Q-09：系统语言 → 首次启动的界面语言 / 讲解语言（中文界面用印尼语讲解）。 */
class FirstRunSettingsTest {
    @Test
    fun `中文系统默认中文界面印尼语讲解`() {
        val settings = firstRunSettings("zh")
        assertEquals(Langs.ZH, settings.uiLang)
        assertEquals(Langs.ID, settings.explainLang)
    }

    @Test
    fun `英文系统界面与讲解都是英文`() {
        val settings = firstRunSettings("en")
        assertEquals(Langs.EN, settings.uiLang)
        assertEquals(Langs.EN, settings.explainLang)
    }

    @Test
    fun `印尼语新旧代码都用印尼语`() {
        for (tag in listOf("id", "in")) {
            val settings = firstRunSettings(tag)
            assertEquals(Langs.ID, settings.uiLang, tag)
            assertEquals(Langs.ID, settings.explainLang, tag)
        }
    }

    @Test
    fun `不支持的语言回退印尼语`() {
        for (tag in listOf("fr", "ja", "th", "")) {
            val settings = firstRunSettings(tag)
            assertEquals(Langs.ID, settings.uiLang, tag)
            assertEquals(Langs.ID, settings.explainLang, tag)
        }
    }

    @Test
    fun `带地区的标签按主标签判断`() {
        assertEquals(Langs.ZH, firstRunSettings("zh-CN").uiLang)
        assertEquals(Langs.ZH, firstRunSettings("zh-Hant").uiLang)
        assertEquals(Langs.EN, firstRunSettings("en-US").uiLang)
    }

    @Test
    fun `系统语言以外的默认值保持不变`() {
        val base = UserSettings(currentCourseId = "hsk1", skinId = "sky", dataSaver = true)
        val settings = firstRunSettings("zh", base)
        assertEquals("hsk1", settings.currentCourseId)
        assertEquals("sky", settings.skinId)
        assertEquals(true, settings.dataSaver)
    }
}
