package com.echinese.core.designsystem.components.hanzi

import com.echinese.core.model.syllabus.StrokeShape
import kotlin.math.abs
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * Z-09 笔顺绘制：SVG path 优先、缺失 / 解析失败退回 median 折线、单点画成圆点、空笔画不崩溃。
 * 这些坐标就是题目数据里的 0–100 田字格坐标。
 */
class StrokeOrderDrawingTest {
    @Test
    fun svg_path优先于median折线() {
        val stroke = StrokeShape(
            name = "竖",
            path = "M10 20V90",
            median = listOf(listOf(0f, 0f), listOf(100f, 100f)),
        )

        val render = stroke.toRenderPath()

        assertNull(render.dot)
        val bounds = render.path.getBounds()
        assertNear(10f, bounds.left)
        assertNear(20f, bounds.top)
        assertNear(90f, bounds.bottom)
    }

    @Test
    fun path缺失时用median折线() {
        val stroke = StrokeShape(
            name = "横",
            path = null,
            median = listOf(listOf(20f, 40f), listOf(50f, 40f), listOf(80f, 40f)),
        )

        val render = stroke.toRenderPath()

        assertNull(render.dot)
        val bounds = render.path.getBounds()
        assertNear(20f, bounds.left)
        assertNear(80f, bounds.right)
        assertNear(40f, bounds.top)
    }

    @Test
    fun 解析失败的path退回median折线() {
        val stroke = StrokeShape(
            name = "横",
            path = "M",
            median = listOf(listOf(20f, 42f), listOf(80f, 42f)),
        )

        val bounds = stroke.toRenderPath().path.getBounds()

        assertNear(20f, bounds.left)
        assertNear(80f, bounds.right)
        assertNear(42f, bounds.top)
    }

    @Test
    fun 只有一个中线点时画圆点() {
        val stroke = StrokeShape(name = "点", path = null, median = listOf(listOf(50f, 30f)))

        val dot = assertNotNull(stroke.toRenderPath().dot)

        assertNear(50f, dot.x)
        assertNear(30f, dot.y)
    }

    @Test
    fun 没有path也没有median时是空笔画() {
        val render = StrokeShape().toRenderPath()

        assertNull(render.dot)
        assertTrue(render.path.isEmpty)
    }

    @Test
    fun 中线点缺坐标的坏数据被跳过() {
        val stroke = StrokeShape(
            name = "横",
            path = null,
            median = listOf(listOf(40f, 50f), listOf(30f), listOf(40f, 70f), emptyList()),
        )

        val bounds = stroke.toRenderPath().path.getBounds()

        assertNear(40f, bounds.left)
        assertNear(50f, bounds.top)
        assertEquals(0f, bounds.width)
    }

    private fun assertNear(expected: Float, actual: Float) {
        assertTrue(abs(expected - actual) < 0.01f, "期望 $expected，实际 $actual")
    }
}
