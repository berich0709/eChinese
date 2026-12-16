package com.echinese.interactions.objective.fillblank

import com.echinese.core.model.score.ScoreResult
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.contentOrNull

/** 一个空在检查后的标记；未检查或数据里没有标准答案时为 [None]。 */
internal enum class FillMark { None, Right, Wrong }

/**
 * 选词 / 打字填空的纯逻辑（不依赖 Compose，单测直接覆盖）。
 *
 * 作答按空序号存内容：点选空存候选词 id，打字空存学习者输入。包含填入、替换、取回、打字更新、
 * 自动跳到下一个点选空、候选区剩余词，以及从判分结果的 detail 里读标准答案和逐空对错。
 *
 * 池布局（本地演示题）：候选只能用一次，作答存 [FillBlankResponse.blanks]；
 * cloze 布局（后端填空）：共享词库候选可复用（同一候选能填给多个空），select 空只用自己的候选，
 * 示例空预填、不可操作、不计分，作答按空 id 存 [FillBlankResponse.byId]。
 */
internal object FillBlankLogic {
    /** 按 [FillBlankPayload.blankCount] 规整作答列表；缺失、空白字符串都当成未作答。 */
    fun blanks(payload: FillBlankPayload, response: FillBlankResponse?): List<String?> {
        if (!payload.isCloze) {
            return List(payload.blankCount) { index ->
                response?.blanks?.getOrNull(index)?.takeIf { it.isNotBlank() }
            }
        }
        val result = MutableList<String?>(payload.blankCount) { null }
        payload.blanks.forEach { blank ->
            val value = if (blank.example) blank.prefill else response?.byId?.get(blank.id)
            result[blank.index] = value?.takeIf { it.isNotBlank() }
        }
        return result
    }

    /** 第一道没填的点选空（点选才有「当前空」的概念）；全部填完或只有打字空返回 null。 */
    fun firstEmptyIndex(payload: FillBlankPayload, response: FillBlankResponse?): Int? {
        val filled = blanks(payload, response)
        return payload.choiceBlankIndices.firstOrNull { filled.getOrNull(it) == null }
    }

    /**
     * 在点选空里找 [from] 之后下一个要选中的空：先找它后面的空，再从头找；
     * 全部填完返回 null。这样从中间开始填也会自动跳到剩下的空。
     */
    fun nextEmptyIndex(payload: FillBlankPayload, response: FillBlankResponse?, from: Int): Int? {
        val filled = blanks(payload, response)
        val choices = payload.choiceBlankIndices
        val ordered = choices.filter { it > from } + choices.filter { it <= from }
        return ordered.firstOrNull { filled.getOrNull(it) == null }
    }

    /**
     * 把 [candidateId] 填进点选空 [blankIndex]。
     * 池布局：已有的词会被替换；这个词已经填在别的点选空里时原样返回，绝不产生重复作答。
     * cloze 布局：词库候选可复用（不限制别的空）；select 空只接受自己的候选；
     * 示例空、打字空、未知空、未知候选词都原样返回。
     */
    fun fill(
        current: FillBlankResponse?,
        payload: FillBlankPayload,
        blankIndex: Int,
        candidateId: String,
    ): FillBlankResponse? {
        val blank = payload.blankAt(blankIndex) ?: return current
        if (blank.example || blank.isInputMode) return current
        if (!accepts(payload, blank, candidateId)) return current
        if (payload.isCloze) {
            val id = blank.id ?: return current
            return FillBlankResponse(byId = (current?.byId ?: emptyMap()) + (id to candidateId))
        }
        val filled = blanks(payload, current).toMutableList()
        if (filled.indices.any { it != blankIndex && !payload.isInput(it) && filled[it] == candidateId }) {
            return current
        }
        filled[blankIndex] = candidateId
        return FillBlankResponse(filled)
    }

    /** 这个空能不能接受这个候选：词库空看词库，select 空看它自己的候选（池布局看公共候选）。 */
    private fun accepts(payload: FillBlankPayload, blank: FillSentenceBlank, candidateId: String): Boolean =
        when (blank.mode) {
            FillBlankMode.Bank -> payload.bank.any { it.id == candidateId }
            FillBlankMode.Select ->
                if (payload.isCloze) blank.candidates.any { it.id == candidateId }
                else payload.candidates.any { it.id == candidateId }
            FillBlankMode.Input -> false
        }

