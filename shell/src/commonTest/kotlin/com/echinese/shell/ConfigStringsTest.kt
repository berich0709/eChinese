package com.echinese.shell

import com.echinese.core.data.mock.MOCK_THAI_LANG
import com.echinese.core.data.mock.MockConfigApi
import com.echinese.core.designsystem.i18n.Strings
import com.echinese.feature.profile.ProfileStrings
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

class ConfigStringsTest {

    @Test
    fun `泰语覆盖表生效且缺键回退印尼语`() = runTest {
        val bundle = assertNotNull(MockConfigApi().uiStrings(MOCK_THAI_LANG), "Mock 应下发泰语表")
        val strings = Strings(MOCK_THAI_LANG, Plugins.strings, bundle.entries)

        assertEquals("เรียน", strings["learn.tab"])
        assertEquals("ภาษา", strings["profile.lang.title"])
        assertEquals("Tamu", strings["profile.guest"])
        assertEquals("Kosakata saya", strings["profile.row.words"])
        assertEquals("profile.unknown.key", strings["profile.unknown.key"])
    }

    @Test
    fun `StringTable 对内置没有的语言返回空表`() {
        for (table in Plugins.strings) {
            assertTrue(table.forLang(MOCK_THAI_LANG).isEmpty(), "${table.prefix} 不应内置泰语")
        }
        assertTrue(ProfileStrings.forLang(MOCK_THAI_LANG).isEmpty())
        assertTrue(ProfileStrings.forLang("id").isNotEmpty())
    }

    @Test
    fun `内置三语没有被覆盖表影响`() {
        val strings = Strings("id", Plugins.strings)
        assertEquals("Beranda", strings["learn.tab"])
        assertEquals("Bahasa", strings["profile.lang.title"])
    }
}
