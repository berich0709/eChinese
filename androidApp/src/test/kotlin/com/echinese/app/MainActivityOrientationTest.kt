package com.echinese.app

import android.content.pm.ActivityInfo
import kotlin.test.Test
import kotlin.test.assertEquals

/**
 * 12-18 真机回归：退出视频全屏后手机停在横屏。
 * 手机（最短边 < 600dp）平时与退出全屏都锁竖屏；平板（≥ 600dp）保持系统方向。
 */
class MainActivityOrientationTest {

    @Test
    fun `手机最短边小于六百dp锁竖屏`() {
        for (width in listOf(0, 320, 360, 411, 480, 599)) {
            assertEquals(
                ActivityInfo.SCREEN_ORIENTATION_PORTRAIT,
                defaultOrientation(width),
                "smallestScreenWidthDp=$width 按手机处理",
            )
        }
    }

    @Test
    fun `平板最短边不小于六百dp保持系统方向`() {
        for (width in listOf(600, 601, 768, 800, 1280)) {
            assertEquals(
                ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED,
                defaultOrientation(width),
                "smallestScreenWidthDp=$width 按平板处理",
            )
        }
    }
}
