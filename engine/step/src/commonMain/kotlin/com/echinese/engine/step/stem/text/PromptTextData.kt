package com.echinese.engine.step.stem.text

import com.echinese.core.model.EJson
import com.echinese.core.model.LangCode
import com.echinese.core.model.Langs
import com.echinese.core.model.LocalizedText
import com.echinese.core.model.content.MediaRef
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive

/**
 * text 题干数据：学习语言的一句原句（翻译 / 排序题要翻译的句子），可选整句朗读音频。
 * data：`{"text": {"id": "Saya mau semangkuk mi.", "en": "I want a bowl of noodles."}, "audio": {"url": "tts:..."}, "bubble": true}`
 *
 * [text] 是内容数据，跟随讲解语言；[bubble] 决定用说话气泡还是普通段落；[audio] 缺省时不显示喇叭。
 */
data class PromptTextData(
    val text: LocalizedText,
    val audio: MediaRef? = null,
    val bubble: Boolean = false,
) {
    /**
     * 取原句：讲解语言 → id → en。永远不取 zh：
     * 翻译 / 排序题的 zh 通常就是答案，显示出来题目就作废了。
     * 可用的取值都是空串时返回 null，由渲染器跳过这一块。
     */
    fun textFor(explainLang: LangCode): String? {
        if (explainLang != Langs.ZH) text.values[explainLang]?.displayOrNull()?.let { return it }
        text.values[Langs.ID]?.displayOrNull()?.let { return it }
        text.values[Langs.EN]?.displayOrNull()?.let { return it }
        return null
    }

    companion object {
        /**
         * 宽松解析：data.text 缺失 / 不是本地化对象 / 只有 zh 时返回 null（整块不渲染，页面不崩）。
         * audio 坏掉只丢音频，原句照常显示；bubble 不是布尔时按 false。
         */
        fun from(data: JsonObject): PromptTextData? {
            val textJson = data["text"] as? JsonObject ?: return null
            val text = runCatching { EJson.decodeFromJsonElement(LocalizedText.serializer(), textJson) }
                .getOrNull() ?: return null
            // 只有 zh（或全是空串）的内容没有可显示的原句，直接当作没有这一块。
            if (text.values.none { (lang, value) -> lang != Langs.ZH && value.isNotBlank() }) return null
            val audio = (data["audio"] as? JsonObject)?.let {
                runCatching { EJson.decodeFromJsonElement(MediaRef.serializer(), it) }.getOrNull()
            }?.takeIf { it.url.isNotBlank() }
            val bubble = (data["bubble"] as? JsonPrimitive)?.content?.toBooleanStrictOrNull() ?: false
            return PromptTextData(text = text, audio = audio, bubble = bubble)
        }
    }
}

/** 内容里的空串 / 纯空白不算一种语言有值。 */
private fun String.displayOrNull(): String? = trim().takeIf { it.isNotEmpty() }
