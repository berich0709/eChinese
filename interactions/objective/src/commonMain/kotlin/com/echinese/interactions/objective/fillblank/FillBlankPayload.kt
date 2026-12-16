package com.echinese.interactions.objective.fillblank

import com.echinese.core.model.LocalizedText
import com.echinese.core.model.play.MediaRef
import com.echinese.engine.step.api.PayloadException
import com.echinese.engine.step.kit.OptionMediaContent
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

/** 空位的作答方式：input 打字；select 从本空自己的候选里选；bank 从题级共享词库选。 */
enum class FillBlankMode { Input, Select, Bank }

/**
 * payload 布局：
 * - [Pool]：本地演示题的候选词池（候选只能用一次；payload 没有 layout 字段时就是它）；
 * - [Cloze]：后端 cloze 的共享词库 / 每空候选 / 示例空布局（layout = "cloze"）。
 */
enum class FillBlankLayout { Pool, Cloze }

/**
 * 句子里的一个空；[index] 是句子里的空序号，从 0 开始。
 * [input] 为 true（或 [mode] 是 Input）是打字作答的空；[inputMode] 为 number 时界面用数字键盘。
 * 后端 cloze 的空位还带：
 * - [id]：空 id（bl_…），作答按它编码 {blanks:{id:value}}；
 * - [mode]：input / select / bank；
 * - [example]：示例空（不计分、不编号、预填 [prefill]、不可操作）；
 * - [candidates]：select 空自己的候选（词库空不放这里，词库在 [FillBlankPayload.bank]）。
 */
data class FillSentenceBlank(
    val index: Int,
    val input: Boolean = false,
    val inputMode: String? = null,
    val id: String? = null,
    val mode: FillBlankMode = FillBlankMode.Select,
    val example: Boolean = false,
    val prefill: String? = null,
    val candidates: List<FillCandidate> = emptyList(),
) : FillSentencePart {
    /** 打字作答的空（旧载荷看 input 字段，cloze 载荷看 mode）。 */
    val isInputMode: Boolean get() = input || mode == FillBlankMode.Input
}

/** 候选词 / 词库项：id 用于判分；文字（可带拼音）+ 可选图片 + 可选音频来自后端 ContentItem。 */
data class FillCandidate(
    val id: String,
    val text: String? = null,
    val pinyin: String? = null,
    val image: MediaRef? = null,
    val imageAlt: String? = null,
    val alt: LocalizedText? = null,
    val audio: MediaRef? = null,
) {
    /** 空槽 / 标准答案转文字用的标签：文字优先，其次图片替代说明，最后 id。 */
    val label: String get() = text ?: imageAlt ?: alt?.values?.values?.firstOrNull() ?: id

    fun content(): OptionMediaContent =
        OptionMediaContent(text, pinyin, image, imageAlt, alt, audio)
}

/**
 * fill_blank payload：带空槽的句子、候选词和可选译文。
 * [blankCount] 是空的总数，作答按 0..blankCount-1 的顺序对应判分规则的每个空。
 * 池布局的 [candidates] 只服务点选空，候选不可复用；打字空不占候选词（全是打字空时可以为空）。
 * cloze 布局用 [bank]（题级共享词库，候选可复用）与每个 select 空自己的候选，池的 [candidates] 为空。
 */
