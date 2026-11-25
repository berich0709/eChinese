package com.echinese.core.data.settings

import com.echinese.core.model.Langs
import com.echinese.core.model.account.UserSettings
import com.echinese.core.model.config.AppConfig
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
    fun `配置里的新语言参与首次启动匹配`() {
        val uiLangs = listOf(Langs.ID, Langs.EN, Langs.ZH, "th")
        val settings = firstRunSettings("th", uiLangs = uiLangs)
        assertEquals("th", settings.uiLang)
        assertEquals("th", settings.explainLang)
        assertEquals("th", firstRunSettings("th-TH", uiLangs = uiLangs).uiLang)
    }

    @Test
    fun `uiLangs 不含系统语言时回退列表里的印尼语`() {
        val settings = firstRunSettings("zh", uiLangs = listOf(Langs.ID, Langs.EN))
        assertEquals(Langs.ID, settings.uiLang)
        assertEquals(Langs.ID, settings.explainLang)
    }

    @Test
    fun `uiLangs 不含印尼语时回退第一个`() {
        val settings = firstRunSettings("zh", uiLangs = listOf(Langs.EN, "th"))
        assertEquals(Langs.EN, settings.uiLang)
        assertEquals(Langs.EN, settings.explainLang)
    }

    @Test
    fun `uiLangs 为空时仍回退印尼语`() {
        val settings = firstRunSettings("en", uiLangs = emptyList())
        assertEquals(Langs.ID, settings.uiLang)
        assertEquals(Langs.ID, settings.explainLang)
    }

    @Test
    fun `首次启动的皮肤取服务端 defaultSkin`() {
        // 需求池 22：换地区默认皮肤只改服务端配置，客户端不发版。
        assertEquals("batik", firstRunSettings("id", defaultSkin = "batik").skinId)
        assertEquals("sky", firstRunSettings("zh", defaultSkin = "sky").skinId)
    }

    @Test
    fun `不传 defaultSkin 时用 AppConfig 的默认皮肤`() {
        assertEquals(AppConfig().defaultSkin, firstRunSettings("en").skinId)
    }

    @Test
    fun `defaultSkin 不做校验，未知皮肤原样保留`() {
        // 内置列表与 skinThemes 都没有的 id 交给 Skins.resolve 回退默认皮肤，这里不判断。
        assertEquals("server-only", firstRunSettings("id", defaultSkin = "server-only").skinId)
    }

    @Test
    fun `语言以外的默认值保持不变，皮肤以 defaultSkin 为准`() {
        val base = UserSettings(currentCourseId = "hsk1", skinId = "sky", dataSaver = true)
        val settings = firstRunSettings("zh", base, defaultSkin = "batik")
        assertEquals("hsk1", settings.currentCourseId)
        assertEquals(true, settings.dataSaver)
        // 首次启动的皮肤由服务端配置决定，base 里的旧默认皮肤不再保留。
        assertEquals("batik", settings.skinId)
    }
}
