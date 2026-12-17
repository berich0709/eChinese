package com.echinese.core.data.learn

import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull

/**
 * 选择题选项的排版（XLG-FX-7）：按选项内容决定方块网格的列数或列表。
 *
 * - 所有选项都是纯文字（有文字、没有图片和音频），去掉标点和空白后每个选项都 ≤ 2 个字 → 3 列网格；
 * - 都 ≤ 4 个字 → 2 列网格；
 * - 其余（有句子 / 含图或音频 / 没有文字的选项）→ 列表，避免句子被方块折行、角标压字。
 *
 * 4 个字的完整句子（带句末标点）按句子走列表：它实际显示要占 5 个字宽，
 * 放进 2 列方块时右上角勾选框仍会压到最后一个字（本卡截图的那道多选题就是这种情况）。
 */
internal enum class ChoiceOptionLayout(val columns: Int) {
    Grid3(3),
    Grid2(2),
    List(0),
}

/**
 * 按适配后的插件选项 JSON（shape 同 [contentItemJson]）选排版，单选与多选共用。
 * 空列表视为列表（没有内容可排网格）；选项缺文字或带图片 / 音频都按列表处理。
 */
internal fun choiceOptionLayout(options: List<JsonObject>): ChoiceOptionLayout {
    if (options.isEmpty()) return ChoiceOptionLayout.List
    var maxLetters = 0
    for (option in options) {
        val text = (option["text"] as? JsonPrimitive)?.takeIf { it.isString }?.contentOrNull?.trim().orEmpty()
        if (text.isEmpty()) return ChoiceOptionLayout.List
        if (option["image"] != null || option["audio"] != null) return ChoiceOptionLayout.List
        val letters = text.count { it.isLetterOrDigit() }
        if (letters == 4 && endsWithSentenceMark(text)) return ChoiceOptionLayout.List
        if (letters > maxLetters) maxLetters = letters
    }
    return when {
        maxLetters <= 2 -> ChoiceOptionLayout.Grid3
        maxLetters <= 4 -> ChoiceOptionLayout.Grid2
        else -> ChoiceOptionLayout.List
    }
}

/** 句末标点：4 字 + 句末标点是句子而不是短词（见上方说明）。 */
private fun endsWithSentenceMark(text: String): Boolean = when (text.trimEnd().lastOrNull()) {
    '\u3002', '\uFF01', '\uFF1F', '!', '?', '.' -> true
    else -> false
}

/** single_choice payload 的 layout 值：沿用现有 grid2 / list，新增三列网格 grid3。 */
internal fun ChoiceOptionLayout.singleChoiceLayout(): String = when (this) {
    ChoiceOptionLayout.Grid3 -> "grid3"
    ChoiceOptionLayout.Grid2 -> "grid2"
    ChoiceOptionLayout.List -> "list"
}

/** multi_choice payload 的 layout 值：grid（配合 columns）或 list。 */
internal fun ChoiceOptionLayout.multiChoiceLayout(): String =
    if (this == ChoiceOptionLayout.List) "list" else "grid"
