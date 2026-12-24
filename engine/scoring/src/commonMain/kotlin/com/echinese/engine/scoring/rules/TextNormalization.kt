package com.echinese.engine.scoring.rules

/**
 * 文本归一化策略（与后端 `packages/edu/specs/src/common.ts` 的 normalizeTextValue 一致，docs/sop/24 第 3.3 节）：
 * - trim：去掉首尾空白；
 * - trim-lower：trim 后转小写（Unicode，不受系统语言影响）；
 * - trim-lower-stripPunct：再删掉 Unicode 标点（P）与符号（S），保留字母、数字、空白；
 * - collapse-space：trim 后把连续空白压成一个空格。
 *
 * 判分规则里没写 normalization（或写了不认识的值）时保持原样比较；这样本地演示内容的既有判分不变。
 */
internal enum class TextNormalization(val id: String) {
    Trim("trim"),
    TrimLower("trim-lower"),
    TrimLowerStripPunct("trim-lower-stripPunct"),
    CollapseSpace("collapse-space"),
    ;

    companion object {
        fun of(raw: String?): TextNormalization? = entries.firstOrNull { it.id == raw?.trim() }
    }
}

/** 按策略归一化（幂等；纯函数）。保留原有 4 种基础规则语义 100% 不变。 */
internal fun normalizeText(value: String, normalization: TextNormalization): String = when (normalization) {
    TextNormalization.Trim -> value.trimSpaces()
    TextNormalization.TrimLower -> value.trimSpaces().lowercase()
    TextNormalization.TrimLowerStripPunct -> value.trimSpaces().lowercase().filterNot { it.isPunctuationOrSymbol() }
    TextNormalization.CollapseSpace -> collapseSpaces(value.trimSpaces())
}

/**
 * 判分归一化配置（REQ-013）：支持原有 4 种基础策略、4 种独立中文策略，以及用 `+` / `,` 组合。
 * 当只配基础策略（[chinese] 为空）时，文本比较自动叠加 fullwidth_fold + zh_punct_fold；
 * 标准答案本身可判定为纯拼音时再自动叠加 pinyin_toneless + pinyin_numeric。
 */
internal data class NormalizationPlan(
    val base: TextNormalization? = null,
    val chinese: List<ChineseNormalization> = emptyList(),
) {
    companion object {
        fun parse(raw: String?): NormalizationPlan? {
            val trimmed = raw?.trim().orEmpty()
            if (trimmed.isEmpty()) return null
            TextNormalization.of(trimmed)?.let { return NormalizationPlan(base = it) }
            ChineseNormalization.of(trimmed)?.let { return NormalizationPlan(chinese = listOf(it)) }
            val tokens = trimmed.split('+', ',').map { it.trim() }.filter { it.isNotEmpty() }
            if (tokens.size <= 1) return null
            var base: TextNormalization? = null
            val extras = mutableListOf<ChineseNormalization>()
            for (token in tokens) {
                val b = TextNormalization.of(token)
                val c = ChineseNormalization.of(token)
                when {
                    b != null -> base = b
                    c != null -> if (c !in extras) extras += c
                    else -> return null
                }
            }
            return if (base != null || extras.isNotEmpty()) NormalizationPlan(base, extras) else null
        }
    }
}

/**
 * 文本输入判分比较（REQ-013）：
 * - 显式指定中文策略时严格按 [plan] 执行；
 * - 仅指定基础策略时，默认叠加全角与中文标点折叠，仅当标准答案本身为纯拼音时自动叠加拼音无调与数字标调归一化。
 */
internal fun textMatches(actual: String, expected: String, plan: NormalizationPlan): Boolean {
    if (plan.chinese.isNotEmpty()) {
        return applyExplicitPlan(actual, plan) == applyExplicitPlan(expected, plan)
    }
    val base = plan.base ?: return actual == expected
    val autoPinyin = isPurePinyin(expected)
    return applyDefaultPlan(actual, base, autoPinyin) == applyDefaultPlan(expected, base, autoPinyin)
}

private fun applyExplicitPlan(value: String, plan: NormalizationPlan): String {
    var result = value
    if (ChineseNormalization.FullwidthFold in plan.chinese) result = foldFullwidth(result)
    if (ChineseNormalization.ZhPunctFold in plan.chinese) result = foldZhPunct(result)
    plan.base?.let { result = normalizeText(result, it) }
    if (ChineseNormalization.PinyinToneless in plan.chinese) result = stripPinyinTones(result)
    if (ChineseNormalization.PinyinNumeric in plan.chinese) result = stripPinyinNumericTones(result)
    return result
}

private fun applyDefaultPlan(value: String, base: TextNormalization, autoPinyin: Boolean): String {
    val folded = foldZhPunct(foldFullwidth(value))
    val normalized = normalizeText(folded, base)
    if (!autoPinyin) return normalized
    val toneless = stripPinyinNumericTones(stripPinyinTones(normalized)).lowercase()
    return collapseSpaces(toneless.trimSpaces())
}

/** 后端 JS 的 trim 还会去掉 NBSP / BOM；Kotlin 的 isWhitespace 在部分平台上不含它们。 */
private fun Char.isSpace(): Boolean = isWhitespace() || this == '\u00A0' || this == '\uFEFF'

private fun String.trimSpaces(): String = trim { it.isSpace() }

private fun collapseSpaces(value: String): String = buildString {
    var pending = false
    for (char in value) {
        if (char.isSpace()) {
            pending = true
            continue
        }
        if (pending && isNotEmpty()) append(' ')
        pending = false
        append(char)
    }
}

/** Unicode 标点（P*）与符号（S*）。 */
private fun Char.isPunctuationOrSymbol(): Boolean = when (category) {
    CharCategory.DASH_PUNCTUATION,
    CharCategory.START_PUNCTUATION,
    CharCategory.END_PUNCTUATION,
    CharCategory.CONNECTOR_PUNCTUATION,
    CharCategory.OTHER_PUNCTUATION,
    CharCategory.INITIAL_QUOTE_PUNCTUATION,
    CharCategory.FINAL_QUOTE_PUNCTUATION,
    CharCategory.MATH_SYMBOL,
    CharCategory.CURRENCY_SYMBOL,
    CharCategory.MODIFIER_SYMBOL,
    CharCategory.OTHER_SYMBOL,
    -> true
    else -> false
}
