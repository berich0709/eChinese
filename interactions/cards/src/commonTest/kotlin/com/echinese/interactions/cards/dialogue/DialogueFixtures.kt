package com.echinese.interactions.cards.dialogue

import com.echinese.core.model.course.Material
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.add
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put

/**
 * 课文 S1 的测试数据：与原型 #repos-L01-S1 / #repos-P09 的「在饭馆」对话同构，
 * payload 是 repos 的 Material JSON（kind = dialogue，lines[{speaker, sentence}]）。
 * 测试只用这份 Mock，不联网。
 */
object DialogueFixtures {
    fun localized(id: String, en: String, zh: String): JsonObject = buildJsonObject {
        put("id", id)
        put("en", en)
        put("zh", zh)
    }

    fun char(c: String, pinyin: String? = null, pointId: String? = null): JsonObject = buildJsonObject {
        put("c", c)
        if (pinyin != null) put("pinyin", pinyin)
        if (pointId != null) put("pointId", pointId)
    }

    fun line(
        speaker: JsonObject,
        sentenceText: String,
        translation: JsonObject,
        chars: List<JsonObject>,
        audio: String? = null,
    ): JsonObject = buildJsonObject {
        put("speaker", speaker)
        put(
            "sentence",
            buildJsonObject {
                put("text", sentenceText)
                put("chars", buildJsonArray { chars.forEach { add(it) } })
                put("translation", translation)
                if (audio != null) {
                    put("audio", buildJsonObject { put("url", audio) })
                }
            },
        )
    }

    private val waiter = localized("Pelayan", "Waiter", "服务员")
    private val guest = localized("Tamu", "Guest", "客人")

    /** 与原型一致的五句对话，逐字带拼音，其中一部分字带 pointId（可点查词）。 */
    val sampleJson: JsonObject = buildJsonObject {
        put("kind", "dialogue")
        put(
            "lines",
            buildJsonArray {
                add(
                    line(
                        speaker = waiter,
                        sentenceText = "您好，请问几位？",
                        translation = localized("Halo, berapa orang?", "Hello, how many people?", "您好，请问几位？"),
                        chars = listOf(
                            char("您", "nín", "W-您"),
                            char("好", "hǎo"),
                            char("，"),
                            char("请", "qǐng", "W-请问"),
                            char("问", "wèn", "W-请问"),
                            char("几", "jǐ", "W-几"),
                            char("位", "wèi", "W-位"),
                            char("？"),
                        ),
                        audio = "media/audio/dialogue/s1-1.m4a",
                    ),
                )
                add(
                    line(
                        speaker = guest,
                        sentenceText = "两位。请给我们菜单。",
                        translation = localized(
                            "Dua orang. Tolong beri kami menu.",
                            "Two people. The menu, please.",
                            "两位。请给我们菜单。",
                        ),
                        chars = listOf(
                            char("两", "liǎng"),
                            char("位", "wèi"),
                            char("。"),
                            char("请", "qǐng", "W-请问"),
                            char("给", "gěi"),
                            char("我", "wǒ"),
                            char("们", "men"),
                            char("菜", "cài", "W-菜单"),
                            char("单", "dān", "W-菜单"),
                            char("。"),
                        ),
                        audio = "media/audio/dialogue/s1-2.m4a",
                    ),
                )
                add(
                    line(
                        speaker = waiter,
                        sentenceText = "好的。您想吃什么？",
                        translation = localized("Baik. Anda mau makan apa?", "Fine. What would you like to eat?", "好的。您想吃什么？"),
                        chars = listOf(
                            char("好", "hǎo"),
                            char("的", "de"),
                            char("。"),
                            char("您", "nín", "W-您"),
                            char("想", "xiǎng", "W-想"),
                            char("吃", "chī", "W-吃"),
                            char("什", "shén"),
                            char("么", "me"),
                            char("？"),
                        ),
                        audio = "media/audio/dialogue/s1-3.m4a",
                    ),
                )
                add(
                    line(
                        speaker = guest,
                        sentenceText = "我要一碗面条，一杯茶。",
                        translation = localized(
                            "Saya mau semangkuk mi dan segelas teh.",
                            "I would like a bowl of noodles and a cup of tea.",
                            "我要一碗面条，一杯茶。",
                        ),
                        chars = listOf(
                            char("我", "wǒ"),
                            char("要", "yào", "W-要"),
                            char("一", "yì"),
                            char("碗", "wǎn", "W-碗"),
                            char("面", "miàn", "W-面条"),
                            char("条", "tiáo", "W-面条"),
                            char("，"),
                            char("一", "yì"),
                            char("杯", "bēi", "W-杯"),
                            char("茶", "chá", "W-茶"),
                            char("。"),
                        ),
                        audio = "media/audio/dialogue/s1-4.m4a",
                    ),
                )
                add(
                    line(
                        speaker = waiter,
                        sentenceText = "一共三十五块。",
                        translation = localized("Semuanya tiga puluh lima yuan.", "Thirty-five yuan in total.", "一共三十五块。"),
                        chars = listOf(
                            char("一", "yì"),
                            char("共", "gòng", "W-一共"),
                            char("三", "sān"),
                            char("十", "shí"),
                            char("五", "wǔ"),
                            char("块", "kuài", "W-块"),
                            char("。"),
                        ),
                        audio = "media/audio/dialogue/s1-5.m4a",
                    ),
                )
            },
        )
    }

    val sample: Material = DialoguePlugin.decode(sampleJson)
}
