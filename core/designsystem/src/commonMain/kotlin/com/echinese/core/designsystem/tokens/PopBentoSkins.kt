package com.echinese.core.designsystem.tokens

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

/**
 * 潮流色块风（Pop-Bento Family）5 套亮色皮肤 + 配套暗黑潮酷微块皮肤（dark-pop）。
 * 与 Web `@learn/design-tokens` 1:1 对齐：
 * 1. `tangerine-pop`（蜜桃汽水，Pop 默认）
 * 2. `matcha-soda`（青提苏打）
 * 3. `berry-cream`（莓果奶油）
 * 4. `terracotta-clay`（陶土拿铁）
 * 5. `neo-ink-lime`（黑胶青柠）
 */
internal object PopBentoSkins {

    private val popBase = Palette(
        brand = Color(0xFFF25C2A), brandDark = Color(0xFFC43E12), brandSoft = Color(0xFFFFEFE8), brandInk = Color(0xFF9A2F0C),
        gold = Color(0xFFE59A23), goldDark = Color(0xFFA86807), goldSoft = Color(0xFFFFF6DE), flame = Color(0xFFF25C2A),
        blue = Color(0xFF2B6CB0), blueDark = Color(0xFF1E4E8C), blueSoft = Color(0xFFEBF4FF),
        bg = Color(0xFFFFF9F5), card = Color(0xFFFFFFFF), ink = Color(0xFF221814), ink2 = Color(0xFF4F3E37),
        muted = Color(0xFF7A665E), line = Color(0xFFF2DDD3),
        ok = Color(0xFF16A34A), okDark = Color(0xFF15803D), okBg = Color(0xFFDCFCE7),
        bad = Color(0xFFDC2626), badDark = Color(0xFFB91C1C), badBg = Color(0xFFFEE2E2),
        exam = Color(0xFF23293A), exam2 = Color(0xFF333C54), examSoft = Color(0xFFEEF1F8),
        lock = Color(0xFFEEE4DF), lockDark = Color(0xFFD9C9C1), lockInk = Color(0xFFA3928A),
        gridBorder = Color(0xFFEAB8AE), gridLine = Color(0xFFF3D4CD), gridPaper = Color(0xFFFFFDFA),
        onBrand = Color(0xFFFFFFFF), scrim = Color(0x7A1E1410),
        sunken = Color(0xFFFAF0EA), lineSubtle = Color(0xFFF5E7DF),
        infoBorder = Color(0xFFFFC7B0), warningBorder = Color(0xFFF7D68A),
        successBorder = Color(0xFF86EFAC), dangerBorder = Color(0xFFFCA5A5),
    )

    /** 1. 蜜桃汽水（Pop-Bento 默认）：暖杏汽水底 + 活力蜜桃橘 + 薄荷/奶油柠檬微色块。 */
    val tangerinePop = Tokens(
        skinId = "tangerine-pop",
        colors = popBase,
        family = LearnerThemeFamily.PopBento,
        bento = BentoTokens(
            heroBg = Color(0xFFFFEDE2),
            heroEndBg = Color(0xFFFFE2D1),
            heroBorder = Color(0xFFFFB28F),
            heroLip = Color(0xFFE88D63),
            heroText = Color(0xFF261610),
            heroMuted = Color(0xFF6B483B),
            heroChipBg = Color(0xFFFFFFFF),
            heroChipFg = Color(0xFFC43E12),
            heroCtaBg = Color(0xFFF25C2A),
            heroCtaLip = Color(0xFFC43E12),
            heroCtaFg = Color(0xFFFFFFFF),
            tile1Bg = Color(0xFFFFF0E8),
            tile1Border = Color(0xFFFFC3A8),
            tile2Bg = Color(0xFFE6FAEE),
            tile2Border = Color(0xFF9AE6B4),
            tile3Bg = Color(0xFFFFF8DF),
            tile3Border = Color(0xFFF6D57A),
            tile4Bg = Color(0xFFEDF4FF),
            tile4Border = Color(0xFFB8D4FE),
            cardBorderWidth = 1.5.dp,
            heroBorderWidth = 2.dp,
            heroLipHeight = 4.dp,
            mediaInset = 10.dp,
        ),
    )

