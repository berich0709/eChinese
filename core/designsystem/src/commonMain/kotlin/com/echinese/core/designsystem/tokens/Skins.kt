package com.echinese.core.designsystem.tokens

import androidx.compose.ui.graphics.Color
import com.echinese.core.model.config.AppConfig
import com.echinese.core.model.config.SkinSpec

/**
 * 内置皮肤（规范第 5 节）：景德青花（默认）、宋瓷霁青、暮山紫靛、暖宣纸墨、活力珊瑚橘 5 套亮色皮肤，
 * 以及独立于亮色皮肤的深青花暗夜（由深色模式开关切换，不在可选亮色皮肤列表里）。
 * 每套皮肤带印章风格 [Tokens.sealStyle]；状态语义色固定：绿 = 正确 / 完成，红 = 错误，
 * 琥珀金 = 部分得分 / 提示 / 计时警示。
 */
object Skins {
    /** 深色模式（UserSettings.darkMode）的三种取值：跟随系统 / 浅色 / 深色。 */
    const val DARK_MODE_SYSTEM: String = "system"
    const val DARK_MODE_LIGHT: String = "light"
    const val DARK_MODE_DARK: String = "dark"

    /** 独立暗色皮肤的 id（不在可选亮色皮肤列表里）。 */
    const val DARK_SKIN_ID: String = "dark"

    /** 已下线的旧皮肤 id（jade / sky / batik）→ 景德青花。 */
    private val LEGACY_SKIN_IDS: Map<String, String> = mapOf(
        "jade" to "porcelain",
        "sky" to "porcelain",
        "batik" to "porcelain",
    )

    /**
     * 结构色底：AI、书架、封面、书写格等各皮肤没单独指定的通用颜色沿用这一份；
     * 主色、文字中性色、状态色与考场色由每套皮肤覆盖。
     */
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

    /**
     * 景德青花（默认，规范第 5 节「景德青花 × 哑光鎏金」）：主色 #2E5382、立体底边 #1F3B5F、
     * 浅底 #EEF3F9、温瓷白画布 #F9F8F5、点缀金 #D9922B、考场深色 #1B2A41。
     * 未给的色按主色同色相推：card 为瓷白 #FFFFFF；ink / ink2 / muted / line 为低饱和青灰蓝
     * （#1B2430 / #3D4654 / #6C7584 / #E4E7EC）；ok 绿 #2E9C6B、bad 红 #D94B43、gold 琥珀 #D9922B；
     * seal 默认取 ok、sealFail 默认取 bad、lip 默认取 brandDark；印章风格 jade-gold。
     */
    val porcelain = Tokens(
        "porcelain",
        base.copy(
            brand = Color(0xFF2E5382), brandDark = Color(0xFF1F3B5F), brandSoft = Color(0xFFEEF3F9), brandInk = Color(0xFF24456E),
            gold = Color(0xFFD9922B), goldDark = Color(0xFFB5751C), goldSoft = Color(0xFFFBF0DD), flame = Color(0xFFC25A2E),
            blue = Color(0xFF3E6DA8), blueDark = Color(0xFF2C537F), blueSoft = Color(0xFFE9EFF7),
            bg = Color(0xFFF9F8F5), card = Color(0xFFFFFFFF), ink = Color(0xFF1B2430), ink2 = Color(0xFF3D4654),
            muted = Color(0xFF6C7584), line = Color(0xFFE4E7EC),
            ok = Color(0xFF2E9C6B), okDark = Color(0xFF217E55), okBg = Color(0xFFE6F4EC),
            bad = Color(0xFFD94B43), badDark = Color(0xFFB3352F), badBg = Color(0xFFFBEAE8),
            seal = Color(0xFF2E9C6B), sealFail = Color(0xFFD94B43), lip = Color(0xFF1F3B5F),
            exam = Color(0xFF1B2A41), exam2 = Color(0xFF24395A), examSoft = Color(0xFFEDF1F7),
            lock = Color(0xFFE7EAEF), lockDark = Color(0xFFD2D7DF), lockInk = Color(0xFFA6AEBB),
            gridBorder = Color(0xFFE6BDB8), gridLine = Color(0xFFEFD3CF), gridPaper = Color(0xFFFFFDFA),
            scrim = Color(0x80101820),
        ),
    )

