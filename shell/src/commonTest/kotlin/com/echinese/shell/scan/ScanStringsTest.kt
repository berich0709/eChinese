package com.echinese.shell.scan

import com.echinese.core.designsystem.i18n.problems
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class ScanStringsTest {
    @Test
    fun `三种语言的文案键完整且都带 scan 前缀`() {
        assertEquals(emptyList(), ScanStrings.problems())
        assertTrue(ScanStrings.id.containsKey("scan.hint"))
        assertTrue(ScanStrings.en.containsKey("scan.invalid"))
        assertTrue(ScanStrings.zh.containsKey("scan.manual_title"))
        assertTrue(ScanStrings.id.containsKey("scan.unsupported"))
        assertTrue(ScanStrings.en.containsKey("scan.unsupported"))
        assertTrue(ScanStrings.zh.containsKey("scan.unsupported"))
    }
}
