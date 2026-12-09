package com.echinese.interactions.objective.fillblank

import com.echinese.core.model.LocalizedText
import com.echinese.engine.step.api.PayloadException
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.intOrNull

/** 句子里的一段内容：汉字或空槽。 */
sealed interface FillSentencePart

/** 句子里的一个字（标点也算一个字）。拼音和生字标记来自题目数据。 */
data class FillSentenceChar(
    val text: String,
    val pinyin: String? = null,
    val isNew: Boolean = false,
) : FillSentencePart

/**
 * 句子里的一个空；[index] 是 per_blank 判分里的空序号，从 0 开始。
 * [input] 为 true 是打字作答的空（后端 cloze 的 input 空、input 组件的单空形态）：
 * 作答存学习者的文本，候选词区不放词；[inputMode] 为 number 时界面用数字键盘。
 */
data class FillSentenceBlank(
    val index: Int,
    val input: Boolean = false,
    val inputMode: String? = null,
) : FillSentencePart

/** 候选词：id 用于判分，text/pinyin 是展示内容。 */
data class FillCandidate(
    val id: String,
    val text: String,
    val pinyin: String? = null,
)

/**
 * fill_blank payload：带空槽的句子、候选词和可选译文。
 * [blankCount] 是空的总数，作答按 0..blankCount-1 的顺序对应 per_blank 的每个空。
 * [candidates] 只服务点选空；打字空不占候选词（全是打字空时可以为空）。
 */
data class FillBlankPayload(
    val sentence: List<FillSentencePart>,
    val candidates: List<FillCandidate>,
    val translation: LocalizedText? = null,
    val blankCount: Int,
) {
    /** 打字作答的空序号（升序由使用方排序）。 */
    val inputBlankIndices: Set<Int> =
        sentence.filterIsInstance<FillSentenceBlank>().filter { it.input }.map { it.index }.toSet()

    /** 需要点选候选词的空数。 */
    val selectBlankCount: Int get() = blankCount - inputBlankIndices.size

    private val inputModes: Map<Int, String?> =
        sentence.filterIsInstance<FillSentenceBlank>().filter { it.input }.associate { it.index to it.inputMode }

    fun isInput(index: Int): Boolean = index in inputBlankIndices

    fun inputModeOf(index: Int): String? = inputModes[index]
}

/** 作答：每个空填的候选词 id（点选空）或文本（打字空）；没有填的空是 null。编码为 {"blanks": [...]}。 */
data class FillBlankResponse(val blanks: List<String?>)

/**
 * 解析 payload。数据不合法时抛 [PayloadException]，由引擎走降级链。
 * 空序号必须连续（0..n-1），否则作答列表和判分答案对不上。
 * 候选词只服务点选空：不得少于点选空数；全是打字空时可以不写 candidates。
 */
internal fun decodeFillBlank(payload: JsonObject): FillBlankPayload {
    val rawSentence = payload["sentence"] as? JsonArray ?: throw PayloadException("missing sentence")
    if (rawSentence.isEmpty()) throw PayloadException("empty sentence")
    val sentence = rawSentence.mapIndexed { index, element -> decodeSentencePart(element, index) }

    val blankIndices = sentence.filterIsInstance<FillSentenceBlank>().map { it.index }
    if (blankIndices.isEmpty()) throw PayloadException("need at least 1 blank")
    if (blankIndices.distinct().size != blankIndices.size) throw PayloadException("duplicate blank index")
    if (blankIndices.toSet() != (0 until blankIndices.size).toSet()) {
        throw PayloadException("blank indices must be 0..${blankIndices.size - 1}")
    }

    val inputCount = sentence.filterIsInstance<FillSentenceBlank>().count { it.input }
    val candidates = decodeCandidates(payload["candidates"])
    if (candidates.size < blankIndices.size - inputCount) {
        throw PayloadException("need at least ${blankIndices.size - inputCount} candidates")
    }

    return FillBlankPayload(
        sentence = sentence,
        candidates = candidates,
        translation = decodeTranslation(payload["translation"]),
        blankCount = blankIndices.size,
    )
}

private fun decodeSentencePart(element: JsonElement, index: Int): FillSentencePart {
    val json = element as? JsonObject ?: throw PayloadException("sentence[$index] is not an object")
    val blank = (json["blank"] as? JsonPrimitive)?.intOrNull
    if (blank != null) {
        if (blank < 0) throw PayloadException("sentence[$index] has negative blank index")
        val input = (json["input"] as? JsonPrimitive)?.booleanOrNull ?: false
        val inputMode = (json["inputMode"] as? JsonPrimitive)?.contentOrNull
            ?.trim()
            ?.takeIf { it == "number" || it == "text" }
        return FillSentenceBlank(blank, input = input, inputMode = inputMode)
    }
    val text = (json["c"] as? JsonPrimitive)?.contentOrNull?.takeIf { it.isNotEmpty() }
        ?: throw PayloadException("sentence[$index] missing c")
    return FillSentenceChar(
        text = text,
        pinyin = (json["pinyin"] as? JsonPrimitive)?.contentOrNull?.trim()?.takeIf { it.isNotEmpty() },
        isNew = (json["isNew"] as? JsonPrimitive)?.booleanOrNull ?: false,
    )
}

/** 候选词区；没写（或空数组）表示没有点选空。类型不对仍然算坏数据。 */
private fun decodeCandidates(element: JsonElement?): List<FillCandidate> {
    if (element == null) return emptyList()
    val array = element as? JsonArray ?: throw PayloadException("candidates is not an array")
    if (array.isEmpty()) return emptyList()
    val candidates = array.mapIndexed { index, item ->
        val json = item as? JsonObject ?: throw PayloadException("candidate $index is not an object")
        val id = (json["id"] as? JsonPrimitive)?.contentOrNull?.takeIf { it.isNotBlank() }
            ?: throw PayloadException("candidate $index missing id")
        val text = (json["text"] as? JsonPrimitive)?.contentOrNull?.takeIf { it.isNotEmpty() }
            ?: throw PayloadException("candidate $index missing text")
        FillCandidate(
            id = id,
            text = text,
            pinyin = (json["pinyin"] as? JsonPrimitive)?.contentOrNull?.trim()?.takeIf { it.isNotEmpty() },
        )
    }
    if (candidates.distinctBy { it.id }.size != candidates.size) throw PayloadException("duplicate candidate id")
    return candidates
}

/** 译文是内容数据（跟随讲解语言），缺字段或类型不对时按没有译文处理。 */
private fun decodeTranslation(element: JsonElement?): LocalizedText? {
    val json = element as? JsonObject ?: return null
    val values = json.mapNotNull { (lang, value) ->
        (value as? JsonPrimitive)?.contentOrNull?.takeIf { it.isNotBlank() }?.let { lang to it }
    }.toMap()
    return values.takeIf { it.isNotEmpty() }?.let(::LocalizedText)
}