    /** 2. 青提苏打：清爽薄荷青提 + 柠檬气泡色块。 */
    private val matchaColors = popBase.copy(
        brand = Color(0xFF18864B), brandDark = Color(0xFF0F6235), brandSoft = Color(0xFFE3F9EC), brandInk = Color(0xFF0E5A31),
        gold = Color(0xFFD9971E), goldDark = Color(0xFF9C690B), goldSoft = Color(0xFFFEF7DC), flame = Color(0xFFE66A2E),
        bg = Color(0xFFF5FBF6), card = Color(0xFFFFFFFF), ink = Color(0xFF14241B), ink2 = Color(0xFF354D3F),
        muted = Color(0xFF5D7667), line = Color(0xFFD5EAD9),
        ok = Color(0xFF16A34A), okDark = Color(0xFF15803D), okBg = Color(0xFFDCFCE7),
        bad = Color(0xFFDC2626), badDark = Color(0xFFB91C1C), badBg = Color(0xFFFEE2E2),
        seal = Color(0xFF16A34A), sealFail = Color(0xFFDC2626), lip = Color(0xFF0F6235),
        exam = Color(0xFF172E25), exam2 = Color(0xFF234538), examSoft = Color(0xFFE7F3EE),
        ai = Color(0xFF18864B), aiSoft = Color(0xFFE3F9EC),
        sunken = Color(0xFFEAF5EC), lineSubtle = Color(0xFFE0EFE3), infoBorder = Color(0xFF9EE2B8),
    )
    val matchaSoda = Tokens(
        skinId = "matcha-soda",
        colors = matchaColors,
        family = LearnerThemeFamily.PopBento,
        bento = BentoTokens(
            heroBg = Color(0xFFE4F9EC),
            heroEndBg = Color(0xFFD3F4E0),
            heroBorder = Color(0xFF7AD9A0),
            heroLip = Color(0xFF47B876),
            heroText = Color(0xFF10261A),
            heroMuted = Color(0xFF3A604B),
            heroChipBg = Color(0xFFFFFFFF),
            heroChipFg = Color(0xFF0F6235),
            heroCtaBg = Color(0xFF18864B),
            heroCtaLip = Color(0xFF0F6235),
            heroCtaFg = Color(0xFFFFFFFF),
            tile1Bg = Color(0xFFE6FAEE),
            tile1Border = Color(0xFF9AE6B4),
            tile2Bg = Color(0xFFF4FCE3),
            tile2Border = Color(0xFFC5E880),
            tile3Bg = Color(0xFFFFF8DF),
            tile3Border = Color(0xFFF6D57A),
            tile4Bg = Color(0xFFE8F6F8),
            tile4Border = Color(0xFFA3DCE4),
            cardBorderWidth = 1.5.dp,
            heroBorderWidth = 2.dp,
            heroLipHeight = 4.dp,
            mediaInset = 10.dp,
        ),
    )

