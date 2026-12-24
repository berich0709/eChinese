package com.echinese.core.designsystem.tokens

import androidx.compose.ui.graphics.Color
import com.echinese.core.model.config.AppConfig
import com.echinese.core.model.config.SkinSpec

/**
 * 内置两级双主题 10 套亮色皮肤 + 2 套家族联动暗色皮肤：
 * - 画报策展风（Editorial 5 色）：porcelain（景德青花，默认）、celadon（宋瓷霁青）、indigo（暮山紫靛）、paper（暖宣纸墨）、coral（珊瑚暖橘）
 * - 潮流色块风（Pop-Bento 5 色）：tangerine-pop（蜜桃汽水）、matcha-soda（青提苏打）、berry-cream（莓果奶油）、terracotta-clay（陶土拿铁）、neo-ink-lime（黑胶青柠）
 * - 暗色联动：画报风切深色为 [dark]（深青花暗夜），潮流色块风切深色为 [darkPop]（暗黑潮酷微块）。
 */
object Skins {
    const val DARK_MODE_SYSTEM: String = "system"
    const val DARK_MODE_LIGHT: String = "light"
    const val DARK_MODE_DARK: String = "dark"

    const val DARK_SKIN_ID: String = "dark"
    const val DARK_POP_SKIN_ID: String = "dark-pop"

    /** 旧皮肤与 Web 同义 id 归一映射。 */
    private val LEGACY_SKIN_IDS: Map<String, String> = mapOf(
        "jade" to "porcelain",
        "sky" to "porcelain",
        "batik" to "porcelain",
        "misty-indigo" to "indigo",
        "paper-ink" to "paper",
        "amber" to "coral",
    )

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

    val porcelain = Tokens(
        "porcelain",
        base.copy(
            brand = Color(0xFF2E5382), brandDark = Color(0xFF1F3B5F), brandSoft = Color(0xFFEEF3F9), brandInk = Color(0xFF24456E),
            gold = Color(0xFFD9922B), goldDark = Color(0xFF8F5908), goldSoft = Color(0xFFFDF8EE), flame = Color(0xFFC25A2E),
            blue = Color(0xFF2E5382), blueDark = Color(0xFF1F3B5F), blueSoft = Color(0xFFEEF3F9),
            bg = Color(0xFFF9F8F5), card = Color(0xFFFFFFFF), ink = Color(0xFF182026), ink2 = Color(0xFF475569),
            muted = Color(0xFF586678), line = Color(0xFFE5E2DA),
            ok = Color(0xFF059669), okDark = Color(0xFF047857), okBg = Color(0xFFECFDF5),
            bad = Color(0xFFC92A2A), badDark = Color(0xFFB42318), badBg = Color(0xFFFFF5F5),
            seal = Color(0xFF059669), sealFail = Color(0xFFC92A2A), lip = Color(0xFF1F3B5F),
            exam = Color(0xFF1B2A41), exam2 = Color(0xFF2E4565), examSoft = Color(0xFFEEF3F9),
            lock = Color(0xFFE7EAEF), lockDark = Color(0xFFD2D7DF), lockInk = Color(0xFFA6AEBB),
            gridBorder = Color(0xFFE6BDB8), gridLine = Color(0xFFEFD3CF), gridPaper = Color(0xFFFFFDFA),
            scrim = Color(0x731B2A41),
            ai = Color(0xFF2E5382), aiSoft = Color(0xFFEEF3F9),
            sunken = Color(0xFFF1F3F5), lineSubtle = Color(0xFFEFEDE7), infoBorder = Color(0xFFC6D6E8),
            warningBorder = Color(0xFFF2DCA8), successBorder = Color(0xFFA7F3D0), dangerBorder = Color(0xFFFFC9C9),
        ),
    )

