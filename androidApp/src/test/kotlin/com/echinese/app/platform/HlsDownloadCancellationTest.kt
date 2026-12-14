package com.echinese.app.platform

import java.io.IOException
import kotlinx.coroutines.CancellationException
import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** P2：HLS 下载里协程取消必须重新抛出，不能当成普通下载失败吞掉。 */
class HlsDownloadCancellationTest {

    @Test
    fun `P2 下载协程取消重新抛出而普通失败按未下载处理`() {
        assertTrue(isDownloadCancellation(CancellationException("left page")))
        assertFalse(isDownloadCancellation(IOException("offline")))
    }
}
