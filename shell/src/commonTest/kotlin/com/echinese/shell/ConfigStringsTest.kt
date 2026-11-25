package com.echinese.shell

import com.echinese.core.data.mock.v2.MOCK_THAI_LANG
import com.echinese.core.data.mock.v2.MockConfigApi
import com.echinese.core.designsystem.i18n.Strings
import com.echinese.feature.profile.ProfileStrings
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

/**
 * Y-01：服务端覆盖表叠在内置三语之上——有覆盖的键取服务端语言，没有的键回退印尼语，
 * 内置没有的语言（th）也能靠一张表工作。
 */
class ConfigStringsTest {

    @Test
    fun `泰语覆盖表生效且缺键回退印尼语`() = runTest {
        val bundle = assertNotNull(MockConfigApi().uiStrings(MOCK_THAI_LANG), "Mock 应下发泰语表")
        val strings = Strings(MOCK_THAI_LANG, Plugins.strings, bundle.entries)

        // 覆盖表里有：取泰语。
        assertEquals("เรียน", strings["learn.tab"])
        assertEquals("ภาษา", strings["profile.lang.title"])
        // 覆盖表里没有：按回退链落到印尼语。
        assertEquals("Tamu", strings["profile.guest"])
        assertEquals("Kosakata saya", strings["profile.row.words"])
        // 完全没有的键：原样返回键名，不崩溃。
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
        assertEquals("Belajar", strings["learn.tab"])
        assertEquals("Bahasa", strings["profile.lang.title"])
    }
}