    /** 取回一个点选空里的词（cloze 的示例空、打字空原样返回）。 */
    fun clear(current: FillBlankResponse?, payload: FillBlankPayload, blankIndex: Int): FillBlankResponse? {
        val blank = payload.blankAt(blankIndex) ?: return current
        if (blank.example || blank.isInputMode) return current
        if (payload.isCloze) {
            val id = blank.id ?: return current
            return FillBlankResponse(byId = (current?.byId ?: emptyMap()) - id)
        }
        val filled = blanks(payload, current).toMutableList()
        filled[blankIndex] = null
        return FillBlankResponse(filled)
    }

    /** 更新一个打字空的文本；空文本按未作答处理。非打字空原样返回。 */
    fun setText(current: FillBlankResponse?, payload: FillBlankPayload, blankIndex: Int, text: String): FillBlankResponse? {
        val blank = payload.blankAt(blankIndex) ?: return current
        if (blank.example || !blank.isInputMode) return current
        val value = text.takeIf { it.isNotEmpty() }
        if (payload.isCloze) {
            val id = blank.id ?: return current
            val answers = (current?.byId ?: emptyMap()).toMutableMap()
            if (value == null) answers.remove(id) else answers[id] = value
            return FillBlankResponse(byId = answers)
        }
        val filled = blanks(payload, current).toMutableList()
        filled[blankIndex] = value
        return FillBlankResponse(filled)
    }

    /** 还留在候选区的词（含干扰项）。打字空里的文本不算用掉了候选词。只用于池布局。 */
    fun available(payload: FillBlankPayload, response: FillBlankResponse?): List<FillCandidate> {
        val used = blanks(payload, response)
            .filterIndexed { index, value -> value != null && !payload.isInput(index) }
            .filterNotNull()
            .toSet()
        return payload.candidates.filterNot { it.id in used }
    }

    /** cloze 词库候选的已用次数：只统计用户填进 bank 空的作答（示例空预填不计）。 */
    fun usedCounts(payload: FillBlankPayload, response: FillBlankResponse?): Map<String, Int> {
        if (!payload.isCloze) return emptyMap()
        val counts = LinkedHashMap<String, Int>()
        payload.blanks.forEach { blank ->
            if (blank.example || blank.mode != FillBlankMode.Bank) return@forEach
            val value = response?.byId?.get(blank.id)?.takeIf { it.isNotBlank() } ?: return@forEach
            counts[value] = (counts[value] ?: 0) + 1
        }
        return counts
    }

    /** 全部计分空都填满才产生可提交的作答；否则返回 null，让引擎禁用「检查」。示例空不要求作答。 */
    fun completeResponse(payload: FillBlankPayload, response: FillBlankResponse?): FillBlankResponse? {
        val filled = blanks(payload, response)
        if (payload.isCloze) {
            val graded = payload.gradedBlankIndices
            if (graded.isEmpty() || graded.any { filled.getOrNull(it).isNullOrBlank() }) return null
            val byId = LinkedHashMap<String, String>()
            for (index in graded) {
                val blank = payload.blankAt(index) ?: return null
                val id = blank.id ?: return null
                val value = filled.getOrNull(index) ?: return null
                byId[id] = value
            }
            return FillBlankResponse(byId = byId)
        }
        if (filled.isEmpty() || filled.any { it == null }) return null
        return FillBlankResponse(filled)
    }

    /**
     * 池布局：从 per_blank 结果的 detail.expected 里读每个空所有可接受的答案。
     * expected 形如 [["bei"], ["C", "D"]]；也兼容单个字符串的写法。
     */
    fun acceptedAnswers(result: ScoreResult?): List<Set<String>> {
        val expected = ((result as? ScoreResult.Graded)?.detail?.get("expected") as? JsonArray)
            ?: return emptyList()
        return expected.map { blank ->
            when (blank) {
                is JsonArray -> blank.mapNotNullTo(mutableSetOf()) { (it as? JsonPrimitive)?.contentOrNull }
                is JsonPrimitive -> setOfNotNull(blank.contentOrNull)
                else -> emptySet()
            }
        }
    }

