package com.echinese.app.platform

import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** P2：视频位置轮询只在真正播放时运行，暂停 / 切后台 / 释放后停止。 */
class VideoTickerRulesTest {

    @Test
    fun `P2 位置轮询只在真正播放且播放器未释放时运行`() {
        assertTrue(positionTickerShouldRun(isPlaying = true, released = false))
        assertFalse(positionTickerShouldRun(isPlaying = false, released = false), "暂停 / 切后台后不应再每 200ms 轮询")
        assertFalse(positionTickerShouldRun(isPlaying = true, released = true))
        assertFalse(positionTickerShouldRun(isPlaying = false, released = true))
    }
}
