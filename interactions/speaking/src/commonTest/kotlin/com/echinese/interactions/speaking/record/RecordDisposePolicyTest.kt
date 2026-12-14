package com.echinese.interactions.speaking.record

import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** P2：离开组合时还在录音才需要主动 stop（没在录就不打扰录音器）。 */
class RecordDisposePolicyTest {

    @Test
    fun `P2 离开组合时只有录音中才停止录音`() {
        assertTrue(shouldStopRecordingOnDispose(recording = true))
        assertFalse(shouldStopRecordingOnDispose(recording = false))
    }
}