    /** 3. 莓果奶油：甜美树莓粉 + 香芋紫与香草奶油微色块。 */
    private val berryColors = popBase.copy(
        brand = Color(0xFFC83771), brandDark = Color(0xFF9B2252), brandSoft = Color(0xFFFCE8F1), brandInk = Color(0xFF8A1D48),
        gold = Color(0xFFD99524), goldDark = Color(0xFF9E680E), goldSoft = Color(0xFFFEF6DE), flame = Color(0xFFE05263),
        bg = Color(0xFFFDF7FA), card = Color(0xFFFFFFFF), ink = Color(0xFF261620), ink2 = Color(0xFF523948),
        muted = Color(0xFF7D6172), line = Color(0xFFF0D8E5),
        ok = Color(0xFF16A34A), okDark = Color(0xFF15803D), okBg = Color(0xFFDCFCE7),
        bad = Color(0xFFDC2626), badDark = Color(0xFFB91C1C), badBg = Color(0xFFFEE2E2),
        seal = Color(0xFF16A34A), sealFail = Color(0xFFDC2626), lip = Color(0xFF9B2252),
        exam = Color(0xFF2A1D33), exam2 = Color(0xFF3E2B4B), examSoft = Color(0xFFF3ECF7),
        ai = Color(0xFFC83771), aiSoft = Color(0xFFFCE8F1),
        sunken = Color(0xFFF8ECF2), lineSubtle = Color(0xFFF3E2EB), infoBorder = Color(0xFFF5B2CE),
    )
    val berryCream = Tokens(
        skinId = "berry-cream",
        colors = berryColors,
        family = LearnerThemeFamily.PopBento,
        bento = BentoTokens(
            heroBg = Color(0xFFFCE6F0),
            heroEndBg = Color(0xFFF7D7E8),
            heroBorder = Color(0xFFF3A3C5),
            heroLip = Color(0xFFD978A2),
            heroText = Color(0xFF2A1422),
            heroMuted = Color(0xFF6E475F),
            heroChipBg = Color(0xFFFFFFFF),
            heroChipFg = Color(0xFF9B2252),
            heroCtaBg = Color(0xFFC83771),
            heroCtaLip = Color(0xFF9B2252),
            heroCtaFg = Color(0xFFFFFFFF),
            tile1Bg = Color(0xFFFDEBF3),
            tile1Border = Color(0xFFF7B9D3),
            tile2Bg = Color(0xFFF2ECFE),
            tile2Border = Color(0xFFD1BDFE),
            tile3Bg = Color(0xFFFFF7E2),
            tile3Border = Color(0xFFF5D487),
            tile4Bg = Color(0xFFE7F8F2),
            tile4Border = Color(0xFF9FE3C8),
            cardBorderWidth = 1.5.dp,
            heroBorderWidth = 2.dp,
            heroLipHeight = 4.dp,
            mediaInset = 10.dp,
        ),
    )

    /** 4. 陶土拿铁：温暖燕麦拿铁 + 赤陶橘棕与鼠尾草绿微色块。 */
    private val terracottaColors = popBase.copy(
        brand = Color(0xFFB8522E), brandDark = Color(0xFF8C391B), brandSoft = Color(0xFFF9ECE5), brandInk = Color(0xFF7D3217),
        gold = Color(0xFFD4922A), goldDark = Color(0xFF9A6512), goldSoft = Color(0xFFFCF3DF), flame = Color(0xFFC85A32),
        bg = Color(0xFFFAF6F1), card = Color(0xFFFFFDFA), ink = Color(0xFF261D18), ink2 = Color(0xFF4F4038),
        muted = Color(0xFF7A6A60), line = Color(0xFFE8DDD3),
        ok = Color(0xFF2B8A57), okDark = Color(0xFF1E6840), okBg = Color(0xFFE4F4EB),
        bad = Color(0xFFC93B32), badDark = Color(0xFF9E2B24), badBg = Color(0xFFFBE8E6),
        seal = Color(0xFF2B8A57), sealFail = Color(0xFFC93B32), lip = Color(0xFF8C391B),
        exam = Color(0xFF2B2420), exam2 = Color(0xFF403630), examSoft = Color(0xFFF2ECE7),
        ai = Color(0xFFB8522E), aiSoft = Color(0xFFF9ECE5),
        sunken = Color(0xFFF2EAE2), lineSubtle = Color(0xFFECE3DA), infoBorder = Color(0xFFE4BEA9),
    )
    val terracottaClay = Tokens(
        skinId = "terracotta-clay",
        colors = terracottaColors,
        family = LearnerThemeFamily.PopBento,
        bento = BentoTokens(
            heroBg = Color(0xFFF6E7DC),
            heroEndBg = Color(0xFFEED9C9),
            heroBorder = Color(0xFFDCA98E),
            heroLip = Color(0xFFC08668),
            heroText = Color(0xFF281B14),
            heroMuted = Color(0xFF685145),
            heroChipBg = Color(0xFFFFFDFA),
            heroChipFg = Color(0xFF8C391B),
            heroCtaBg = Color(0xFFB8522E),
            heroCtaLip = Color(0xFF8C391B),
            heroCtaFg = Color(0xFFFFFFFF),
            tile1Bg = Color(0xFFF9ECE4),
            tile1Border = Color(0xFFE5BFA9),
            tile2Bg = Color(0xFFE8F2EC),
            tile2Border = Color(0xFFB3D3BF),
            tile3Bg = Color(0xFFFBF2DE),
            tile3Border = Color(0xFFE8CC8E),
            tile4Bg = Color(0xFFEDEFF5),
            tile4Border = Color(0xFFC4CCE0),
            cardBorderWidth = 1.5.dp,
            heroBorderWidth = 2.dp,
            heroLipHeight = 4.dp,
            mediaInset = 10.dp,
        ),
    )

