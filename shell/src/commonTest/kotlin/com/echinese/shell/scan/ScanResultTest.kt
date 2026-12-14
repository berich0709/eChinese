package com.echinese.shell.scan

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs

/** P0-3：扫码返回值要分清「用户取消」「平台暂不支持」「有效内容」，暂不支持标记不能是链接。 */
class ScanResultTest {

    @Test
    fun `P0-3 扫码结果区分取消暂不支持与有效内容`() {
        assertIs<ScanResult.Cancelled>(scanResultOf(null))
        assertIs<ScanResult.Unsupported>(scanResultOf(SCANNER_UNSUPPORTED))
        assertEquals(ScanResult.Code("https://echinese.app/course/hsk2"), scanResultOf("https://echinese.app/course/hsk2"))
    }

    @Test
    fun `P0-3 暂不支持标记不是任何链接`() {
        assertFalse(SCANNER_UNSUPPORTED.startsWith("http", ignoreCase = true))
        assertFalse(SCANNER_UNSUPPORTED.contains("echinese.app"))
        assertFalse(SCANNER_UNSUPPORTED.contains("://"))
    }
}