    val celadon = Tokens(
        "celadon",
        base.copy(
            brand = Color(0xFF2C6975), brandDark = Color(0xFF1E4D57), brandSoft = Color(0xFFE6F0EF), brandInk = Color(0xFF235560),
            gold = Color(0xFFCE9A35), goldDark = Color(0xFFAD7F25), goldSoft = Color(0xFFF7EFDF), flame = Color(0xFFB96A32),
            blue = Color(0xFF3B7C8C), blueDark = Color(0xFF2B5E6B), blueSoft = Color(0xFFE7F1F2),
            bg = Color(0xFFF9FAF8), card = Color(0xFFFFFFFF), ink = Color(0xFF18262A), ink2 = Color(0xFF36474C),
            muted = Color(0xFF64767B), line = Color(0xFFDFE8E6),
            ok = Color(0xFF3D9A6E), okDark = Color(0xFF2C7B56), okBg = Color(0xFFE7F4ED),
            bad = Color(0xFFC94C43), badDark = Color(0xFFA33831), badBg = Color(0xFFF8E9E7),
            seal = Color(0xFF3D9A6E), sealFail = Color(0xFFC94C43), lip = Color(0xFF1E4D57),
            exam = Color(0xFF1A333B), exam2 = Color(0xFF23454F), examSoft = Color(0xFFEBF2F3),
            lock = Color(0xFFE3ECEA), lockDark = Color(0xFFCEDAD7), lockInk = Color(0xFFA2B1AD),
            gridBorder = Color(0xFFE4C0B9), gridLine = Color(0xFFEDD5D0), gridPaper = Color(0xFFFFFDFA),
            scrim = Color(0x800D1A1C),
            ai = Color(0xFF2C6975), aiSoft = Color(0xFFE6F0EF),
            sunken = Color(0xFFEEF4F3), lineSubtle = Color(0xFFE8EFEE), infoBorder = Color(0xFFBDD6D8),
        ),
    )

    val indigo = Tokens(
        "indigo",
        base.copy(
            brand = Color(0xFF52589C), brandDark = Color(0xFF3B407A), brandSoft = Color(0xFFECECF7), brandInk = Color(0xFF40467F),
            gold = Color(0xFFCE9632), goldDark = Color(0xFFAB7A22), goldSoft = Color(0xFFF7EFDF), flame = Color(0xFFB95B3A),
            blue = Color(0xFF4B63B0), blueDark = Color(0xFF384A8C), blueSoft = Color(0xFFE9ECF8),
            bg = Color(0xFFFAF9F7), card = Color(0xFFFFFFFF), ink = Color(0xFF1F2033), ink2 = Color(0xFF3C3E52),
            muted = Color(0xFF6A6C7F), line = Color(0xFFE4E3EC),
            ok = Color(0xFF3A9A6A), okDark = Color(0xFF28774F), okBg = Color(0xFFE7F4EC),
            bad = Color(0xFFCC4A4A), badDark = Color(0xFFA63737), badBg = Color(0xFFF9E9E9),
            seal = Color(0xFF3A9A6A), sealFail = Color(0xFFCC4A4A), lip = Color(0xFF3B407A),
            exam = Color(0xFF24284A), exam2 = Color(0xFF30355E), examSoft = Color(0xFFECEDF5),
            lock = Color(0xFFE6E5EE), lockDark = Color(0xFFD1D0DD), lockInk = Color(0xFFA5A4B6),
            gridBorder = Color(0xFFE4C0B9), gridLine = Color(0xFFEDD5D0), gridPaper = Color(0xFFFFFDFA),
            scrim = Color(0x80101120),
            ai = Color(0xFF52589C), aiSoft = Color(0xFFECECF7),
            sunken = Color(0xFFF2F1F7), lineSubtle = Color(0xFFECEBF3), infoBorder = Color(0xFFCBCBE6),
        ),
    )