    /** 5. 黑胶青柠：Z 世代潮酷新粗野，深黑胶 Hero 舞台 + 电光青柠描边与立体按钮。 */
    private val neoInkColors = popBase.copy(
        brand = Color(0xFF3A871B), brandDark = Color(0xFF276110), brandSoft = Color(0xFFE9F8DC), brandInk = Color(0xFF24590E),
        gold = Color(0xFFD99B1E), goldDark = Color(0xFF9C6C0B), goldSoft = Color(0xFFFEF6DB), flame = Color(0xFFE8642C),
        bg = Color(0xFFF4F6F0), card = Color(0xFFFFFFFF), ink = Color(0xFF141813), ink2 = Color(0xFF373F35),
        muted = Color(0xFF5F6A5C), line = Color(0xFFD5DDD0),
        ok = Color(0xFF16A34A), okDark = Color(0xFF15803D), okBg = Color(0xFFDCFCE7),
        bad = Color(0xFFDC2626), badDark = Color(0xFFB91C1C), badBg = Color(0xFFFEE2E2),
        seal = Color(0xFF16A34A), sealFail = Color(0xFFDC2626), lip = Color(0xFF276110),
        exam = Color(0xFF151B14), exam2 = Color(0xFF242E22), examSoft = Color(0xFFE8ECE6),
        ai = Color(0xFF3A871B), aiSoft = Color(0xFFE9F8DC),
        sunken = Color(0xFFEAEee5), lineSubtle = Color(0xFFE1E7DC), infoBorder = Color(0xFFB5DF96),
    )
    val neoInkLime = Tokens(
        skinId = "neo-ink-lime",
        colors = neoInkColors,
        family = LearnerThemeFamily.PopBento,
        bento = BentoTokens(
            heroBg = Color(0xFF161C15),
            heroEndBg = Color(0xFF222B20),
            heroBorder = Color(0xFFA3E635),
            heroLip = Color(0xFF65A30D),
            heroText = Color(0xFFF7FEE7),
            heroMuted = Color(0xFFC7D8B6),
            heroChipBg = Color(0xFF283424),
            heroChipFg = Color(0xFFBEF264),
            heroCtaBg = Color(0xFFA3E635),
            heroCtaLip = Color(0xFF65A30D),
            heroCtaFg = Color(0xFF141A12),
            tile1Bg = Color(0xFFECFCCB),
            tile1Border = Color(0xFFA3E635),
            tile2Bg = Color(0xFFE4F8F0),
            tile2Border = Color(0xFF6EE7B7),
            tile3Bg = Color(0xFFFEF9C3),
            tile3Border = Color(0xFFFACC15),
            tile4Bg = Color(0xFFEFF0F6),
            tile4Border = Color(0xFFC7CBD9),
            cardBorderWidth = 1.5.dp,
            heroBorderWidth = 2.dp,
            heroLipHeight = 4.dp,
            mediaInset = 10.dp,
        ),
    )

