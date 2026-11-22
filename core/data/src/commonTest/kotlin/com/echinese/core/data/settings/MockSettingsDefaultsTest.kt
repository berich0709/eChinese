package com.echinese.core.data.settings

import com.echinese.core.data.mock.demoRepositories
import com.echinese.core.data.mock.mockRepositories
import com.echinese.core.model.Langs
import com.echinese.core.platform.fake.FakeClock
import kotlin.test.Test
import kotlin.test.assertEquals

/** Q-09：没有数据库（Mock / 演示）时，首次设置同样跟随系统语言。 */
class MockSettingsDefaultsTest {
    @Test
    fun `Mock 仓库首次设置跟随系统语言`() {
        val settings = mockRepositories(FakeClock(), languageTag = "zh").settings.settings.value
        assertEquals(Langs.ZH, settings.uiLang)
        assertEquals(Langs.ID, settings.explainLang)
        assertEquals("hsk2", settings.currentCourseId)
    }

    @Test
    fun `演示仓库首次设置跟随系统语言`() {
        val settings = demoRepositories(FakeClock(), languageTag = "en").settings.settings.value
        assertEquals(Langs.EN, settings.uiLang)
        assertEquals(Langs.EN, settings.explainLang)
        assertEquals("hsk1", settings.currentCourseId)
    }

    @Test
    fun `Mock 仓库默认仍是印尼语`() {
        val settings = mockRepositories(FakeClock()).settings.settings.value
        assertEquals(Langs.ID, settings.uiLang)
        assertEquals(Langs.ID, settings.explainLang)
    }
}
