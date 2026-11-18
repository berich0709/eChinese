package com.echinese.shell.nav

import com.echinese.core.designsystem.i18n.problems
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class NavStringsTest {
    @Test
    fun `三种语言的文案键完整且都带 nav 前缀`() {
        assertEquals(emptyList(), NavStrings.problems())
        assertTrue(NavStrings.id.containsKey("nav.unsupported.title"))
        assertTrue(NavStrings.en.containsKey("nav.unsupported.body"))
        assertTrue(NavStrings.zh.containsKey("nav.unsupported.title"))
    }
}
