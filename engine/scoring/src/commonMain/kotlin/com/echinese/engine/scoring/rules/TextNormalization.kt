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

/** 按策略归一化（幂等；纯函数）。 */
internal fun normalizeText(value: String, normalization: TextNormalization): String = when (normalization) {
    TextNormalization.Trim -> value.trimSpaces()
    TextNormalization.TrimLower -> value.trimSpaces().lowercase()
    TextNormalization.TrimLowerStripPunct -> value.trimSpaces().lowercase().filterNot { it.isPunctuationOrSymbol() }
    TextNormalization.CollapseSpace -> collapseSpaces(value.trimSpaces())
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
