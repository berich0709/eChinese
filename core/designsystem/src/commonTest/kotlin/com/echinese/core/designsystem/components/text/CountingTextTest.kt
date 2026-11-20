package com.echinese.core.designsystem.components.text

import com.echinese.core.designsystem.motion.MotionSpec
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** M-25：CountingText 的中间值插值与千分位格式化（滚动时长只来自 MotionSpec.count）。 */
class CountingTextTest {

    @Test
    fun 中间值按进度线性插值() {
        assertEquals(0, countValueAt(from = 0, to = 100, fraction = 0f))
        assertEquals(50, countValueAt(from = 0, to = 100, fraction = 0.5f))
        assertEquals(100, countValueAt(from = 0, to = 100, fraction = 1f))
        assertEquals(15, countValueAt(from = 10, to = 20, fraction = 0.5f))
        // 数字减少时同样按进度插值（旧值 → 新值）。
        assertEquals(50, countValueAt(from = 100, to = 0, fraction = 0.5f))
    }

    @Test
    fun 插值四舍五入到整数() {
        assertEquals(5, countValueAt(from = 0, to = 9, fraction = 0.5f))
        assertEquals(2, countValueAt(from = 0, to = 3, fraction = 0.5f))
        // Kotlin 的 roundToInt 在 .5 时向正无穷取整：-1.5 → -1。
        assertEquals(-1, countValueAt(from = 0, to = -3, fraction = 0.5f))
    }

    @Test
    fun 进度越界夹到两端且NaN回到起点() {
        assertEquals(0, countValueAt(from = 0, to = 100, fraction = -1f))
        assertEquals(100, countValueAt(from = 0, to = 100, fraction = 2f))
        assertEquals(0, countValueAt(from = 0, to = 100, fraction = Float.NaN))
    }

    @Test
    fun 千分位格式化() {
        assertEquals("0", formatThousands(0))
        assertEquals("45", formatThousands(45))
        assertEquals("999", formatThousands(999))
        assertEquals("1,000", formatThousands(1_000))
        assertEquals("1,234,567", formatThousands(1_234_567))
        assertEquals("-1,234", formatThousands(-1_234))
        assertEquals("-2,147,483,648", formatThousands(Int.MIN_VALUE))
    }

    @Test
    fun 千分位分隔符可以替换或关闭() {
        assertEquals("1.234.567", formatThousands(1_234_567, separator = "."))
        assertEquals("1234567", formatThousands(1_234_567, separator = ""))
        assertEquals("1 234", formatThousands(1_234, separator = " "))
    }

    @Test
    fun 滚动时长只来自动效规格且Off直接到终态() {
        assertEquals(400, MotionSpec.Full.count.durationMillis)
        assertTrue(countAnimated(MotionSpec.Full))
        assertTrue(countAnimated(MotionSpec.Reduced))
        assertEquals(0, MotionSpec.Off.count.durationMillis)
        assertFalse(countAnimated(MotionSpec.Off))
    }

    @Test
    fun 自定义格式化函数收到中间值() {
        val percent: (Int) -> String = { "$it%" }
        assertEquals("46%", percent(countValueAt(from = 0, to = 92, fraction = 0.5f)))
    }
}