    val paper = Tokens(
        "paper",
        base.copy(
            brand = Color(0xFF1F5D45), brandDark = Color(0xFF174836), brandSoft = Color(0xFFE2EBE5), brandInk = Color(0xFF1F5D45),
            gold = Color(0xFFA8823A), goldDark = Color(0xFF8A6A2E), goldSoft = Color(0xFFF3EBD9), flame = Color(0xFFB3372B),
            blue = Color(0xFF4B5EA8), blueDark = Color(0xFF3A4A88), blueSoft = Color(0xFFE8EBF6),
            bg = Color(0xFFF4F1EA), card = Color(0xFFFBF9F4), ink = Color(0xFF1F2622), ink2 = Color(0xFF3B423D),
            muted = Color(0xFF6B6F68), line = Color(0xFFDDD6C7),
            ok = Color(0xFF2F6B4F), okDark = Color(0xFF1F5D45), okBg = Color(0xFFE2EBE5),
            bad = Color(0xFFB3372B), badDark = Color(0xFF8E2A21), badBg = Color(0xFFF5E2DD),
            seal = Color(0xFF2F6B4F), sealFail = Color(0xFFB3372B), lip = Color(0xFF174836),
            exam = Color(0xFF1E2F42),
            gridPaper = Color(0xFFFBF9F4),
            ai = Color(0xFF1F5D45), aiSoft = Color(0xFFE2EBE5),
            sunken = Color(0xFFEBE6DA), lineSubtle = Color(0xFFE5DFD2), infoBorder = Color(0xFFBFD3C7),
        ),
        sealStyle = SealStyle.CarvedInk,
    )

    val coral = Tokens(
        "coral",
        base.copy(
            brand = Color(0xFFFF5733), brandDark = Color(0xFFD43818), brandSoft = Color(0xFFFFF0EA), brandInk = Color(0xFFC23A1C),
            gold = Color(0xFFD99A2B), goldDark = Color(0xFFB67E1C), goldSoft = Color(0xFFFBF1DE), flame = Color(0xFFE85D2A),
            blue = Color(0xFF3E6FA8), blueDark = Color(0xFF2C5480), blueSoft = Color(0xFFE9F0F8),
            bg = Color(0xFFFFFBF8), card = Color(0xFFFFFFFF), ink = Color(0xFF2B201C), ink2 = Color(0xFF4A3A34),
            muted = Color(0xFF7D6A63), line = Color(0xFFF0E2DC),
            ok = Color(0xFF2E9E6B), okDark = Color(0xFF207D54), okBg = Color(0xFFE7F4EC),
            bad = Color(0xFFD6403A), badDark = Color(0xFFAE2E29), badBg = Color(0xFFFBEAE9),
            seal = Color(0xFF2E9E6B), sealFail = Color(0xFFD6403A), lip = Color(0xFFD43818),
            exam = Color(0xFF1E293B), exam2 = Color(0xFF2B3A52), examSoft = Color(0xFFECEFF4),
            lock = Color(0xFFF0E6E1), lockDark = Color(0xFFDCCDC6), lockInk = Color(0xFFB3A39B),
            gridBorder = Color(0xFFE6C0B8), gridLine = Color(0xFFEFD7D2), gridPaper = Color(0xFFFFFDFA),
            scrim = Color(0x80180D0A),
            ai = Color(0xFFFF5733), aiSoft = Color(0xFFFFF0EA),
            sunken = Color(0xFFFAF0EC), lineSubtle = Color(0xFFF5EAE5), infoBorder = Color(0xFFFFD2C2),
        ),
    )

    val tangerinePop: Tokens = PopBentoSkins.tangerinePop
    val matchaSoda: Tokens = PopBentoSkins.matchaSoda
    val berryCream: Tokens = PopBentoSkins.berryCream
    val terracottaClay: Tokens = PopBentoSkins.terracottaClay
    val neoInkLime: Tokens = PopBentoSkins.neoInkLime

