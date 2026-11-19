package com.echinese.core.data.ai

import com.echinese.core.model.LangCode
import com.echinese.core.model.ai.AiCorrection

/**
 * 情景对话里的常见错误纠正：缺量词、语序、名词谓语句缺「是」。
 * 只认演示词汇范围（HSK 1 的点餐 / 自我介绍），宁可少纠正，也不乱改学生的话。
 */
internal fun detectCorrection(text: String, lang: LangCode): AiCorrection? {
    val original = text.trim()
    if (original.isEmpty()) return null
    val l = lang.asAiLang()
    wordOrder(original, l)?.let { return it }
    measureWord(original, l)?.let { return it }
    missingShi(original, l)?.let { return it }
    return null
}

private val measures = listOf("杯", "碗", "份", "个", "瓶", "盘", "位", "本", "张", "只", "块", "些", "点")
private val verbs = listOf("要", "想", "喝", "吃", "来", "点", "买")

/** 名词 → 演示用的量词搭配。 */
private val measureFor = linkedMapOf(
    "茶" to "一杯", "咖啡" to "一杯", "水" to "一杯", "啤酒" to "一杯",
    "米饭" to "一碗", "面条" to "一碗", "菜" to "一份",
)

/** 「我茶要」→「我要一杯茶」。 */
private val objectOrder = Regex("(我|他|她)(茶|咖啡|水|啤酒|米饭|面条|菜)(要|想)(喝|吃)?")
/** 「我吃饭在饭馆」→「我在饭馆吃饭」。 */
private val placeOrder = Regex("(我|他|她)(吃饭|学习|工作)在(.+)")
private val numberThenNoun = Regex("([一二两三四五六七八九十]+)(茶|咖啡|水|啤酒|米饭|面条|菜)")
private val missingShiPattern = Regex("我(?!是)(印尼|中国|印度|马来西亚|新加坡|泰国|越南)人")

private fun wordOrder(text: String, l: AiLang): AiCorrection? {
    objectOrder.find(text)?.let { m ->
        val subject = m.groupValues[1]
        val noun = m.groupValues[2]
        val verb = m.groupValues[3]
        val action = m.groupValues[4]
        val corrected = "$subject$verb$action${measureFor[noun]}$noun"
        return AiCorrection(original = text, corrected = ensurePeriod(corrected), note = notes(l).order)
    }
    placeOrder.find(text)?.let { m ->
        val subject = m.groupValues[1]
        val action = m.groupValues[2]
        val place = m.groupValues[3].trim()
        return AiCorrection(original = text, corrected = ensurePeriod("${subject}在${place}${action}"), note = notes(l).order)
    }
    return null
}

private fun measureWord(text: String, l: AiLang): AiCorrection? {
    val noun = measureFor.keys.firstOrNull { text.contains(it) } ?: return null
    if (measures.any { text.contains(it) }) return null
    if (verbs.none { text.contains(it) }) return null
    val measure = measureFor[noun] ?: return null
    val number = numberThenNoun.find(text)
    val corrected = if (number != null) {
        text.replace(number.value, number.groupValues[1] + measure + noun)
    } else {
        text.replace(noun, measure + noun)
    }
    return AiCorrection(original = text, corrected = ensurePeriod(corrected), note = notes(l).measure)
}

private fun missingShi(text: String, l: AiLang): AiCorrection? {
    val match = missingShiPattern.find(text) ?: return null
    val country = match.groupValues[1]
    return AiCorrection(
        original = text,
        corrected = ensurePeriod(text.replace(match.value, "我是${country}人")),
        note = notes(l).shi,
    )
}

private fun ensurePeriod(text: String): String {
    val t = text.trim()
    return if (t.isEmpty() || t.last() in "。！？!?.") t else "$t。"
}

private data class CorrectionNotes(val measure: String, val order: String, val shi: String)

private fun notes(l: AiLang): CorrectionNotes = when (l) {
    AiLang.Id -> CorrectionNotes(
        measure = "Tambahkan kata penggolong sebelum kata benda (mis. 杯, 碗).",
        order = "Urutan kata: subjek + kata kerja + objek.",
        shi = "Tambahkan 是 sebelum kata benda.",
    )
    AiLang.En -> CorrectionNotes(
        measure = "Add a measure word before the noun (e.g. 杯, 碗).",
        order = "Word order: subject + verb + object.",
        shi = "Add 是 before the noun.",
    )
    AiLang.Zh -> CorrectionNotes(
        measure = "名词前要加量词，比如「杯」「碗」。",
        order = "语序是：主语 + 动词 + 宾语。",
        shi = "名词前要加「是」。",
    )
}
