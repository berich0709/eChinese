package com.echinese.core.designsystem.tokens

import androidx.compose.ui.graphics.Color
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * 规范第 5 节的状态语义与皮肤清单：绿 = 正确 / 完成，红 = 错误，琥珀金 = 部分得分 / 提示 / 计时警示；
 * 皮肤声明自己的 [SealStyle]，业务组件不写皮肤分支。
 */
class SkinSemanticsTest {

    @Test
    fun `每套皮肤 ok 是绿 bad 是红 gold 是琥珀`() {
        for (skin in Skins.all) {
            val colors = skin.colors
            assertTrue(hue(colors.ok) in GREEN_HUES, "${skin.skinId} ok 应为绿色，实际色相 ${hue(colors.ok)}")
            assertTrue(isRed(hue(colors.bad)), "${skin.skinId} bad 应为红色，实际色相 ${hue(colors.bad)}")
            assertTrue(hue(colors.gold) in AMBER_HUES, "${skin.skinId} gold 应为琥珀金，实际色相 ${hue(colors.gold)}")
        }
    }

    @Test
    fun `印章风格随皮肤声明`() {
        assertEquals(SealStyle.CarvedInk, Skins.paper.sealStyle)
        assertEquals(SealStyle.CarvedInk, Skins.byId("paper").sealStyle)
        val others = Skins.all.filter { it.skinId != "paper" }.map { it.sealStyle }.distinct()
        assertEquals(listOf(SealStyle.JadeGold), others)
    }

    @Test
    fun `皮肤主色与考场深色按规范`() {
        assertEquals(Color(0xFF2E5382), Skins.porcelain.colors.brand)
        assertEquals(Color(0xFF1F3B5F), Skins.porcelain.colors.brandDark)
        assertEquals(Color(0xFFEEF3F9), Skins.porcelain.colors.brandSoft)
        assertEquals(Color(0xFFF9F8F5), Skins.porcelain.colors.bg)
        assertEquals(Color(0xFFD9922B), Skins.porcelain.colors.gold)
        assertEquals(Color(0xFF1B2A41), Skins.porcelain.colors.exam)

        assertEquals(Color(0xFF2C6975), Skins.celadon.colors.brand)
        assertEquals(Color(0xFF1E4D57), Skins.celadon.colors.brandDark)
        assertEquals(Color(0xFFF9FAF8), Skins.celadon.colors.bg)
        assertEquals(Color(0xFF1A333B), Skins.celadon.colors.exam)

        assertEquals(Color(0xFF52589C), Skins.indigo.colors.brand)
        assertEquals(Color(0xFF3B407A), Skins.indigo.colors.brandDark)
        assertEquals(Color(0xFFFAF9F7), Skins.indigo.colors.bg)
        assertEquals(Color(0xFF24284A), Skins.indigo.colors.exam)

        assertEquals(Color(0xFF1E2F42), Skins.paper.colors.exam)

        assertEquals(Color(0xFFFF5733), Skins.coral.colors.brand)
        assertEquals(Color(0xFFD43818), Skins.coral.colors.brandDark)
        assertEquals(Color(0xFFFFFBF8), Skins.coral.colors.bg)
        assertEquals(Color(0xFF1E293B), Skins.coral.colors.exam)

        assertEquals(Color(0xFF0F172A), Skins.dark.colors.bg)
        assertEquals(Color(0xFF5C8BC2), Skins.dark.colors.brand)
        assertEquals(Color(0xFF0B1120), Skins.dark.colors.exam)
    }

    /** HSV 色相（0–360）：绿约 90–170、红约 345–15、琥珀金约 30–50。 */
    private fun hue(color: Color): Float {
        val r = color.red
        val g = color.green
        val b = color.blue
        val max = maxOf(r, g, b)
        val min = minOf(r, g, b)
        val delta = max - min
        if (delta == 0f) return 0f
        val h = when (max) {
            r -> ((g - b) / delta).let { if (it < 0f) it + 6f else it }
            g -> (b - r) / delta + 2f
            else -> (r - g) / delta + 4f
        }
        return h * 60f
    }

    private fun isRed(hue: Float): Boolean = hue >= 345f || hue <= 15f

    private companion object {
        val GREEN_HUES = 90f..170f
        val AMBER_HUES = 30f..50f
    }
}
