package com.echinese.core.designsystem.icons

import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.VectorPath
import androidx.compose.ui.unit.dp
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

class IconSetTest {
    private val prototypeIcons = setOf(
        "Check", "Lock", "Chest", "Trophy", "Book", "Mic", "X", "ChevD", "ChevR", "ChevL",
        "Learn", "Practice", "Exam", "Class", "Me", "Qr", "Download", "Globe", "Palette",
        "Bell", "Logout", "Key", "Clock", "Grid", "Mail", "Building", "Target", "Cards",
        "Headph", "Pen", "Tone", "Flag", "Wifi", "Pause", "Sync", "Speaker", "Star",
        "Flame", "Bolt", "Spark", "Wa", "ToneGrid", "Search", "Compass", "Gear",
    )

    /** 原型之外、按需求池 18 新增的渠道品牌图标（Z-14）。 */
    private val brandIcons = setOf("Line")

    /** MD-2 视频控制条新增的播放 / 全屏图标；原型是外链播放器，没有自己的控制条。 */
    private val videoIcons = setOf("Play", "Fullscreen", "FullscreenExit")

    @Test
    fun 原型symbol与渠道品牌图标都有对应图标() {
        val names = EIcons.All.map { it.name }
        assertEquals(prototypeIcons + brandIcons + videoIcons, names.toSet())
        assertEquals(names.size, names.toSet().size)
    }

    @Test
    fun LINE图标是气泡描边加实心字样() {
        val paths = EIcons.Line.root.filterIsInstance<VectorPath>()
        assertEquals(1, paths.count { it.stroke != null }, "LINE 应有一个描边气泡")
        assertEquals(4, paths.count { it.fill != null }, "LINE 字样应由 L / I / N / E 四个实心路径组成")
    }

    @Test
    fun 线性图标统一24x24描边2() {
        EIcons.All.filterNot { it.name == "ToneGrid" }.forEach { icon ->
            assertEquals(24f, icon.viewportWidth, icon.name)
            assertEquals(24f, icon.viewportHeight, icon.name)
            assertEquals(24.dp, icon.defaultWidth, icon.name)
            assertEquals(24.dp, icon.defaultHeight, icon.name)
            val paths = icon.root.filterIsInstance<VectorPath>()
            assertTrue(paths.isNotEmpty(), "${icon.name} 没有路径")
            paths.forEach { path ->
                assertTrue(path.pathData.isNotEmpty(), "${icon.name} 有空路径")
                assertNotNull(path.fill ?: path.stroke, "${icon.name} 的路径没有填充也没有描边")
                if (path.stroke != null) {
                    assertEquals(2f, path.strokeLineWidth, icon.name)
                    assertEquals(StrokeCap.Round, path.strokeLineCap, icon.name)
                    assertEquals(StrokeJoin.Round, path.strokeLineJoin, icon.name)
                }
            }
        }
    }

    @Test
    fun 实心图标保留填充而声音图标同时保留填充和声波描边() {
        listOf(EIcons.Star, EIcons.Flame, EIcons.Bolt, EIcons.Spark).forEach { icon ->
            val paths = icon.root.filterIsInstance<VectorPath>()
            assertTrue(paths.any { it.fill != null }, "${icon.name} 应保留填充")
        }
        val speaker = EIcons.Speaker.root.filterIsInstance<VectorPath>()
        assertTrue(speaker.any { it.fill != null }, "Speaker 的喇叭本体应填充")
        assertTrue(speaker.any { it.stroke != null && it.strokeLineWidth == 2f }, "Speaker 的声波应描边")
    }

    @Test
    fun 插画放在Illustrations并使用100画布() {
        assertEquals(listOf("Rice", "Noodle", "Tea", "Coffee"), Illustrations.All.map { it.name })
        Illustrations.All.forEach { icon ->
            assertEquals(100f, icon.viewportWidth, icon.name)
            assertEquals(100f, icon.viewportHeight, icon.name)
            assertEquals(100.dp, icon.defaultWidth, icon.name)
            val paths = icon.root.filterIsInstance<VectorPath>()
            assertTrue(paths.count { it.fill != null } >= 2, "${icon.name} 应保留画稿配色")
        }
    }

    @Test
    fun 声调网格保持原型64x40画布() {
        val toneGrid = EIcons.ToneGrid
        assertEquals(64f, toneGrid.viewportWidth)
        assertEquals(40f, toneGrid.viewportHeight)
        assertEquals(64.dp, toneGrid.defaultWidth)
        assertEquals(40.dp, toneGrid.defaultHeight)
        assertEquals(5, toneGrid.root.filterIsInstance<VectorPath>().size)
    }
}
