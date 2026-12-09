package com.echinese.core.data.learn

/*
 * 填空题干 `{{blankId}}` 占位符的手工扫描（与后端 splitClozeText 同一语法）。
 *
 * 不用正则：安卓的 ICU 正则不接受未配对的 `}`，CT-3 的 `\{\{([^{}]+)}}` 在桌面 JVM 上合法，
 * 真机上抛 PatternSyntaxException（CT-5 真机闪退）。这里按 `{{` 与 `}}` 手工切分，规则：
 * - `{{` 与 `}}` 之间至少一个字符、且不含 `{` / `}`，命中则是一个空位，id 去掉首尾空白；
 * - 未闭合的 `{{`、空的 `{{}}`、id 里带大括号的，一律当普通文字留在题干里，不抛异常；
 * - 空题干返回空列表。
 */
internal sealed interface ClozeStemPart {
    /** 两个空位之间的普通文字；相邻空位之间不会产生空串段落。 */
    data class Text(val value: String) : ClozeStemPart

    /** 一个 `{{blankId}}` 空位；[id] 已去掉首尾空白。 */
    data class Blank(val id: String) : ClozeStemPart
}

/** 题干 → 文字段与空位交替的列表；各段拼起来等于原题干。 */
internal fun clozeStemParts(stem: String): List<ClozeStemPart> {
    if (stem.isEmpty()) return emptyList()
    val parts = mutableListOf<ClozeStemPart>()
    var textStart = 0
    var cursor = 0
    while (cursor < stem.length - 1) {
        val open = stem.indexOf("{{", cursor)
        if (open < 0) break
        var close = open + 2
        while (close < stem.length && stem[close] != '{' && stem[close] != '}') close++
        // 空内容（`{{}}`）、未闭合、或 id 里带大括号的都不算空位，从 open + 1 继续找下一个 `{{`。
        val paired = close > open + 2 &&
            close + 1 < stem.length &&
            stem[close] == '}' &&
            stem[close + 1] == '}'
        if (!paired) {
            cursor = open + 1
            continue
        }
        if (open > textStart) parts += ClozeStemPart.Text(stem.substring(textStart, open))
        parts += ClozeStemPart.Blank(stem.substring(open + 2, close).trim())
        textStart = close + 2
        cursor = textStart
    }
    if (textStart < stem.length) parts += ClozeStemPart.Text(stem.substring(textStart))
    return parts
}
