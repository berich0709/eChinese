package com.echinese.engine.step.stem.text

import com.echinese.core.model.EJson
import com.echinese.core.model.LocalizedText
import com.echinese.engine.step.kit.PinyinTextRules
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.contentOrNull

/** 拼音显示三档：全部 / 仅生字 / 不显示。未知值按「仅生字」降级（宿主默认值）。 */
enum class PinyinMode(val value: String) {
    All("all"),
    NewWords("new_words"),
    Off("off"),
    ;

    companion object {
        fun from(raw: String?): PinyinMode = entries.firstOrNull { it.value == raw } ?: NewWords
    }
}

/** 题目给的显示尺寸（原型 .rc 与 .stem-word）。未知值按普通句子处理。 */
enum class HanziTextSize {
    /** 例句、短文内的小号排版（汉字 18sp）。 */
    Small,
    Normal,
    Large,
    ;

    companion object {
        fun from(raw: String?): HanziTextSize = when (raw) {
            "large" -> Large
            "small" -> Small
            else -> Normal
        }
    }
}

/**
 * 题干里的一个字。标点由字符本身判断（没有字母/数字），不依赖数据里是否给了 pinyin。
 * data：{"c": "热", "pinyin": "rè", "isNew": true}
 */
data class HanziTextChar(
    val text: String,
    val pinyin: String? = null,
    val isNew: Boolean = false,
) {
    val isPunctuation: Boolean = text.isNotEmpty() && text.none { it.isLetterOrDigit() }
}

/**
 * hanzi_text 题干数据：逐字 + 拼音 + 生字标记，可选译文和放大尺寸。
 * 解析永远是宽松的：坏掉的单个字丢弃，缺 pinyin 的字照常显示，未知 size 回退普通尺寸。
 */
data class HanziTextData(
    val chars: List<HanziTextChar>,
    val translation: LocalizedText? = null,
    val size: HanziTextSize = HanziTextSize.Normal,
) {
    companion object {
        /** 无法解析出任何字时返回 null，由渲染器直接跳过这一块（不崩页面）。 */
        fun from(data: JsonObject): HanziTextData? {
            val array = data["chars"] as? JsonArray ?: return null
            val chars = array.mapNotNull(::parseChar)
            if (chars.isEmpty()) return null
            val translation = (data["translation"] as? JsonObject)?.let {
                runCatching { EJson.decodeFromJsonElement(LocalizedText.serializer(), it) }.getOrNull()
            }
            val size = HanziTextSize.from((data["size"] as? JsonPrimitive)?.contentOrNull)
            return HanziTextData(chars, translation, size)
        }

        private fun parseChar(element: JsonElement): HanziTextChar? {
            // 兼容极简数据：chars: ["我", "想"]；数字等非字符串元素丢弃。
            if (element is JsonPrimitive) {
                if (!element.isString) return null
                val text = element.contentOrNull?.takeIf { it.isNotEmpty() } ?: return null
                return HanziTextChar(text)
            }
            val obj = element as? JsonObject ?: return null
            val text = (obj["c"] as? JsonPrimitive)?.contentOrNull?.takeIf { it.isNotEmpty() } ?: return null
            val pinyin = (obj["pinyin"] as? JsonPrimitive)?.contentOrNull?.trim()?.takeIf { it.isNotEmpty() }
            val isNew = (obj["isNew"] as? JsonPrimitive)?.booleanOrNull ?: false
            return HanziTextChar(text = text, pinyin = pinyin, isNew = isNew)
        }
    }
}

/** 这个字在当前档位下是否显示拼音；生字/非生字由 [PinyinMode.NewWords] 过滤。 */
internal fun pinyinFor(char: HanziTextChar, mode: PinyinMode): String? = when {
    char.isPunctuation -> null
    mode == PinyinMode.Off -> null
    mode == PinyinMode.NewWords && !char.isNew -> null
    // 规范第 4 节：拼音全小写（句首、人名也小写）。
    else -> PinyinTextRules.display(char.pinyin)
}

/**
 * 这个字是否占用拼音行：标点在汉字基线上，不占；off 档整行不占。
 * 非生字在 new_words 档仍保留空行，保证汉字基线对齐（原型 .rc）。
 */
internal fun reservesPinyinLine(char: HanziTextChar, mode: PinyinMode): Boolean =
    !char.isPunctuation && mode != PinyinMode.Off
