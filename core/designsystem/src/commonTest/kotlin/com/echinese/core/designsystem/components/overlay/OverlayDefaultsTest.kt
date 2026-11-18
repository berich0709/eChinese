package com.echinese.core.designsystem.components.overlay

import androidx.compose.ui.unit.dp
import com.echinese.core.designsystem.tokens.Skins
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class OverlayDefaultsTest {
    @Test
    fun Toast停留时间与原型一致() {
        assertEquals(1_800L, OverlayDefaults.ToastDurationMillis)
    }

    @Test
    fun 面板最大高度是屏幕的百分之八十八() {
        assertEquals(844f * 0.88f, sheetMaxHeight(844.dp).value, 0.001f)
        assertEquals(0f, sheetMaxHeight(0.dp).value, 0.001f)
    }

    @Test
    fun 面板顶部圆角来自token() {
        assertEquals(26.dp, Skins.default.radii.sheet)
        assertEquals(26.dp, Skins.byId("batik").radii.sheet)
    }

    @Test
    fun 把手比屏幕窄且Toast浮在Tab栏上方() {
        assertTrue(OverlayDefaults.HandleWidth < 390.dp)
        assertTrue(OverlayDefaults.HandleHeight < OverlayDefaults.HandleWidth)
        assertTrue(OverlayDefaults.ToastBottomOffset > 0.dp)
    }
}