    /**
     * 池布局：判分规则给的逐空对错（per_blank 的 detail.results）。
     * 归一化 / 数字比较由规则负责，界面按它标对错才和得分一致；没有这条 detail（旧数据）时返回空。
     */
    fun blankResults(result: ScoreResult?): List<Boolean?> {
        val results = ((result as? ScoreResult.Graded)?.detail?.get("results") as? JsonArray) ?: return emptyList()
        return results.map { (it as? JsonPrimitive)?.booleanOrNull }
    }

    /** cloze 布局：从 cloze 结果的 detail.expected.blanks 读每个计分空的标准答案（空 id → 答案值）。 */
    fun expectedById(result: ScoreResult?): Map<String, String> {
        val expected = ((result as? ScoreResult.Graded)?.detail?.get("expected") as? JsonObject) ?: return emptyMap()
        val blanks = expected["blanks"] as? JsonObject ?: return emptyMap()
        val resultMap = LinkedHashMap<String, String>()
        for ((blankId, value) in blanks) {
            val text = when (value) {
                is JsonPrimitive -> value.contentOrNull?.takeIf { it.isNotBlank() }
                is JsonArray -> (value.firstOrNull() as? JsonPrimitive)?.contentOrNull?.takeIf { it.isNotBlank() }
                else -> null
            }
            if (blankId.isNotBlank() && text != null) resultMap[blankId] = text
        }
        return resultMap
    }

    /** cloze 布局：从 cloze 结果的 detail.results.blanks 读每个计分空是否答对（空 id → 对错）。 */
    fun resultsById(result: ScoreResult?): Map<String, Boolean> {
        val results = ((result as? ScoreResult.Graded)?.detail?.get("results") as? JsonObject) ?: return emptyMap()
        val blanks = results["blanks"] as? JsonObject ?: return emptyMap()
        val resultMap = LinkedHashMap<String, Boolean>()
        for ((blankId, value) in blanks) {
            val ok = (value as? JsonPrimitive)?.booleanOrNull ?: continue
            if (blankId.isNotBlank()) resultMap[blankId] = ok
        }
        return resultMap
    }

    /** 检查后逐空标对错；有判分结果的逐空对错时优先用它。没有作答时保持 [FillMark.None]。 */
    fun mark(answer: String?, accepted: Set<String>, correct: Boolean? = null): FillMark = when {
        answer == null -> FillMark.None
        correct != null -> if (correct) FillMark.Right else FillMark.Wrong
        accepted.isEmpty() -> FillMark.None
        answer in accepted -> FillMark.Right
        else -> FillMark.Wrong
    }

    /**
     * cloze 布局的标准答案转文字：按空 id 取 detail.expected（{"blanks": {id: 答案}}），
     * 示例空用预填文字，select / bank 空把候选 id 换成词，按句子顺序拼回整句；
     * 拼不出句子时退回各计分空答案「、」连接。缺字段或候选找不到时返回 null。
     */
    fun clozeAnswerText(payload: FillBlankPayload, expected: JsonElement): String? {
        val blanks = (expected as? JsonObject)?.get("blanks") as? JsonObject ?: return null
        val displays = LinkedHashMap<Int, String>()
        val gradedAnswers = mutableListOf<String>()
        for (blank in payload.blanks) {
            if (blank.example) {
                displays[blank.index] = blank.prefill ?: return null
                continue
            }
            val id = blank.id ?: return null
            val raw = blanks[id]
            val answer = when (raw) {
                is JsonPrimitive -> raw.contentOrNull
                is JsonArray -> (raw.firstOrNull() as? JsonPrimitive)?.contentOrNull
                else -> null
            }?.takeIf { it.isNotBlank() } ?: return null
            val display = when (blank.mode) {
                FillBlankMode.Input -> answer
                FillBlankMode.Select, FillBlankMode.Bank -> payload.candidateById(answer)?.label ?: return null
            }
            displays[blank.index] = display
            gradedAnswers += display
        }
        if (gradedAnswers.isEmpty()) return null
        val fallback = gradedAnswers.joinToString("、")
        var filled = 0
        val sentence = buildString {
            payload.sentence.forEach { part ->
                when (part) {
                    is FillSentenceChar -> append(part.text)
                    is FillSentenceBlank -> {
                        append(displays[part.index] ?: return fallback)
                        filled++
                    }
                }
            }
        }
        return sentence.takeIf { it.isNotEmpty() && filled == payload.blankCount } ?: fallback
    }
}