    /**
     * 宋瓷霁青（可选皮肤 1，宋瓷护眼）：主色 #2C6975、立体底边 #1E4D57、柔玉白画布 #F9FAF8、考场深色 #1A333B。
     * 未给的色按主色同色相推：card 为玉白 #FFFFFF；ink / ink2 / muted / line 为低饱和青灰
     * （#18262A / #36474C / #64767B / #DFE8E6）；gold 琥珀金 #CE9A35、ok 绿 #3D9A6E、bad 红 #C94C43；
     * seal 默认取 ok、sealFail 默认取 bad、lip 默认取 brandDark；印章风格 jade-gold。
     */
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
        ),
    )

    /**
     * 暮山紫靛（可选皮肤 2，莫兰迪书卷）：主色 #52589C、立体底边 #3B407A、柔暖白画布 #FAF9F7、考场深色 #24284A。
     * 未给的色按主色同色相推：card 为暖白 #FFFFFF；ink / ink2 / muted / line 为低饱和靛灰
     * （#1F2033 / #3C3E52 / #6A6C7F / #E4E3EC）；gold 琥珀金 #CE9632、ok 绿 #3A9A6A、bad 红 #CC4A4A；
     * seal 默认取 ok、sealFail 默认取 bad、lip 默认取 brandDark；印章风格 jade-gold。
     */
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
        ),
    )

    /**
     * 暖宣纸墨（可选皮肤 3，东方文创，沿用原 paper 配色）：主色 #1F5D45、立体底边 #174836、暖宣底 #F4F1EA。
     * 考场深色改为规范给的 #1E2F42；未给的色沿用原纸墨：card #FBF9F4、ink #1F2622、muted #6B6F68、line #DDD6C7。
     * 墨绿 ok 保留、朱红 bad 只用于错误（规范第 5 节）；印章风格为金石拓印 [SealStyle.CarvedInk]。
     */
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
        ),
        sealStyle = SealStyle.CarvedInk,
    )

    /**
     * 活力珊瑚橘（可选皮肤 4，年轻活力）：主色 #FF5733、立体底边 #D43818、晴白画布 #FFFBF8、考场深色 #1E293B。
     * 未给的色按主色同色相推：card 为晴白 #FFFFFF；ink / ink2 / muted / line 为低饱和暖灰
     * （#2B201C / #4A3A34 / #7D6A63 / #F0E2DC）；gold 琥珀金 #D99A2B、ok 绿 #2E9E6B、bad 红 #D6403A；
     * seal 默认取 ok、sealFail 默认取 bad、lip 默认取 brandDark；印章风格 jade-gold。
     */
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
        ),
    )

    /**
     * 深青花暗夜（独立暗色，由深色模式开关切换，不在可选亮色皮肤列表里）：
     * 画布 #0F172A、主色 #5C8BC2、考场深底 #0B1120。
     * 未给的色按主色反向推：card #172033；ink / ink2 / muted / line 反转成浅色文字
     * （#EDF2FA / #C3CDDD / #8694AB / #2A3550）；ok 绿 #4CC38A、bad 红 #E56B65、gold 琥珀 #E6B04C；
     * seal 默认取 ok、sealFail 默认取 bad、lip 默认取 brandDark；印章风格 jade-gold。
     */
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
            ai = Color(0xFF7C8FD6), aiSoft = Color(0xFF202A47),
        ),
    )

    /** 内置皮肤（亮色在前，独立暗色在后）；可选亮色皮肤由 AppConfig.skins 决定，默认不含 dark。 */
    val all: List<Tokens> = listOf(porcelain, celadon, indigo, paper, coral, dark)
    val default: Tokens = porcelain

    /** 旧 id jade / sky / batik 映射到 porcelain；其它 id 原样返回。 */
    private fun normalizeId(id: String?): String? = if (id == null) null else LEGACY_SKIN_IDS[id] ?: id

    fun byId(id: String?): Tokens {
        val normalized = normalizeId(id)
        return all.firstOrNull { it.skinId == normalized } ?: default
    }

    /**
     * 生效皮肤 id：深色模式打开（`dark`）→ dark；关闭（`light`）→ 用户选的亮色皮肤；
     * 跟随系统（`system`，默认）→ 系统深色时 dark，否则用户选的亮色皮肤。
     * 未知的深色模式值按跟随系统处理；旧皮肤 id 映射到 porcelain。
     */
    fun effectiveSkinId(skinId: String?, darkMode: String?, systemDark: Boolean): String {
        val lightId = normalizeId(skinId) ?: default.skinId
        return when (darkMode) {
            DARK_MODE_DARK -> DARK_SKIN_ID
            DARK_MODE_LIGHT -> lightId
            else -> if (systemDark) DARK_SKIN_ID else lightId
        }
    }

    /**
     * 服务端皮肤定义 → Tokens（需求池 13）。[colors] 的键是 [Palette] 字段名，值是 `#RRGGBB` /
     * `#AARRGGBB`；没给的字段沿用 [base]，不认识的键和解析不了的值直接跳过。
     * 一个颜色都解析不出来时返回 null（调用方回退内置 / 默认皮肤）。
     */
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
        return base.copy(skinId = spec.id, colors = colors)
    }

    /**
     * 当前生效的皮肤：深色模式打开用 dark，关闭用用户选的亮色皮肤，跟随系统时看 [systemDark]；
     * 服务端有同 id 的定义就用它（可覆盖内置；覆盖内置时以该内置皮肤为底），否则回退内置 / 默认皮肤。
     * 定义在但颜色全解析失败时同样回退。
     */
    fun resolve(
        id: String?,
        specs: List<SkinSpec>,
        darkMode: String? = null,
        systemDark: Boolean = false,
    ): Tokens {
        val effective = effectiveSkinId(id, darkMode, systemDark)
        return specs.firstOrNull { it.id == effective }?.let { fromSpec(it, base = byId(it.id)) } ?: byId(effective)
    }

    /**
     * 设置页可选的皮肤（按 [AppConfig.skins] 的顺序）：
     * - 内置皮肤：显示名为 null，界面用文案键 `profile.skin.<id>`；
     * - 服务端皮肤：显示名为 [SkinSpec.name]，空时用 id；
     * - `config.skins` 里既不是内置、也没有对应 SkinSpec 的 id 忽略。
     */
    fun available(config: AppConfig): List<Pair<String, String?>> =
        config.skins.distinct().mapNotNull { id ->
            when {
                all.any { it.skinId == id } -> id to null
                else -> config.skinThemes.firstOrNull { it.id == id }?.let { id to it.name.ifBlank { id } }
            }
        }
}

/** `#RRGGBB`（不透明）/ `#AARRGGBB`（带 alpha）；其它格式返回 null。 */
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

/** 按 [Palette] 字段名替换一个颜色；不认识的键返回 null。 */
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
    "seal" -> copy(seal = color)
    "sealFail" -> copy(sealFail = color)
    "lip" -> copy(lip = color)
    else -> null
}

private const val RGB_HEX_LENGTH = 6
private const val ARGB_HEX_LENGTH = 8
private const val OPAQUE_ALPHA = 0xFF000000L
