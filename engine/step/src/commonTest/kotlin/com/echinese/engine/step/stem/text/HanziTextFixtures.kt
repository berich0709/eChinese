package com.echinese.engine.step.stem.text

import com.echinese.core.model.EJson
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonObject

/** 与 core/model/src/commonTest/resources/stems/hanzi_text.json 同构的示例数据。 */
internal object HanziTextFixtures {
    const val SENTENCE_JSON = """
        {
          "chars": [
            { "c": "我", "pinyin": "wǒ" },
            { "c": "想", "pinyin": "xiǎng" },
            { "c": "喝", "pinyin": "hē" },
            { "c": "一", "pinyin": "yì" },
            { "c": "杯", "pinyin": "bēi" },
            { "c": "热", "pinyin": "rè", "isNew": true },
            { "c": "茶", "pinyin": "chá" },
            { "c": "。" }
          ],
          "translation": {
            "id": "Saya mau minum secangkir teh panas.",
            "en": "I want a cup of hot tea.",
            "zh": "我想喝一杯热茶。"
          }
        }
    """

    fun data(): HanziTextData = requireNotNull(HanziTextData.from(objectOf(SENTENCE_JSON)))

    fun objectOf(json: String): JsonObject = EJson.parseToJsonElement(json).jsonObject
}