    /** 潮流色块专属暗黑模式（暗黑潮酷微块）：保留 2dp 清晰色块描边与高对比霓虹蜜桃/青柠点缀。 */
    private val darkPopColors = popBase.copy(
        brand = Color(0xFFFF7A4D), brandDark = Color(0xFFD95326), brandSoft = Color(0xFF33201B), brandInk = Color(0xFFFFB59C),
        gold = Color(0xFFF0B243), goldDark = Color(0xFFC88D23), goldSoft = Color(0xFF352A16), flame = Color(0xFFFF7A4D),
        blue = Color(0xFF6DA8F5), blueDark = Color(0xFF4782CF), blueSoft = Color(0xFF1C2B42),
        bg = Color(0xFF121318), card = Color(0xFF1B1D24), ink = Color(0xFFF7F4F0), ink2 = Color(0xFFD0C9C2),
        muted = Color(0xFF948C84), line = Color(0xFF323542),
        ok = Color(0xFF38C976), okDark = Color(0xFF229E56), okBg = Color(0xFF143022),
        bad = Color(0xFFEF6461), badDark = Color(0xFFC74340), badBg = Color(0xFF3B1C1E),
        seal = Color(0xFF38C976), sealFail = Color(0xFFEF6461), lip = Color(0xFFD95326),
        exam = Color(0xFF0D0F14), exam2 = Color(0xFF181C26), examSoft = Color(0xFF202534),
        lock = Color(0xFF242733), lockDark = Color(0xFF1A1D26), lockInk = Color(0xFF6D7180),
        gridBorder = Color(0xFF5E3F44), gridLine = Color(0xFF3B333C), gridPaper = Color(0xFF171920),
        onBrand = Color(0xFF161210), scrim = Color(0xB806070A),
        ai = Color(0xFFFF7A4D), aiSoft = Color(0xFF33201B),
        sunken = Color(0xFF232630), lineSubtle = Color(0xFF282B36),
        infoBorder = Color(0xFF6E3B2B), warningBorder = Color(0xFF664F22),
        successBorder = Color(0xFF225C3D), dangerBorder = Color(0xFF662A2D),
    )
    val darkPop = Tokens(
        skinId = Skins.DARK_POP_SKIN_ID,
        colors = darkPopColors,
        family = LearnerThemeFamily.PopBento,
        bento = BentoTokens(
            heroBg = Color(0xFF231C21),
            heroEndBg = Color(0xFF2C2126),
            heroBorder = Color(0xFFFF7A4D),
            heroLip = Color(0xFFC4451C),
            heroText = Color(0xFFFFF7F2),
            heroMuted = Color(0xFFD6C3B9),
            heroChipBg = Color(0xFF382723),
            heroChipFg = Color(0xFFFFB296),
            heroCtaBg = Color(0xFFFF7A4D),
            heroCtaLip = Color(0xFFC4451C),
            heroCtaFg = Color(0xFF18110E),
            tile1Bg = Color(0xFF2B201F),
            tile1Border = Color(0xFF704032),
            tile2Bg = Color(0xFF192B24),
            tile2Border = Color(0xFF2C664B),
            tile3Bg = Color(0xFF2B2618),
            tile3Border = Color(0xFF6E5924),
            tile4Bg = Color(0xFF1C2534),
            tile4Border = Color(0xFF354F78),
            cardBorderWidth = 1.5.dp,
            heroBorderWidth = 2.dp,
            heroLipHeight = 4.dp,
            mediaInset = 10.dp,
        ),
    )

    val lightSkins: List<Tokens> = listOf(
        tangerinePop,
        matchaSoda,
        berryCream,
        terracottaClay,
        neoInkLime,
    )
}
