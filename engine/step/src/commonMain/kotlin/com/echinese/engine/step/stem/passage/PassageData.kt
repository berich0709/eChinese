package com.echinese.engine.step.stem.passage

import com.echinese.core.model.EJson
import com.echinese.core.model.content.MediaRef
import com.echinese.engine.step.stem.text.HanziTextChar
import com.echinese.engine.step.stem.text.HanziTextData
import com.echinese.engine.step.stem.text.PinyinMode
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject

/**
 * 短文里的一句：逐字排版数据 + 可选的整句朗读音频。
 * 音频与词卡例句的 [com.echinese.core.model.content.Example.audio] 同构：
 * `{"chars": [...], "audio": {"url": "media/audio/..."}}`。
 */
data class PassageSentence(
    val chars: List<HanziTextChar>,
    val audio: MediaRef? = null,
)

/**
 * passage 题干数据：一篇短文由若干句组成，每句复用 T-01 的逐字数据。
 * data：`{"sentences": [{"chars": [...], "audio": {"url": "..."}}]}`
 *
 * 解析永远宽松：坏掉的句子单独丢弃；一句都解析不出来时返回 null，由渲染器跳过整块。
 * 没有 audio 的句子照常显示，只是不响应朗读点击。
 */
data class PassageData(val sentences: List<PassageSentence>) {
    companion object {
        fun from(data: JsonObject): PassageData? {
            val array = data["sentences"] as? JsonArray ?: return null
            val sentences = array.mapNotNull(::parseSentence)
            return if (sentences.isEmpty()) null else PassageData(sentences)
        }

        private fun parseSentence(element: JsonElement): PassageSentence? {
            val obj = element as? JsonObject ?: return null
            // 句子内部就是 T-01 的 hanzi_text 数据，直接复用它的宽松解析（缺 pinyin 不影响显示）。
            val chars = HanziTextData.from(obj)?.chars ?: return null
            val audio = (obj["audio"] as? JsonObject)?.let {
                runCatching { EJson.decodeFromJsonElement(MediaRef.serializer(), it) }.getOrNull()
            }?.takeIf { it.url.isNotBlank() }
            return PassageSentence(chars = chars, audio = audio)
        }
    }
}

/** 短文拼音开关的初始状态：宿主设置为 off 时收起，其余档位先展开（与原型 #s-l-passage 一致，可临时关闭）。 */
internal fun initialPinyinOn(hostDisplay: String): Boolean = PinyinMode.from(hostDisplay) != PinyinMode.Off

/**
 * 短文的拼音开关只有两档，但宿主还有 all / new_words / off 三档：
 * 打开时沿用宿主的档位；宿主本身是 off 时，临时打开按全部显示，避免出现「开关打开却看不到拼音」。
 */
internal fun pinyinModeFor(showPinyin: Boolean, hostDisplay: String): PinyinMode {
    if (!showPinyin) return PinyinMode.Off
    val hostMode = PinyinMode.from(hostDisplay)
    return if (hostMode == PinyinMode.Off) PinyinMode.All else hostMode
}
