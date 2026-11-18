package com.echinese.engine.step.stem.passage

import com.echinese.core.model.EJson
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonObject

/** 与 core/model/src/commonTest/resources/stems/passage.json 同构的示例短文（3 句，每句带音频）。 */
internal object PassageFixtures {
    const val SAMPLE_JSON = """
        {
          "sentences": [
            {
              "chars": [
                { "c": "今", "pinyin": "jīn" },
                { "c": "天", "pinyin": "tiān" },
                { "c": "是", "pinyin": "shì" },
                { "c": "星", "pinyin": "xīng" },
                { "c": "期", "pinyin": "qī" },
                { "c": "六", "pinyin": "liù" },
                { "c": "。" }
              ],
              "audio": { "url": "media/audio/passage-1-s1.m4a" }
            },
            {
              "chars": [
                { "c": "小", "pinyin": "xiǎo" },
                { "c": "明", "pinyin": "míng" },
                { "c": "和", "pinyin": "hé" },
                { "c": "妈", "pinyin": "mā" },
                { "c": "妈", "pinyin": "ma" },
                { "c": "一", "pinyin": "yì" },
                { "c": "起", "pinyin": "qǐ" },
                { "c": "去", "pinyin": "qù" },
                { "c": "饭", "pinyin": "fàn" },
                { "c": "馆", "pinyin": "guǎn" },
                { "c": "吃", "pinyin": "chī" },
                { "c": "饭", "pinyin": "fàn" },
                { "c": "。" }
              ],
              "audio": { "url": "media/audio/passage-1-s2.m4a" }
            },
            {
              "chars": [
                { "c": "妈", "pinyin": "mā" },
                { "c": "妈", "pinyin": "ma" },
                { "c": "要", "pinyin": "yào" },
                { "c": "了", "pinyin": "le" },
                { "c": "一", "pinyin": "yì" },
                { "c": "杯", "pinyin": "bēi" },
                { "c": "茶", "pinyin": "chá" },
                { "c": "。" }
              ],
              "audio": { "url": "media/audio/passage-1-s3.m4a" }
            }
          ]
        }
    """


    /** 与原型 #s-l-passage 相同的四句短文，用于截图观察连续排版和换行。 */
    const val SHOT_JSON = """
        {
          "sentences": [
            {
              "chars": [
                { "c": "今", "pinyin": "jīn" }, { "c": "天", "pinyin": "tiān" },
                { "c": "是", "pinyin": "shì" }, { "c": "星", "pinyin": "xīng" },
                { "c": "期", "pinyin": "qī" }, { "c": "六", "pinyin": "liù" }, { "c": "。" }
              ]
            },
            {
              "chars": [
                { "c": "小", "pinyin": "xiǎo" }, { "c": "明", "pinyin": "míng" },
                { "c": "和", "pinyin": "hé" }, { "c": "妈", "pinyin": "mā" },
                { "c": "妈", "pinyin": "ma" }, { "c": "一", "pinyin": "yì" },
                { "c": "起", "pinyin": "qǐ" }, { "c": "去", "pinyin": "qù" },
                { "c": "饭", "pinyin": "fàn" }, { "c": "馆", "pinyin": "guǎn" },
                { "c": "吃", "pinyin": "chī" }, { "c": "饭", "pinyin": "fàn" }, { "c": "。" }
              ]
            },
            {
              "chars": [
                { "c": "小", "pinyin": "xiǎo" }, { "c": "明", "pinyin": "míng" },
                { "c": "要", "pinyin": "yào" }, { "c": "了", "pinyin": "le" },
                { "c": "一", "pinyin": "yì" }, { "c": "碗", "pinyin": "wǎn" },
                { "c": "面", "pinyin": "miàn" }, { "c": "条", "pinyin": "tiáo" },
                { "c": "，" }, { "c": "妈", "pinyin": "mā" }, { "c": "妈", "pinyin": "ma" },
                { "c": "要", "pinyin": "yào" }, { "c": "了", "pinyin": "le" },
                { "c": "一", "pinyin": "yì" }, { "c": "杯", "pinyin": "bēi" },
                { "c": "茶", "pinyin": "chá" }, { "c": "。" }
              ]
            },
            {
              "chars": [
                { "c": "面", "pinyin": "miàn" }, { "c": "条", "pinyin": "tiáo" },
                { "c": "很", "pinyin": "hěn" }, { "c": "好", "pinyin": "hǎo" },
                { "c": "吃", "pinyin": "chī" }, { "c": "，" }, { "c": "可", "pinyin": "kě" },
                { "c": "是", "pinyin": "shì" }, { "c": "有", "pinyin": "yǒu" },
                { "c": "一", "pinyin": "yì" }, { "c": "点", "pinyin": "diǎn" },
                { "c": "儿", "pinyin": "r" }, { "c": "贵", "pinyin": "guì" }, { "c": "。" }
              ]
            }
          ]
        }
    """

    /** 单句、带音频，用于点字 / 点句的单点断言。 */
    const val AUDIO_JSON = """
        {
          "sentences": [
            {
              "chars": [
                { "c": "今", "pinyin": "jīn" },
                { "c": "天", "pinyin": "tiān" },
                { "c": "。", "isNew": false }
              ],
              "audio": { "url": "media/audio/passage-1-s1.m4a", "hash": "abc" }
            }
          ]
        }
    """

    /** 单句、无音频：显示不受影响，只是不能朗读。 */
    const val NO_AUDIO_JSON = """
        {
          "sentences": [
            { "chars": [{ "c": "今", "pinyin": "jīn" }, { "c": "。" }] }
          ]
        }
    """

    fun data(json: String = SAMPLE_JSON): PassageData =
        requireNotNull(PassageData.from(objectOf(json)))

    fun objectOf(json: String): JsonObject = EJson.parseToJsonElement(json).jsonObject
}
