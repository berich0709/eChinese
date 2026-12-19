package com.echinese.interactions.objective.fillblank

/** 开引号 / 开括号：跟后面的字一起换行，不能落在行尾。 */
private const val OpeningPunctuation = "“‘（(《〈「『【["

private val FillSentenceChar.isOpeningPunctuation: Boolean
    get() = text.firstOrNull()?.let { it in OpeningPunctuation } == true

/**
 * 填空句子的换行单位（避头尾）：非开标点并入前一个字 / 空位，开标点并入后一个字；
 * 这样 FlowRow 换行时标点不会落在行首，也不会把前一个字的拼音丢在上一行。
 * 句子开头就是标点（没有前一个字可带）时保留原样，由排版自然处理。
 */
internal fun fillSentenceWrapUnits(parts: List<FillSentencePart>): List<List<FillSentencePart>> {
    val units = mutableListOf<MutableList<FillSentencePart>>()
    val pendingOpening = mutableListOf<FillSentencePart>()
    for (part in parts) {
        when {
            part is FillSentenceChar && part.isOpeningPunctuation -> pendingOpening += part
            part is FillSentenceChar && part.isPunctuation && pendingOpening.isEmpty() && units.isNotEmpty() ->
                units.last() += part
            else -> {
                units += (pendingOpening + part).toMutableList()
                pendingOpening.clear()
            }
        }
    }
    if (pendingOpening.isNotEmpty()) units += pendingOpening
    return units
}
