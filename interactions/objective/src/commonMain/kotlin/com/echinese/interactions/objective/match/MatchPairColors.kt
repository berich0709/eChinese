package com.echinese.interactions.objective.match

import androidx.compose.ui.graphics.Color
import com.echinese.core.designsystem.tokens.Palette

/**
 * 配对编号徽章的 6 色循环（规范第 1 节「色彩编号徽章明确归属」）。
 * 全部取自当前皮肤的 [Palette]：主色、AI 靛蓝、封面墨色、封面赭色、深蓝、次文字色，
 * 不占用 ok / bad / gold 的语义色；不写死任何色值，换肤自动跟随。
 */
internal fun matchPairColor(colors: Palette, ordinal: Int): Color {
    val palette = listOf(
        colors.brand,
        colors.ai,
        colors.coverInk,
        colors.coverOchre,
        colors.blueDark,
        colors.ink2,
    )
    val index = ((ordinal - 1) % palette.size + palette.size) % palette.size
    return palette[index]
}