    val dark = Tokens(
        DARK_SKIN_ID,
        base.copy(
            brand = Color(0xFF5C8BC2), brandDark = Color(0xFF3E6A99), brandSoft = Color(0xFF1B2A44), brandInk = Color(0xFFA9C6E7),
            gold = Color(0xFFE6B04C), goldDark = Color(0xFFC4932F), goldSoft = Color(0xFF332A1A), flame = Color(0xFFE0743A),
            blue = Color(0xFF6C9EE0), blueDark = Color(0xFF4B7BBE), blueSoft = Color(0xFF1B2A44),
            bg = Color(0xFF0F172A), card = Color(0xFF172033), ink = Color(0xFFEDF2FA), ink2 = Color(0xFFC3CDDD),
            muted = Color(0xFF8694AB), line = Color(0xFF2A3550),
            ok = Color(0xFF4CC38A), okDark = Color(0xFF2E9A68), okBg = Color(0xFF143126),
            bad = Color(0xFFE56B65), badDark = Color(0xFFC24942), badBg = Color(0xFF3A1E22),
            seal = Color(0xFF4CC38A), sealFail = Color(0xFFE56B65), lip = Color(0xFF3E6A99),
            exam = Color(0xFF0B1120), exam2 = Color(0xFF121B2E), examSoft = Color(0xFF18233A),
            lock = Color(0xFF1F2A40), lockDark = Color(0xFF172133), lockInk = Color(0xFF66758C),
            gridBorder = Color(0xFF5A3B46), gridLine = Color(0xFF3A3340), gridPaper = Color(0xFF141D2E),
            scrim = Color(0xB3050A14),
            ai = Color(0xFF5C8BC2), aiSoft = Color(0xFF1B2A44),
            sunken = Color(0xFF1E293B), lineSubtle = Color(0xFF1F2A40), infoBorder = Color(0xFF2E4565),
            warningBorder = Color(0xFF5A4620), successBorder = Color(0xFF1F543D), dangerBorder = Color(0xFF5C2B30),
        ),
    )

    val darkPop: Tokens = PopBentoSkins.darkPop

    val editorialSkins: List<Tokens> = listOf(porcelain, celadon, indigo, paper, coral)
    val popBentoSkins: List<Tokens> = PopBentoSkins.lightSkins

    /** 内置全部皮肤（10 套亮色 + 2 套家族暗色）。 */
    val all: List<Tokens> = editorialSkins + popBentoSkins + listOf(dark, darkPop)
    val default: Tokens = porcelain

    fun normalizeSkinId(id: String?): String? = if (id == null) null else LEGACY_SKIN_IDS[id] ?: id

    fun byId(id: String?): Tokens {
        val normalized = normalizeSkinId(id)
        return all.firstOrNull { it.skinId == normalized } ?: default
    }

    fun familyOf(skinId: String?): LearnerThemeFamily = byId(skinId).family

    fun defaultSkinForFamily(family: LearnerThemeFamily): Tokens =
        if (family == LearnerThemeFamily.PopBento) tangerinePop else porcelain

    /**
     * 生效皮肤 id：
     * - 浅色模式：用户所选亮色皮肤；
     * - 深色模式：按用户所选亮色皮肤所属家族联动——画报策展风用 `dark`（深青花暗夜），潮流色块风用 `dark-pop`（暗黑潮酷微块）。
     */
    fun effectiveSkinId(skinId: String?, darkMode: String?, systemDark: Boolean): String {
        val lightId = normalizeSkinId(skinId) ?: default.skinId
        val darkId = if (familyOf(lightId) == LearnerThemeFamily.PopBento) DARK_POP_SKIN_ID else DARK_SKIN_ID
        return when (darkMode) {
            DARK_MODE_DARK -> darkId
            DARK_MODE_LIGHT -> lightId
            else -> if (systemDark) darkId else lightId
        }
    }

    fun fromSpec(spec: SkinSpec, base: Tokens = default): Tokens? {
        var colors = base.colors
        var parsed = 0
        for ((key, raw) in spec.colors) {
            val color = parseHexColor(raw) ?: continue
            val next = colors.withColor(key.trim(), color) ?: continue
            colors = next
            parsed++
        }
        if (parsed == 0) return null
        val nextBento = if (base.family == LearnerThemeFamily.Editorial) {
            BentoTokens.editorialFrom(colors)
        } else {
            base.bento
        }
        return base.copy(skinId = spec.id, colors = colors, bento = nextBento)
    }

