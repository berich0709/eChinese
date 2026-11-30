package com.echinese.core.designsystem.tokens

import androidx.compose.ui.graphics.Color
import com.echinese.core.model.config.AppConfig
import com.echinese.core.model.config.SkinSpec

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

    /**
     * 纸墨（产品设计 v1 的皮肤，docs/sop/19 第 02 节；A-1 补齐文案后由 Claude 设为默认）：米白纸底、墨绿为主色、朱红只做标记（错误、印章、当前）、
     * 金色只用于书签和「下一步」、AI 蓝紫只用于 AI。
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
            gridPaper = Color(0xFFFBF9F4),
        ),
    )
    val jade = Tokens("jade", base)
    val sky = Tokens("sky", base.copy(brand = Color(0xFF2F6FED), brandDark = Color(0xFF1E51C2), brandSoft = Color(0xFFE5EDFE), brandInk = Color(0xFF1D4FB8)))
    val batik = Tokens("batik", base.copy(brand = Color(0xFFD9473F), brandDark = Color(0xFFA9302A), brandSoft = Color(0xFFFCE8E6), brandInk = Color(0xFFA3312B)))

    val all: List<Tokens> = listOf(paper, jade, sky, batik)
    val default: Tokens = jade

    fun byId(id: String?): Tokens = all.firstOrNull { it.skinId == id } ?: default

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
     * 当前生效的皮肤：服务端有同 id 的定义就用它（可覆盖内置；覆盖内置时以该内置皮肤为底），否则回退内置 / 默认皮肤。
     * 定义在但颜色全解析失败时同样回退。
     */
    fun resolve(id: String?, specs: List<SkinSpec>): Tokens =
        specs.firstOrNull { it.id == id }?.let { fromSpec(it, base = byId(it.id)) } ?: byId(id)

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
    else -> null
}

private const val RGB_HEX_LENGTH = 6
private const val ARGB_HEX_LENGTH = 8
private const val OPAQUE_ALPHA = 0xFF000000L
