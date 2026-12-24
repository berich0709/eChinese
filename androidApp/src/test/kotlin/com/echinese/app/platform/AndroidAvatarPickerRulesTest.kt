package com.echinese.app.platform

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** AndroidAvatarPicker 纯算法规则单测：二次采样倍率与等比缩放上限 ≤ 512px。 */
class AndroidAvatarPickerRulesTest {
    @Test
    fun 超大图按2的幂降采样避免OOM() {
        assertEquals(1, computeAvatarSampleSize(400, 400, 512))
        assertEquals(1, computeAvatarSampleSize(800, 600, 512))
        assertEquals(2, computeAvatarSampleSize(1200, 1200, 512))
        assertEquals(4, computeAvatarSampleSize(4096, 3072, 512))
        assertEquals(1, computeAvatarSampleSize(0, 100, 512))
    }

    @Test
    fun 等比缩放保持宽高比且最大边不超过512() {
        assertEquals(300 to 200, computeScaledSize(300, 200, 512))
        assertEquals(512 to 512, computeScaledSize(1024, 1024, 512))
        assertEquals(512 to 256, computeScaledSize(2000, 1000, 512))
        assertEquals(256 to 512, computeScaledSize(1000, 2000, 512))
        val (w, h) = computeScaledSize(4000, 10, 512)
        assertEquals(512, w)
        assertTrue(h >= 1)
    }
}
