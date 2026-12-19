package com.echinese.core.designsystem.motion

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class MotionTest {

    @Test
    fun `Full 档位使用原型中的完整动画规格`() {
        val spec = MotionSpec.Full

        assertEquals(MotionLevel.Full, spec.level)
        assertEquals(80, spec.press.durationMillis)
        assertEquals(2f, spec.press.depth.value)
        assertTrue(spec.press.animated)

        assertEquals(500, spec.pop.durationMillis)
        assertEquals(150, spec.pop.staggerMillis)
        assertEquals(0f, spec.pop.startScale)
        assertEquals(1.2f, spec.pop.overshootScale)
        assertEquals(-30f, spec.pop.startRotationDegrees)
        assertEquals(0.7f, spec.pop.overshootAt)
        assertTrue(spec.pop.animated)

        assertEquals(300, spec.shake?.durationMillis)
        assertEquals(5f, spec.shake?.amplitude?.value)

        assertEquals(1800, spec.pulse?.durationMillis)
        assertEquals(0.9f, spec.pulse?.startScale)
        assertEquals(1.25f, spec.pulse?.endScale)
        assertEquals(0.6f, spec.pulse?.startAlpha)
        assertEquals(0f, spec.pulse?.endAlpha)

        assertEquals(220, spec.slideUp.durationMillis)
        assertEquals(1.05f, spec.slideUp.fromHeightFraction)
        assertTrue(spec.slideUp.animated)
        assertTrue(spec.hasContinuousMotion)
    }

    @Test
    fun `Reduced 档位保留短促反馈并关闭循环呼吸和错峰`() {
        val full = MotionSpec.Full
        val reduced = MotionSpec.Reduced

        assertEquals(MotionLevel.Reduced, reduced.level)
        assertTrue(reduced.press.animated)
        assertTrue(reduced.press.durationMillis in 1 until full.press.durationMillis)
        assertTrue(reduced.pop.animated)
        assertTrue(reduced.pop.durationMillis in 1 until full.pop.durationMillis)
        assertEquals(0, reduced.pop.staggerMillis)
        assertEquals(0f, reduced.pop.startRotationDegrees)
        assertTrue(reduced.pop.startScale > 0f)
        assertEquals(1f, reduced.pop.overshootScale)

        assertNotNull(reduced.shake)
        assertTrue(reduced.shake.durationMillis in 1 until full.shake!!.durationMillis)
        assertTrue(reduced.shake.amplitude < full.shake.amplitude)

        assertNull(reduced.pulse)
        assertFalse(reduced.hasContinuousMotion)

        assertTrue(reduced.slideUp.animated)
        assertTrue(reduced.slideUp.durationMillis in 1 until full.slideUp.durationMillis)
    }

    @Test
    fun `Off 档位不播放抖动和呼吸且 pop 直接显示终态`() {
        val off = MotionSpec.Off

        assertEquals(MotionLevel.Off, off.level)
        assertNull(off.shake)
        assertNull(off.pulse)
        assertFalse(off.hasContinuousMotion)

        assertFalse(off.pop.animated)
        assertEquals(0, off.pop.durationMillis)
        assertEquals(0, off.pop.staggerMillis)
        assertEquals(1f, off.pop.startScale)
        assertEquals(1f, off.pop.overshootScale)
        assertEquals(0f, off.pop.startRotationDegrees)

        assertFalse(off.press.animated)
        assertEquals(0, off.press.durationMillis)

        assertFalse(off.slideUp.animated)
        assertEquals(0, off.slideUp.durationMillis)
        assertEquals(0f, off.slideUp.fromHeightFraction)
    }

    @Test
    fun `低端机始终关闭动效`() {
        assertEquals(MotionLevel.Off, motionLevelFor(MotionDeviceTier.Low))
        assertEquals(MotionLevel.Off, motionLevelFor(MotionDeviceTier.Low, dataSaver = true))
    }

    @Test
    fun `省流量设置关闭动效`() {
        MotionDeviceTier.entries.forEach { tier ->
            assertEquals(MotionLevel.Off, motionLevelFor(tier, dataSaver = true))
        }
    }

    @Test
    fun `中端机降为 Reduced 高端机保持 Full`() {
        assertEquals(MotionLevel.Reduced, motionLevelFor(MotionDeviceTier.Mid))
        assertEquals(MotionLevel.Full, motionLevelFor(MotionDeviceTier.High))
    }

    @Test
    fun `三个档位的规格时长都非负且与档位一致`() {
        MotionLevel.entries.forEach { level ->
            val spec = motionSpec(level)
            assertEquals(level, spec.level)
            assertTrue(spec.press.durationMillis >= 0)
            assertTrue(spec.pop.durationMillis >= 0)
            assertTrue(spec.pop.staggerMillis >= 0)
            assertTrue(spec.slideUp.durationMillis >= 0)
            spec.shake?.let { assertTrue(it.durationMillis > 0) }
            spec.pulse?.let { assertTrue(it.durationMillis > 0) }
        }
    }

    @Test
    fun `落章动效三档：非 Off 播放一次 200ms，Off 直接终态`() {
        assertEquals(200, MotionSpec.Full.seal.durationMillis)
        assertTrue(MotionSpec.Full.seal.animated)
        assertTrue(MotionSpec.Full.seal.startScale < 1f)

        assertEquals(200, MotionSpec.Reduced.seal.durationMillis)
        assertTrue(MotionSpec.Reduced.seal.animated)
        assertTrue(MotionSpec.Reduced.seal.startScale < 1f)

        assertEquals(0, MotionSpec.Off.seal.durationMillis)
        assertEquals(1f, MotionSpec.Off.seal.startScale)
        assertFalse(MotionSpec.Off.seal.animated)
    }
}