data class FillBlankPayload(
    val sentence: List<FillSentencePart>,
    val candidates: List<FillCandidate>,
    val translation: LocalizedText? = null,
    val blankCount: Int,
    val layout: FillBlankLayout = FillBlankLayout.Pool,
    val bank: List<FillCandidate> = emptyList(),
) {
    val isCloze: Boolean get() = layout == FillBlankLayout.Cloze

    /** 句子里的空（按空序号排序）。 */
    val blanks: List<FillSentenceBlank> =
        sentence.filterIsInstance<FillSentenceBlank>().sortedBy { it.index }

    /** 打字作答的空序号（示例空不算；升序由使用方排序）。 */
    val inputBlankIndices: Set<Int> =
        blanks.filter { it.isInputMode && !it.example }.map { it.index }.toSet()

    /** 可点选的空序号（select / bank，示例空不算），按句子顺序。 */
    val choiceBlankIndices: List<Int> =
        blanks.filter { !it.example && !it.isInputMode }.map { it.index }

    /** 需要点选候选词的空数（池布局即需要填的点选空；cloze 布局含 select 与 bank）。 */
    val selectBlankCount: Int get() = choiceBlankIndices.size

    /** 计分空的序号（示例空不计分、不编号）。 */
    val gradedBlankIndices: List<Int> = blanks.filter { !it.example }.map { it.index }

    private val inputModes: Map<Int, String?> =
        blanks.filter { it.isInputMode && !it.example }.associate { it.index to it.inputMode }

    fun isInput(index: Int): Boolean = blankAt(index)?.isInputMode == true

    fun inputModeOf(index: Int): String? = inputModes[index]

    fun blankAt(index: Int): FillSentenceBlank? = blanks.firstOrNull { it.index == index }

    /** 空序号在计分空里的第几个（1 起）；示例空不编号，返回 0。 */
    fun gradedOrdinalOf(index: Int): Int {
        val blank = blankAt(index) ?: return 0
        if (blank.example) return 0
        return blanks.count { !it.example && it.index <= index }
    }

    /** 按 id 查候选（池的候选、共享词库、某个 select 空的候选）的展示内容。 */
    fun candidateById(id: String): FillCandidate? =
        candidates.firstOrNull { it.id == id }
            ?: bank.firstOrNull { it.id == id }
            ?: blanks.firstNotNullOfOrNull { blank -> blank.candidates.firstOrNull { it.id == id } }
}

/**
 * 作答：池布局用 [blanks]（按空序号，0..blankCount-1）；cloze 布局用 [byId]（空 id → 作答值，只含已填的计分空）。
 * 编码成 {"blanks": [……]} 或 {"blanks": {id: ……}}；空位没有作答时插件不上报，引擎据此禁用「检查」。
 */
data class FillBlankResponse(
    val blanks: List<String?> = emptyList(),
    val byId: Map<String, String> = emptyMap(),
)

/**
 * 解析 payload。数据不合法时抛 [PayloadException]，由引擎走降级链。
 * 空序号必须连续（0..n-1），否则作答列表和判分答案对不上。
 * 池布局：候选词不得少于点选空数；全是打字空时可以不写 candidates。
 * cloze 布局：空必须有 id、mode；select 空必须有自己的候选；示例空必须有预填文字；至少一个非示例空。
 */
internal fun decodeFillBlank(payload: JsonObject): FillBlankPayload {
    val layout = (payload["layout"] as? JsonPrimitive)?.contentOrNull?.trim()
    return when (layout) {
        null, "", "pool" -> decodePool(payload)
        "cloze" -> decodeCloze(payload)
        else -> throw PayloadException("unsupported layout: $layout")
    }
}

