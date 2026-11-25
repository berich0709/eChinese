package com.echinese.interactions.cards.explaincard

import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.add
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put

/**
 * 语法讲解卡的测试数据：与 core/model/src/commonTest/resources/steps/explain_card_grammar.json 同构。
 * 覆盖 badge / pattern / contrast / pitfall 四种新块和带 audio 的 example。
 * 测试只用这份 Mock，不联网。
 */
object ExplainCardGrammarFixtures {
    fun localized(id: String, en: String, zh: String): JsonObject = buildJsonObject {
        put("id", id)
        put("en", en)
        put("zh", zh)
    }

    fun char(c: String, pinyin: String): JsonObject = buildJsonObject {
        put("c", c)
        put("pinyin", pinyin)
    }

    private fun example(chars: List<JsonObject>, translation: JsonObject, audio: String): JsonObject = buildJsonObject {
        put("type", "example")
        put("chars", buildJsonArray { chars.forEach { add(it) } })
        put("translation", translation)
        put("audio", buildJsonObject { put("url", audio) })
    }

    /** 原型 #repos-L01-S10 的量词语法讲解：标签、句型、规则、印尼语对比、常错和三个可点例句。 */
    val sampleJson: JsonObject = buildJsonObject {
        put("title", localized("Kata penggolong", "Measure words", "量词"))
        put(
            "blocks",
            buildJsonArray {
                add(
                    buildJsonObject {
                        put("type", "badge")
                        put("text", localized("HSK 3 · Tata bahasa", "HSK 3 · Grammar", "HSK 3 · 语法"))
                    },
                )
                add(
                    buildJsonObject {
                        put("type", "pattern")
                        put("text", "一 + 量词 + 名词")
                    },
                )
                add(
                    buildJsonObject {
                        put("type", "p")
                        put(
                            "text",
                            localized(
                                "Dalam bahasa Mandarin, setelah angka harus ada kata penggolong, lalu baru benda. Benda yang berbeda memakai kata penggolong yang berbeda.",
                                "In Mandarin, a number must be followed by a measure word before the noun. Different things take different measure words.",
                                "中文里数字后面要先加量词，再接名词。不同的东西用不同的量词。",
                            ),
                        )
                    },
                )
                add(
                    buildJsonObject {
                        put("type", "contrast")
                        put("title", localized("Bandingkan dengan bahasa Indonesia", "Compare with Indonesian", "对比印尼语"))
                        put(
                            "text",
                            localized(
                                "Bahasa Indonesia: segelas teh, semangkuk mi (se- + wadah). Bahasa Mandarin: 一杯茶, 一碗面条 (angka + kata penggolong).",
                                "Indonesian: segelas teh, semangkuk mi (se- + container). Mandarin: 一杯茶, 一碗面条 (number + measure word).",
                                "印尼语：segelas teh、semangkuk mi（se- + 容器）。中文：一杯茶、一碗面条（数字 + 量词）。",
                            ),
                        )
                    },
                )
                add(
                    buildJsonObject {
                        put("type", "pitfall")
                        put("wrong", "我要一茶。")
                        put("right", "我要一杯茶。")
                        put(
                            "note",
                            localized(
                                "Kesalahan umum pelajar Indonesia: kata penggolong dihilangkan.",
                                "Common mistake for Indonesian learners: the measure word is dropped.",
                                "印尼学员常错：漏掉量词。",
                            ),
                        )
                    },
                )
                add(
                    example(
                        chars = listOf(char("一", "yì"), char("杯", "bēi"), char("茶", "chá")),
                        translation = localized("segelas teh", "a glass of tea", "一杯茶"),
                        audio = "tts:一杯茶",
                    ),
                )
                add(
                    example(
                        chars = listOf(char("一", "yì"), char("碗", "wǎn"), char("面", "miàn"), char("条", "tiáo")),
                        translation = localized("semangkuk mi", "a bowl of noodles", "一碗面条"),
                        audio = "tts:一碗面条",
                    ),
                )
                add(
                    example(
                        chars = listOf(char("两", "liǎng"), char("位", "wèi")),
                        translation = localized("dua orang（位: sopan）", "two people（位: polite）", "两位（位：敬称）"),
                        audio = "tts:两位",
                    ),
                )
            },
        )
    }
}
