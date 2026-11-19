package com.echinese.app.platform

import com.echinese.core.platform.api.DeviceTier
import kotlin.test.Test
import kotlin.test.assertEquals

/** P-12：内存 → 设备档位映射（Low ≤ 3GB、Mid ≤ 6GB、其余 High）。 */
class DeviceTierTest {
    @Test
    fun `3GB 及以下为低端`() {
        assertEquals(DeviceTier.Low, deviceTierFor(0, isLowRamDevice = false))
        assertEquals(DeviceTier.Low, deviceTierFor(2 * 1024, isLowRamDevice = false))
        assertEquals(DeviceTier.Low, deviceTierFor(3 * 1024, isLowRamDevice = false))
    }

    @Test
    fun `3GB 到 6GB 为中端`() {
        assertEquals(DeviceTier.Mid, deviceTierFor(3 * 1024 + 1, isLowRamDevice = false))
        assertEquals(DeviceTier.Mid, deviceTierFor(4 * 1024, isLowRamDevice = false))
        assertEquals(DeviceTier.Mid, deviceTierFor(6 * 1024, isLowRamDevice = false))
    }

    @Test
    fun `超过 6GB 为高端`() {
        assertEquals(DeviceTier.High, deviceTierFor(6 * 1024 + 1, isLowRamDevice = false))
        assertEquals(DeviceTier.High, deviceTierFor(8 * 1024, isLowRamDevice = false))
    }

    @Test
    fun `系统标记低端机时一律为低端`() {
        assertEquals(DeviceTier.Low, deviceTierFor(12 * 1024, isLowRamDevice = true))
    }

    @Test
    fun `totalMem 字节按 MB 向下取整`() {
        assertEquals(4096, ramMbFromBytes(4L * 1024 * 1024 * 1024))
        assertEquals(3071, ramMbFromBytes(3071L * 1024 * 1024 + 1023))
        assertEquals(0, ramMbFromBytes(0))
        assertEquals(0, ramMbFromBytes(-1))
    }
}
