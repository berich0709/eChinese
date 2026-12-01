package com.echinese.core.designsystem.components.text

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import com.echinese.core.designsystem.tokens.Skins
import kotlin.test.Test
import kotlin.test.assertEquals

/**
 * M-26 排版与颜色层次：正文降到 Medium，标题 / 按钮 / 数字保持粗体；
 * 颜色由调用方传入，样式本身不带颜色（换肤、换语言零改动）。
 */
class TypographyTest {
    @Test
    fun bodyAndSmallUseMediumWeight() {
        assertEquals(FontWeight.Medium, TextStyles.Body.fontWeight)
        assertEquals(FontWeight.Medium, TextStyles.Small.fontWeight)
    }

    @Test
    fun headingsStayBoldOrHeavier() {
        assertEquals(FontWeight.Bold, TextStyles.Title.fontWeight)
        assertEquals(FontWeight.ExtraBold, TextStyles.H1.fontWeight)
        assertEquals(FontWeight.ExtraBold, TextStyles.H2.fontWeight)
        assertEquals(FontWeight.ExtraBold, TextStyles.Question.fontWeight)
        assertEquals(FontWeight.Black, TextStyles.PageTitle.fontWeight)
        assertEquals(FontWeight.ExtraBold, TextStyles.Button.fontWeight)
    }

    @Test
    fun textStylesCarryNoColor() {
        val styles = with(TextStyles) {
            listOf(PageTitle, H1, Question, H2, Title, Body, Small, Label, Micro, Button, Pinyin)
        }
        styles.forEach { assertEquals(Color.Unspecified, it.color, "样式里不写颜色") }
    }

    @Test
    fun serifStylesUseTheInjectedSerifFont() {
        val serif = FontFamily.Monospace
        val ui = FontFamily.Cursive
        assertEquals(serif, resolveFontFamily(FontFamily.Serif, ui, serif))
        assertEquals(FontFamily.Serif, resolveFontFamily(FontFamily.Serif, ui, null), "没有宋体时回退系统 Serif")
        assertEquals(ui, resolveFontFamily(null, ui, serif), "普通样式仍用界面字体")
    }

    @Test
    fun bodyDefaultsToMutedAndHeadingsDefaultToInk() {
        val colors = Skins.default.colors
        assertEquals(colors.muted, defaultTextColor(TextStyles.Body, colors))
        assertEquals(colors.muted, defaultTextColor(TextStyles.Small, colors))
        assertEquals(colors.ink, defaultTextColor(TextStyles.Title, colors))
        assertEquals(colors.ink, defaultTextColor(TextStyles.H2, colors))
        assertEquals(colors.ink, defaultTextColor(TextStyles.Question, colors))
        assertEquals(colors.ink, defaultTextColor(TextStyles.PageTitle, colors))
    }
}