private fun decodePool(payload: JsonObject): FillBlankPayload {
    val rawSentence = payload["sentence"] as? JsonArray ?: throw PayloadException("missing sentence")
    if (rawSentence.isEmpty()) throw PayloadException("empty sentence")
    val sentence = rawSentence.mapIndexed { index, element -> decodePoolPart(element, index) }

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

private fun decodePoolPart(element: JsonElement, index: Int): FillSentencePart {
    val json = element as? JsonObject ?: throw PayloadException("sentence[$index] is not an object")
    val blank = (json["blank"] as? JsonPrimitive)?.intOrNull
    if (blank == null) return decodeChar(json, index)
    if (blank < 0) throw PayloadException("sentence[$index] has negative blank index")
    val input = (json["input"] as? JsonPrimitive)?.booleanOrNull ?: false
    val inputMode = (json["inputMode"] as? JsonPrimitive)?.contentOrNull
        ?.trim()
        ?.takeIf { it == "number" || it == "text" }
    return FillSentenceBlank(
        index = blank,
        input = input,
        inputMode = inputMode,
        mode = if (input) FillBlankMode.Input else FillBlankMode.Select,
    )
}

private fun decodeChar(json: JsonObject, index: Int): FillSentenceChar {
    val text = (json["c"] as? JsonPrimitive)?.contentOrNull?.takeIf { it.isNotEmpty() }
        ?: throw PayloadException("sentence[$index] missing c")
    return FillSentenceChar(
        text = text,
        pinyin = (json["pinyin"] as? JsonPrimitive)?.contentOrNull?.trim()?.takeIf { it.isNotEmpty() },
        isNew = (json["isNew"] as? JsonPrimitive)?.booleanOrNull ?: false,
    )
}

private fun decodeCloze(payload: JsonObject): FillBlankPayload {
    val bank = decodeCandidates(payload["bank"])
    val rawSentence = payload["sentence"] as? JsonArray ?: throw PayloadException("missing sentence")
    if (rawSentence.isEmpty()) throw PayloadException("empty sentence")
    val sentence = rawSentence.mapIndexed { index, element -> decodeClozePart(element, index) }

    val blanks = sentence.filterIsInstance<FillSentenceBlank>()
    if (blanks.isEmpty()) throw PayloadException("need at least 1 blank")
    val indices = blanks.map { it.index }
    if (indices.distinct().size != indices.size) throw PayloadException("duplicate blank index")
    if (indices.toSet() != (0 until indices.size).toSet()) {
        throw PayloadException("blank indices must be 0..${indices.size - 1}")
    }
    val ids = blanks.map { it.id }
    if (ids.any { it == null }) throw PayloadException("blank missing id")
    if (ids.filterNotNull().distinct().size != ids.size) throw PayloadException("duplicate blank id")
    if (blanks.none { !it.example }) throw PayloadException("no graded blanks")
    if (blanks.any { !it.example && it.mode == FillBlankMode.Bank } && bank.isEmpty()) {
        throw PayloadException("missing bank")
    }

    return FillBlankPayload(
        sentence = sentence,
        candidates = emptyList(),
        translation = decodeTranslation(payload["translation"]),
        blankCount = blanks.size,
        layout = FillBlankLayout.Cloze,
        bank = bank,
    )
}

private fun decodeClozePart(element: JsonElement, index: Int): FillSentencePart {
    val json = element as? JsonObject ?: throw PayloadException("sentence[$index] is not an object")
    val blank = (json["blank"] as? JsonPrimitive)?.intOrNull ?: return decodeChar(json, index)
    if (blank < 0) throw PayloadException("sentence[$index] has negative blank index")
    val mode = when ((json["mode"] as? JsonPrimitive)?.contentOrNull?.trim()) {
        "input" -> FillBlankMode.Input
        "select" -> FillBlankMode.Select
        "bank" -> FillBlankMode.Bank
        else -> throw PayloadException("sentence[$index] has unknown mode")
    }
    val id = (json["id"] as? JsonPrimitive)?.contentOrNull?.trim()?.takeIf { it.isNotEmpty() }
        ?: throw PayloadException("sentence[$index] missing blank id")
    val example = (json["example"] as? JsonPrimitive)?.booleanOrNull ?: false
    val prefill = (json["prefill"] as? JsonPrimitive)?.contentOrNull?.takeIf { it.isNotEmpty() }
    if (example && prefill == null) throw PayloadException("sentence[$index] example missing prefill")
    val candidates = if (mode == FillBlankMode.Select) {
        val list = decodeCandidates(json["candidates"])
        if (list.isEmpty()) throw PayloadException("sentence[$index] select needs candidates")
        list
    } else {
        emptyList()
    }
    return FillSentenceBlank(
        index = blank,
        input = mode == FillBlankMode.Input,
        inputMode = null,
        id = id,
        mode = mode,
        example = example,
        prefill = prefill,
        candidates = candidates,
    )
}

/** 候选词 / 词库；没写（或空数组）表示没有候选。类型不对仍然算坏数据。 */
private fun decodeCandidates(element: JsonElement?): List<FillCandidate> {
    if (element == null) return emptyList()
    val array = element as? JsonArray ?: throw PayloadException("candidates is not an array")
    if (array.isEmpty()) return emptyList()
    val candidates = array.mapIndexed { index, item ->
        val json = item as? JsonObject ?: throw PayloadException("candidate $index is not an object")
        val id = (json["id"] as? JsonPrimitive)?.contentOrNull?.takeIf { it.isNotBlank() }
            ?: throw PayloadException("candidate $index missing id")
        val content = OptionMediaContent.from(json)
        if (content.isEmpty) throw PayloadException("candidate $index missing content")
        FillCandidate(
            id = id,
            text = content.text,
            pinyin = content.pinyin,
            image = content.image,
            imageAlt = content.imageAlt,
            alt = content.alt,
            audio = content.audio,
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
