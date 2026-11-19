package com.echinese.core.designsystem.components

import androidx.compose.ui.unit.dp
import com.echinese.core.designsystem.motion.MotionLevel
import com.echinese.core.designsystem.motion.MotionSpec
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** M-23：按压 / 选中在三个动效档位下的目标值。数值全部来自 [MotionSpec]，组件不另写时长。 */
class FeedbackMotionTest {

    @Test
    fun `按压在三个档位下都有下沉目标`() {
        assertEquals(2.dp, pressDepth(MotionSpec.Full, 1f))
        assertEquals(2.dp, pressDepth(MotionSpec.Reduced, 1f))
        assertEquals(2.dp, pressDepth(MotionSpec.Off, 1f))
        MotionLevel.entries.forEach { level ->
            val spec = MotionSpec.of(level)
            assertEquals(spec.press.depth, pressDepth(spec, 1f), "$level 按下时的下沉")
            assertEquals(0.dp, pressDepth(spec, 0f), "$level 松手后的位置")
        }
    }

    @Test
    fun `缩放在 Full 档位为 pressScale 其余档位为 1`() {
        assertEquals(0.97f, pressScale(MotionSpec.Full, 1f))
        assertEquals(1f, pressScale(MotionSpec.Reduced, 1f))
        assertEquals(1f, pressScale(MotionSpec.Off, 1f))
        MotionLevel.entries.forEach { level ->
            val spec = MotionSpec.of(level)
            assertEquals(spec.pressScale, pressScale(spec, 1f), "$level 按下时的缩放")
            assertEquals(1f, pressScale(spec, 0f), "$level 松手后的缩放")
        }
    }

    @Test
    fun `按下即时松手按时长回弹`() {
        MotionLevel.entries.forEach { level ->
            // 按下都即时到位，不播放过渡。
            assertEquals(0, pressMillis(MotionSpec.of(level), pressed = true), "$level 按下")
        }
        assertEquals(80, pressMillis(MotionSpec.Full, pressed = false))
        assertEquals(40, pressMillis(MotionSpec.Reduced, pressed = false))
        // Off 档位不播放过渡：松手直接回位。
        assertEquals(0, pressMillis(MotionSpec.Off, pressed = false))
    }

    @Test
    fun `按压进度越界收敛到两端`() {
        val spec = MotionSpec.Full
        assertEquals(spec.press.depth, pressDepth(spec, 2f))
        assertEquals(0.dp, pressDepth(spec, -1f))
        assertEquals(spec.pressScale, pressScale(spec, 2f))
        assertEquals(1f, pressScale(spec, -1f))
    }

    @Test
    fun `选中在三个档位下的颜色时长与轻弹目标`() {
        assertEquals(120, MotionSpec.Full.select.colorMillis)
        assertEquals(80, MotionSpec.Reduced.select.colorMillis)
        assertEquals(0, MotionSpec.Off.select.colorMillis)
        MotionLevel.entries.forEach { level ->
            val select = MotionSpec.of(level).select
            assertEquals(1f, selectPopScale(0f, select), "$level 轻弹起点")
            assertEquals(select.popScale, selectPopScale(0.5f, select), "$level 轻弹峰值")
            assertEquals(1f, selectPopScale(1f, select), "$level 轻弹终点")
        }
    }

    @Test
    fun `选中轻弹曲线对称且非法进度回到 1`() {
        val select = MotionSpec.Full.select
        assertTrue(selectPopScale(0.25f, select) > 1f)
        assertEquals(selectPopScale(0.3f, select), selectPopScale(0.7f, select), 0.0001f)
        assertEquals(1f, selectPopScale(Float.NaN, select))
    }
}
