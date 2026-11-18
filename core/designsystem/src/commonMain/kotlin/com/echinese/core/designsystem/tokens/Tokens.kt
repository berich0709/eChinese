package com.echinese.core.designsystem.tokens

import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * 设计 token：页面上的颜色、圆角、间距只能从这里取（lint L1 会拦截硬编码颜色）。
 * 数值来自原型 design/eChinese原型.html 的 :root 变量。换肤只换 [Palette] 里的品牌色。
 */
@Immutable
data class Palette(
    val brand: Color, val brandDark: Color, val brandSoft: Color, val brandInk: Color,
    val gold: Color, val goldDark: Color, val goldSoft: Color, val flame: Color, val blue: Color, val blueDark: Color, val blueSoft: Color,
    val bg: Color, val card: Color, val ink: Color, val ink2: Color, val muted: Color, val line: Color,
    val ok: Color, val okDark: Color, val okBg: Color, val bad: Color, val badDark: Color, val badBg: Color,
    /** 考试板块的严肃配色，不随皮肤变化。 */
    val exam: Color, val exam2: Color, val examSoft: Color,
    val lock: Color, val lockDark: Color, val lockInk: Color,
    /** 田字格（描红、书写）：边框、参考线、纸面。 */
    val gridBorder: Color, val gridLine: Color, val gridPaper: Color,
    val onBrand: Color, val scrim: Color,
)

@Immutable
data class Radii(
    val xs: Dp = 6.dp, val sm: Dp = 10.dp, val md: Dp = 14.dp, val lg: Dp = 16.dp,
    val xl: Dp = 18.dp, val xxl: Dp = 22.dp, val card: Dp = 24.dp, val sheet: Dp = 26.dp, val pill: Dp = 999.dp,
)

/** 间距：4 的倍数。 */
@Immutable
data class Spacing(
    val xs: Dp = 4.dp, val sm: Dp = 8.dp, val md: Dp = 12.dp, val lg: Dp = 16.dp,
    val xl: Dp = 20.dp, val xxl: Dp = 24.dp, val page: Dp = 20.dp,
)

@Immutable
data class Tokens(
    val skinId: String,
    val colors: Palette,
    val radii: Radii = Radii(),
    val spacing: Spacing = Spacing(),
    /** 3D 按钮底边的高度。 */
    val buttonDepth: Dp = 4.dp,
    val buttonHeight: Dp = 52.dp,
)

val LocalTokens = staticCompositionLocalOf { Skins.default }
