package com.echinese.core.designsystem.tokens

import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * 设计 token：页面上的颜色、圆角、间距只能从这里取（lint L1 会拦截硬编码颜色）。
 * 数值来自各套皮肤（见 Skins.kt）。状态语义固定（规范第 5 节）：
 * 绿 = 正确 / 完成（ok / okDark / okBg / seal），红 = 错误（bad / badDark / badBg / sealFail），
 * 琥珀金 = 部分得分 / 提示 / 计时警示（gold / goldDark / goldSoft）。
 */
@Immutable
data class Palette(
    val brand: Color, val brandDark: Color, val brandSoft: Color, val brandInk: Color,
    val gold: Color, val goldDark: Color, val goldSoft: Color, val flame: Color, val blue: Color, val blueDark: Color, val blueSoft: Color,
    val bg: Color, val card: Color, val ink: Color, val ink2: Color, val muted: Color, val line: Color,
    val ok: Color, val okDark: Color, val okBg: Color, val bad: Color, val badDark: Color, val badBg: Color,
    /** 考试板块的严肃配色：每套皮肤按规范给出各自的考场深色（见 Skins.kt）。 */
    val exam: Color, val exam2: Color, val examSoft: Color,
    val lock: Color, val lockDark: Color, val lockInk: Color,
    /** 田字格（描红、书写）：边框、参考线、纸面。 */
    val gridBorder: Color, val gridLine: Color, val gridPaper: Color,
    val onBrand: Color, val scrim: Color,
    /**
     * 产品设计 v1（docs/sop/19 第 02 节）新增：AI 专用色（AI 卡片、AI 按钮，别处不用）、书架横板、书的封面四色与封面上的文字色。
     * 有默认值，旧皮肤不写也能用；服务端皮肤可以按字段名覆盖。
     */
    val ai: Color = Color(0xFF4B5EA8), val aiSoft: Color = Color(0xFFE8EBF6),
    val shelf: Color = Color(0xFFCBBFA6),
    val coverRed: Color = Color(0xFF9E3A2F), val coverGreen: Color = Color(0xFF24614A),
    val coverInk: Color = Color(0xFF2D3A44), val coverOchre: Color = Color(0xFF8A6A2E),
    val onCover: Color = Color(0xFFFBF7EE),
    /**
     * 印章与立体底边（规范第 5 节）：课成 / 通过印章色（默认取 ok）、未通过印章色（默认取 bad）、
     * 3px 立体底边（默认取 brandDark）。有默认值，旧皮肤不写也能用；服务端 SkinSpec 可按字段名覆盖。
     */
    val seal: Color = ok, val sealFail: Color = bad, val lip: Color = brandDark,
)

/** 印章风格（规范第 5 节）：随皮肤声明，切皮肤时自动联动，业务组件不写皮肤分支。 */
enum class SealStyle {
    /** 鎏金翠玉立体徽章（景德青花、宋瓷霁青、暮山紫靛、活力珊瑚橘、深青花暗夜）。 */
    JadeGold,

    /** 金石洒金文创拓印（暖宣纸墨）。 */
    CarvedInk,
}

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
    /** 印章风格（规范第 5 节）：默认鎏金翠玉；暖宣纸墨为金石拓印。 */
    val sealStyle: SealStyle = SealStyle.JadeGold,
)

val LocalTokens = staticCompositionLocalOf { Skins.default }
