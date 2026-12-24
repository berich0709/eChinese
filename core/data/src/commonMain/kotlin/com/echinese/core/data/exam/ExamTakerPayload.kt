package com.echinese.core.data.exam

import com.echinese.core.data.learn.ComponentInstance
import com.echinese.core.data.learn.optionText
import com.echinese.core.data.learn.string
import com.echinese.core.model.LangCode
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull

/*
 * 考生包（exam-taker 投影）的组件 payload 不带答案字段（correctOptionIds / correctOrder / correctCandidateId /
 * acceptedAnswers …），而课程的组件适配器（LearnComponentAdapters，只调用不修改）缺答案时会跳过该题。
 * 这里在调用适配器前补上「占位答案」，转换完再把判分 spec 丢掉（正式考试由服务端判分，本机不判）。
 * 占位答案只用于通过适配器的必填检查，不会出现在界面上，也不会上报。
 */

private const val PLACEHOLDER_TEXT = "_"

/** 给考生包组件补占位答案；已有答案（例题、示例行 / 示例空）保持不变。 */
internal fun withPlaceholderAnswers(component: ComponentInstance): ComponentInstance {
    val payload = component.payload
    val filled = when (component.type) {
        "choice" -> choicePlaceholder(payload)
        "match" -> matchPlaceholder(payload)
        "order" -> orderPlaceholder(payload)
        "cloze" -> clozePlaceholder(payload)
        "input" -> inputPlaceholder(payload)
        else -> payload
    }
    return if (filled === payload) component else component.copy(payload = filled)
}

private fun JsonObject.ids(key: String): List<String> =
    (this[key] as? JsonArray).orEmpty().mapNotNull { (it as? JsonObject)?.string("id") }

private fun JsonObject.hasNonEmptyArray(key: String): Boolean = (this[key] as? JsonArray)?.isNotEmpty() == true

private fun choicePlaceholder(payload: JsonObject): JsonObject {
    if (payload.hasNonEmptyArray("correctOptionIds")) return payload
    val first = payload.ids("options").firstOrNull() ?: return payload
    return JsonObject(payload + ("correctOptionIds" to JsonArray(listOf(JsonPrimitive(first)))))
}

private fun matchPlaceholder(payload: JsonObject): JsonObject {
    val first = payload.ids("candidates").firstOrNull() ?: return payload
    val rows = payload["rows"] as? JsonArray ?: return payload
    val filled = rows.map { element ->
        val row = element as? JsonObject ?: return@map element
        if (row.string("correctCandidateId") != null) row else JsonObject(row + ("correctCandidateId" to JsonPrimitive(first)))
    }
    return JsonObject(payload + ("rows" to JsonArray(filled)))
}

private fun orderPlaceholder(payload: JsonObject): JsonObject {
    if (payload.hasNonEmptyArray("correctOrder")) return payload
    val ids = payload.ids("tokens")
    if (ids.isEmpty()) return payload
    return JsonObject(payload + ("correctOrder" to JsonArray(ids.map(::JsonPrimitive))))
}

private fun clozePlaceholder(payload: JsonObject): JsonObject {
    val blanks = payload["blanks"] as? JsonArray ?: return payload
    val firstBank = payload.ids("bank").firstOrNull()
    val filled = blanks.map { element ->
        val blank = element as? JsonObject ?: return@map element
        when (blank.string("mode")) {
            "input" -> if (blank.hasNonEmptyArray("acceptedAnswers")) {
                blank
            } else {
                JsonObject(blank + ("acceptedAnswers" to JsonArray(listOf(JsonPrimitive(PLACEHOLDER_TEXT)))))
            }
            "select" -> blank.withCorrect(blank.ids("candidates").firstOrNull())
            "bank" -> blank.withCorrect(firstBank)
            else -> blank
        }
    }
    return JsonObject(payload + ("blanks" to JsonArray(filled)))
}

private fun JsonObject.withCorrect(id: String?): JsonObject =
    if (string("correctOptionId") != null || id == null) this else JsonObject(this + ("correctOptionId" to JsonPrimitive(id)))

private fun inputPlaceholder(payload: JsonObject): JsonObject {
    if (payload.hasNonEmptyArray("acceptedAnswers")) return payload
    return JsonObject(payload + ("acceptedAnswers" to JsonArray(listOf(JsonPrimitive(PLACEHOLDER_TEXT)))))
}

private val TRUE_WORDS = setOf("正确", "对", "是", "true", "correct", "benar", "betul")
private val FALSE_WORDS = setOf("错误", "错", "不对", "否", "false", "incorrect", "salah", "tidak")

/**
 * 判断题（choice binary）两个选项里哪一个是「对」：与 LearnChoiceAdapter 同一规则
 * （按文案词表识别，认不出时按后端编辑器的标准顺序「正确」在前）。返回 (对的选项 id, 错的选项 id)。
 */
internal fun binaryOptionIds(payload: JsonObject, lang: LangCode): Pair<String, String>? {
    val options = (payload["options"] as? JsonArray).orEmpty().mapNotNull { it as? JsonObject }
    if (options.size != 2) return null
    val ids = options.map { it.string("id") ?: return null }
    val language = payload.string("optionsLanguage") ?: "source"
    val texts = options.map { optionText(it, language, lang)?.trim().orEmpty().lowercase() }
    val trueIndex = when {
        texts[0] in TRUE_WORDS -> 0
        texts[1] in TRUE_WORDS -> 1
        texts[0] in FALSE_WORDS -> 1
        texts[1] in FALSE_WORDS -> 0
        else -> 0
    }
    return ids[trueIndex] to ids[1 - trueIndex]
}

/** 判断题本地作答（布尔）对应的后端选项 id。 */
internal fun binaryAnswerId(ids: Pair<String, String>, value: Boolean): String = if (value) ids.first else ids.second

/** 后端选项 id 是否是「对」那一项。 */
internal fun binaryValueOf(ids: Pair<String, String>, optionId: String): Boolean? = when (optionId) {
    ids.first -> true
    ids.second -> false
    else -> null
}

internal fun JsonPrimitive.booleanValue(): Boolean? = booleanOrNull
