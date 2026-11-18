package com.echinese.core.designsystem.tokens

import androidx.compose.ui.graphics.Color

/** 内置皮肤。新增皮肤（新国家、机构定制）只在这里加一项；服务端配置决定可用哪些。 */
object Skins {
    private val base = Palette(
        brand = Color(0xFF16A36F), brandDark = Color(0xFF0D7F53), brandSoft = Color(0xFFE2F5EC), brandInk = Color(0xFF0B6B45),
        gold = Color(0xFFFFB31A), goldDark = Color(0xFFE08F00), goldSoft = Color(0xFFFFF4D9), flame = Color(0xFFFF7A1A),
        blue = Color(0xFF2E7CF6), blueDark = Color(0xFF1E5FCC), blueSoft = Color(0xFFE8F0FE),
        bg = Color(0xFFF5F7F6), card = Color(0xFFFFFFFF), ink = Color(0xFF15211D), ink2 = Color(0xFF3C4A45),
        muted = Color(0xFF6E7D77), line = Color(0xFFE3E9E6),
        ok = Color(0xFF1FAF66), okDark = Color(0xFF138A4D), okBg = Color(0xFFE5F7EC),
        bad = Color(0xFFE5484D), badDark = Color(0xFFB8333A), badBg = Color(0xFFFDECEC),
        exam = Color(0xFF13233D), exam2 = Color(0xFF1D3557), examSoft = Color(0xFFEEF2F8),
        lock = Color(0xFFE3E8E5), lockDark = Color(0xFFCDD5D1), lockInk = Color(0xFFA3B0AA),
        gridBorder = Color(0xFFE9B9B4), gridLine = Color(0xFFF0CFCB), gridPaper = Color(0xFFFFFDF9),
        onBrand = Color(0xFFFFFFFF), scrim = Color(0x800C1612),
    )

    val jade = Tokens("jade", base)
    val sky = Tokens("sky", base.copy(brand = Color(0xFF2F6FED), brandDark = Color(0xFF1E51C2), brandSoft = Color(0xFFE5EDFE), brandInk = Color(0xFF1D4FB8)))
    val batik = Tokens("batik", base.copy(brand = Color(0xFFD9473F), brandDark = Color(0xFFA9302A), brandSoft = Color(0xFFFCE8E6), brandInk = Color(0xFFA3312B)))

    val all: List<Tokens> = listOf(jade, sky, batik)
    val default: Tokens = jade

    fun byId(id: String?): Tokens = all.firstOrNull { it.skinId == id } ?: default
}