    fun resolve(
        id: String?,
        specs: List<SkinSpec>,
        darkMode: String? = null,
        systemDark: Boolean = false,
    ): Tokens {
        val effective = effectiveSkinId(id, darkMode, systemDark)
        return specs.firstOrNull { it.id == effective }?.let { fromSpec(it, base = byId(it.id)) } ?: byId(effective)
    }

    fun available(config: AppConfig): List<Pair<String, String?>> =
        config.skins.distinct().mapNotNull { id ->
            val norm = normalizeSkinId(id) ?: id
            when {
                all.any { it.skinId == norm } -> norm to null
                else -> config.skinThemes.firstOrNull { it.id == id }?.let { id to it.name.ifBlank { id } }
            }
        }.distinctBy { it.first }
}

private fun parseHexColor(raw: String): Color? {
    val text = raw.trim()
    if (!text.startsWith("#")) return null
    val hex = text.substring(1)
    if (hex.length != RGB_HEX_LENGTH && hex.length != ARGB_HEX_LENGTH) return null
    if (hex.any { it.digitToIntOrNull(16) == null }) return null
    val value = hex.toLong(16)
    val argb = if (hex.length == RGB_HEX_LENGTH) OPAQUE_ALPHA or value else value
    return Color(argb)
}

private fun Palette.withColor(key: String, color: Color): Palette? = when (key) {
    "brand" -> copy(brand = color)
    "brandDark" -> copy(brandDark = color)
    "brandSoft" -> copy(brandSoft = color)
    "brandInk" -> copy(brandInk = color)
    "gold" -> copy(gold = color)
    "goldDark" -> copy(goldDark = color)
    "goldSoft" -> copy(goldSoft = color)
    "flame" -> copy(flame = color)
    "blue" -> copy(blue = color)
    "blueDark" -> copy(blueDark = color)
    "blueSoft" -> copy(blueSoft = color)
    "bg" -> copy(bg = color)
    "card" -> copy(card = color)
    "ink" -> copy(ink = color)
    "ink2" -> copy(ink2 = color)
    "muted" -> copy(muted = color)
    "line" -> copy(line = color)
    "ok" -> copy(ok = color)
    "okDark" -> copy(okDark = color)
    "okBg" -> copy(okBg = color)
    "bad" -> copy(bad = color)
    "badDark" -> copy(badDark = color)
    "badBg" -> copy(badBg = color)
    "exam" -> copy(exam = color)
    "exam2" -> copy(exam2 = color)
    "examSoft" -> copy(examSoft = color)
    "lock" -> copy(lock = color)
    "lockDark" -> copy(lockDark = color)
    "lockInk" -> copy(lockInk = color)
    "gridBorder" -> copy(gridBorder = color)
    "gridLine" -> copy(gridLine = color)
    "gridPaper" -> copy(gridPaper = color)
    "onBrand" -> copy(onBrand = color)
    "scrim" -> copy(scrim = color)
    "ai" -> copy(ai = color)
    "aiSoft" -> copy(aiSoft = color)
    "shelf" -> copy(shelf = color)
    "coverRed" -> copy(coverRed = color)
    "coverGreen" -> copy(coverGreen = color)
    "coverInk" -> copy(coverInk = color)
    "coverOchre" -> copy(coverOchre = color)
    "onCover" -> copy(onCover = color)
    "sunken" -> copy(sunken = color)
    "lineSubtle" -> copy(lineSubtle = color)
    "infoBorder" -> copy(infoBorder = color)
    "warningBorder" -> copy(warningBorder = color)
    "successBorder" -> copy(successBorder = color)
    "dangerBorder" -> copy(dangerBorder = color)
    "seal" -> copy(seal = color)
    "sealFail" -> copy(sealFail = color)
    "lip" -> copy(lip = color)
    else -> null
}

private const val RGB_HEX_LENGTH = 6
private const val ARGB_HEX_LENGTH = 8
private const val OPAQUE_ALPHA = 0xFF000000L
