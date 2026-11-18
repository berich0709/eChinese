package com.echinese.core.designsystem.components.button

import com.echinese.core.designsystem.tokens.Skins
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class ButtonStylesTest {
    private val skins = Skins.all

    @Test
    fun 线框按钮白底灰边黑字() {
        skins.forEach { skin ->
            assertEquals(
                LineButtonStyle(face = skin.colors.card, edge = skin.colors.line, content = skin.colors.ink),
                lineButtonStyle(skin.colors),
            )
        }
    }

    @Test
    fun 考试按钮主次两种取色都来自token() {
        skins.forEach { skin ->
            val primary = examButtonStyle(primary = true, colors = skin.colors)
            assertEquals(skin.colors.exam, primary.container)
            assertEquals(skin.colors.onBrand, primary.content)
            assertNull(primary.border)

            val normal = examButtonStyle(primary = false, colors = skin.colors)
            assertEquals(skin.colors.card, normal.container)
            assertEquals(skin.colors.ink, normal.content)
            assertEquals(skin.colors.line, normal.border)
        }
    }

    @Test
    fun 考试主按钮的深蓝不随皮肤变化() {
        assertEquals(1, skins.map { examButtonStyle(primary = true, colors = it.colors).container }.distinct().size)
        assertEquals(1, skins.map { examButtonStyle(primary = true, colors = it.colors).content }.distinct().size)
    }

    @Test
    fun 小按钮主次两种取色都来自token() {
        skins.forEach { skin ->
            val primary = smallButtonStyle(primary = true, colors = skin.colors)
            assertEquals(skin.colors.card, primary.container)
            assertEquals(skin.colors.brandInk, primary.content)
            assertEquals(skin.colors.brand, primary.border)

            val normal = smallButtonStyle(primary = false, colors = skin.colors)
            assertEquals(skin.colors.card, normal.container)
            assertEquals(skin.colors.ink2, normal.content)
            assertEquals(skin.colors.line, normal.border)
        }
    }
}
