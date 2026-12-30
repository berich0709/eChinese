package com.echinese.core.model

import kotlinx.serialization.KSerializer
import kotlinx.serialization.Serializable
import kotlinx.serialization.builtins.MapSerializer
import kotlinx.serialization.builtins.serializer
import kotlinx.serialization.descriptors.SerialDescriptor
import kotlinx.serialization.encoding.Decoder
import kotlinx.serialization.encoding.Encoder

/** 语言代码（id / en / zh / 以后的 vi、th…）。用字符串而不是枚举：增加语言不改代码。 */
typealias LangCode = String

object Langs {
    const val ID: LangCode = "id"
    const val EN: LangCode = "en"
    const val ZH: LangCode = "zh"
    /** 缺少某种语言时的回退顺序：先印尼语，再英语。 */
    val FALLBACK: List<LangCode> = listOf(ID, EN)
}

/**
 * 多语言文本，JSON 形如 {"id": "...", "en": "...", "zh": "..."}。
 * 用于内容里需要翻译的部分（释义、解析、课程标题）——跟随「讲解语言」；
 * 界面文案不用它，界面文案走 core:designsystem 的文案包。
 */
@Serializable(with = LocalizedTextSerializer::class)
data class LocalizedText(val values: Map<LangCode, String>) {
    /** 取指定语言（自动双向兼容 zh ↔ zh-Hans/zh-CN、id ↔ in）；缺失时按 [Langs.FALLBACK] 回退，再退到任意一种。 */
    operator fun get(lang: LangCode): String {
        values[lang]?.takeIf { it.isNotBlank() }?.let { return it }
        val lower = lang.lowercase()
        val alias = when {
            lower == "zh" || lower.startsWith("zh-") || lower.startsWith("zh_") ->
                values["zh"]?.takeIf { it.isNotBlank() }
                    ?: values["zh-Hans"]?.takeIf { it.isNotBlank() }
                    ?: values["zh-CN"]?.takeIf { it.isNotBlank() }
                    ?: values.entries.firstOrNull { it.key.lowercase().startsWith("zh") && it.value.isNotBlank() }?.value
            lower == "id" || lower == "in" || lower.startsWith("id-") ->
                values["id"]?.takeIf { it.isNotBlank() } ?: values["in"]?.takeIf { it.isNotBlank() }
            lower == "en" || lower.startsWith("en-") ->
                values["en"]?.takeIf { it.isNotBlank() }
                    ?: values.entries.firstOrNull { it.key.lowercase().startsWith("en") && it.value.isNotBlank() }?.value
            else -> null
        }
        if (!alias.isNullOrBlank()) return alias
        return Langs.FALLBACK.firstNotNullOfOrNull { values[it]?.takeIf { v -> v.isNotBlank() } }
            ?: values.values.firstOrNull { it.isNotBlank() }
            ?: values[lang].orEmpty()
    }

    companion object {
        val Empty = LocalizedText(emptyMap())
        fun of(vararg pairs: Pair<LangCode, String>) = LocalizedText(pairs.toMap())
    }
}

object LocalizedTextSerializer : KSerializer<LocalizedText> {
    private val map = MapSerializer(String.serializer(), String.serializer())
    override val descriptor: SerialDescriptor = map.descriptor
    override fun deserialize(decoder: Decoder) = LocalizedText(map.deserialize(decoder))
    override fun serialize(encoder: Encoder, value: LocalizedText) = map.serialize(encoder, value.values)
}
