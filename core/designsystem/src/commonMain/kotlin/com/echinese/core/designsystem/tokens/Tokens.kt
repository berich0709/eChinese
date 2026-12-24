package com.echinese.core.designsystem.tokens

import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * 设计 token：页面上的颜色、圆角、间距只能从这里取（lint L1 会拦截硬编码颜色）。
 * 数值来自各套皮肤（见 Skins.kt / PopBentoSkins.kt）。状态语义固定（规范第 5 节）：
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
    /** AI 专用色、书架横板、书的封面四色与封面文字色。 */
    val ai: Color = brand, val aiSoft: Color = brandSoft,
    val shelf: Color = Color(0xFFCBBFA6),
    val coverRed: Color = Color(0xFF9E3A2F), val coverGreen: Color = Color(0xFF24614A),
    val coverInk: Color = Color(0xFF2D3A44), val coverOchre: Color = Color(0xFF8A6A2E),
    val onCover: Color = Color(0xFFFBF7EE),
    /** Web Learner 表面与语义描边 token。 */
    val sunken: Color = Color(0xFFF1F3F5),
    val lineSubtle: Color = Color(0xFFEFEDE7),
    val infoBorder: Color = Color(0xFFC6D6E8),
    val warningBorder: Color = Color(0xFFF2DCA8),
    val successBorder: Color = Color(0xFFA7F3D0),
    val dangerBorder: Color = Color(0xFFFFC9C9),
    /** 印章与立体底边（规范第 5 节）。 */
    val seal: Color = ok, val sealFail: Color = bad, val lip: Color = brandDark,
)

/** C 端两级主题风格家族（画报策展风 Editorial vs 潮流色块风 Pop-Bento）。 */
enum class LearnerThemeFamily {
    /** 画报策展风：全出血温润封面、低饱和纸瓷画布、无厚描边。 */
    Editorial,

    /** 潮流色块风：糖果微色块 Bento、清晰描边与 4dp 立体底边、拍立得插画框。 */
    PopBento,
}

/**
 * 双主题 Tier 1 大厅与 Bento 色块令牌：
 * - 画报策展风默认由 [editorialFrom] 从 [Palette] 推导（深色舞台 + 羽化封面 + 1dp 细描边）；
 * - 潮流色块风由各套 Pop-Bento 皮肤显式提供（高明度色块舞台 + 4dp 立体底边 + 拍立得贴纸框）。
 */
@Immutable
data class BentoTokens(
    val heroBg: Color,
    val heroEndBg: Color,
    val heroBorder: Color,
    val heroLip: Color,
    val heroText: Color,
    val heroMuted: Color,
    val heroChipBg: Color,
    val heroChipFg: Color,
    val heroCtaBg: Color,
    val heroCtaLip: Color,
    val heroCtaFg: Color,
    val tile1Bg: Color,
    val tile1Border: Color,
    val tile2Bg: Color,
    val tile2Border: Color,
    val tile3Bg: Color,
    val tile3Border: Color,
    val tile4Bg: Color,
    val tile4Border: Color,
    val cardBorderWidth: Dp = 1.dp,
    val heroBorderWidth: Dp = 0.dp,
    val heroLipHeight: Dp = 0.dp,
    val mediaInset: Dp = 0.dp,
) {
    companion object {
        fun editorialFrom(c: Palette): BentoTokens = BentoTokens(
            heroBg = c.exam,
            heroEndBg = c.exam2,
            heroBorder = Color.Transparent,
            heroLip = c.exam,
            heroText = Color(0xFFFDFBF7),
            heroMuted = Color(0xD6FDFBF7),
            heroChipBg = Color(0x24FFFFFF),
            heroChipFg = Color(0xFFFDFBF7),
            heroCtaBg = Color(0xFFFFFFFF),
            heroCtaLip = Color(0xFFD6DEE8),
            heroCtaFg = c.exam,
            tile1Bg = c.brandSoft,
            tile1Border = c.infoBorder,
            tile2Bg = c.okBg,
            tile2Border = c.successBorder,
            tile3Bg = c.goldSoft,
            tile3Border = c.warningBorder,
            tile4Bg = c.sunken,
            tile4Border = c.line,
            cardBorderWidth = 1.dp,
            heroBorderWidth = 0.dp,
            heroLipHeight = 0.dp,
            mediaInset = 0.dp,
        )
    }
}

/** 印章风格（规范第 5 节）：随皮肤声明，切皮肤时自动联动，业务组件不写皮肤分支。 */
enum class SealStyle {
    JadeGold,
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
    val buttonDepth: Dp = 4.dp,
    val buttonHeight: Dp = 52.dp,
    val sealStyle: SealStyle = SealStyle.JadeGold,
    val family: LearnerThemeFamily = LearnerThemeFamily.Editorial,
    val bento: BentoTokens = BentoTokens.editorialFrom(colors),
) {
    /**
     * 三级皮肤强度门控（Tier 1 大厅双主题全表达 / Tier 2 课内学习宁静纸面 / Tier 3 严肃模考零干扰）：
     * - Tier 1：原样返回；
     * - Tier 2：保留当前主色与明暗模式，把潮流色块的高饱和背景与粗描边收敛为护眼阅读纸面；
     * - Tier 3：考场专注态（浅色回景德青花严肃考场，深色回深青花暗夜）。
     */
    fun forSkinTier(tier: Int): Tokens {
        val isDark = skinId == Skins.DARK_SKIN_ID || skinId == Skins.DARK_POP_SKIN_ID
        return when (tier) {
            3 -> if (isDark) Skins.dark else Skins.porcelain
            2 -> if (family == LearnerThemeFamily.PopBento && !isDark) {
                copy(
                    colors = colors.copy(
                        bg = Color(0xFFFAF9F6),
                        card = Color(0xFFFFFFFF),
                        sunken = Color(0xFFF2F3F5),
                        line = Color(0xFFE5E4DF),
                        lineSubtle = Color(0xFFEFEEEA),
                    ),
                    bento = BentoTokens.editorialFrom(colors),
                )
            } else {
                this
            }
            else -> this
        }
    }
}

val LocalTokens = staticCompositionLocalOf { Skins.default }
