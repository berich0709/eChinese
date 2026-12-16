package com.echinese.feature.learn.lesson

import com.echinese.core.model.play.Lesson
import com.echinese.core.model.play.Step
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class LessonWordsTest {
    private fun meaning(id: String = "halo") = buildJsonObject {
        put("id", id)
        put("en", "hello")
    }

    private fun wordPayload(
        hanzi: String? = "你好",
        pinyin: String? = "nǐhǎo",
        meaning: JsonObject? = meaning(),
        audio: String? = "tts:你好",
    ) = buildJsonObject {
        put(
            "word",
            buildJsonObject {
                if (hanzi != null) put("hanzi", hanzi)
                if (pinyin != null) put("pinyin", pinyin)
                if (meaning != null) put("meaning", meaning)
                if (audio != null) put("audio", buildJsonObject { put("url", audio) })
            },
        )
    }

    private fun lesson(vararg steps: Step) = Lesson(id = "ls-words", steps = steps.toList())

    private fun block(kind: String, data: JsonObject) = buildJsonObject {
        put("kind", kind)
        put("data", data)
    }

    private fun entryBlock(
        hanzi: String? = "你好",
        pinyin: String? = "nǐhǎo",
        meaning: JsonObject? = meaning(),
        audio: String? = "tts:你好",
    ) = block("entry", wordPayload(hanzi, pinyin, meaning, audio))

    private fun compositePayload(vararg blocks: JsonElement) = buildJsonObject {
        put("blocks", JsonArray(blocks.toList()))
    }

    @Test
    fun 按课时顺序取词卡里的词() {
        val lesson = lesson(
            Step("w1", "word_card", payload = wordPayload()),
            Step("q1", "single_choice"),
            Step("w2", "word_card", payload = wordPayload("谢谢", "xièxie", meaning("terima kasih"), "tts:谢谢")),
        )

        val words = learnedWords(lesson)

        assertEquals(listOf("你好", "谢谢"), words.map { it.hanzi })
        assertEquals(listOf("nǐhǎo", "xièxie"), words.map { it.pinyin })
        assertEquals("halo", words[0].meaning["id"])
        assertEquals("tts:谢谢", words[1].audio?.url)
    }

    @Test
    fun 缺字段的词跳过() {
        val lesson = lesson(
            Step("w1", "word_card", payload = wordPayload(hanzi = null)),
            Step("w2", "word_card", payload = wordPayload(pinyin = null)),
            Step("w3", "word_card", payload = wordPayload(meaning = null)),
            Step("w4", "word_card", payload = wordPayload(meaning = JsonObject(emptyMap()))),
            Step("w5", "word_card", payload = buildJsonObject { put("word", "not an object") }),
            Step("w6", "word_card", payload = wordPayload("再见", "zàijiàn", meaning("sampai jumpa"))),
        )

        assertEquals(listOf("再见"), learnedWords(lesson).map { it.hanzi })
    }

    @Test
    fun 没有音频的词仍展示只是不能发音() {
        val words = learnedWords(lesson(Step("w1", "word_card", payload = wordPayload(audio = null))))

        assertEquals(listOf("你好"), words.map { it.hanzi })
        assertNull(words.single().audio)
    }

    @Test
    fun 最多取八个词() {
        val steps = (1..10).map { index ->
            Step("w$index", "word_card", payload = wordPayload("词$index", "cí$index", meaning("kata $index")))
        }

        val words = learnedWords(lesson(*steps.toTypedArray()))

        assertEquals(8, words.size)
        assertEquals("词1", words.first().hanzi)
        assertEquals("词8", words.last().hanzi)
    }

    @Test
    fun 词卡payload不是对象时跳过() {
        assertNull(learnedWord(JsonObject(emptyMap())))
    }

    @Test
    fun 组合讲解卡的字词块按块顺序进入本课学到的词() {
        val lesson = lesson(
            Step(
                "c1",
                "composite_card",
                payload = compositePayload(
                    block("text", buildJsonObject { put("body", buildJsonObject { put("zh", "讲解") }) }),
                    entryBlock("你好", "nǐhǎo", audio = "tts:你好"),
                    block("image", buildJsonObject { put("image", buildJsonObject { put("url", "https://cdn.test/a.png") }) }),
                    entryBlock("谢谢", "xièxie", meaning("terima kasih"), "tts:谢谢"),
                ),
            ),
            Step(
                "c2",
                "composite_card",
                payload = compositePayload(
                    entryBlock("再见", "zàijiàn", meaning("sampai jumpa"), "tts:再见"),
                ),
            ),
        )

        val words = learnedWords(lesson)

        assertEquals(listOf("你好", "谢谢", "再见"), words.map { it.hanzi })
        assertEquals(listOf("nǐhǎo", "xièxie", "zàijiàn"), words.map { it.pinyin })
        assertEquals("terima kasih", words[1].meaning["id"])
        assertEquals("tts:谢谢", words[1].audio?.url)
    }

    @Test
    fun 同一个词在词卡与组合讲解卡里只保留第一次出现() {
        val lesson = lesson(
            Step("w1", "word_card", payload = wordPayload("你好", "nǐhǎo", audio = "tts:第一次")),
            Step(
                "c1",
                "composite_card",
                payload = compositePayload(
                    entryBlock("你好", "nǐhǎo", audio = "tts:重复"),
                    entryBlock("谢谢", "xièxie", meaning("terima kasih"), "tts:谢谢"),
                    entryBlock("谢谢", "xièxie", meaning("terima kasih"), "tts:谢谢"),
                ),
            ),
            Step("w2", "word_card", payload = wordPayload("谢谢", "xièxie", meaning("terima kasih"))),
            Step(
                "c2",
                "composite_card",
                payload = compositePayload(entryBlock("你好", "nǐhǎo")),
            ),
        )

        val words = learnedWords(lesson)

        assertEquals(listOf("你好", "谢谢"), words.map { it.hanzi })
        assertEquals("tts:第一次", words[0].audio?.url, "保留先出现的那一条")
    }

    @Test
    fun 组合讲解卡缺字段或坏块时跳过不影响其它词() {
        val lesson = lesson(
            Step("c1", "composite_card", payload = buildJsonObject {}),
            Step("c2", "composite_card", payload = buildJsonObject { put("blocks", "not an array") }),
            Step(
                "c3",
                "composite_card",
                payload = compositePayload(
                    JsonPrimitive("not an object"),
                    buildJsonObject { put("kind", "entry") },
                    buildJsonObject {
                        put("kind", "entry")
                        put("data", buildJsonObject { put("word", "not an object") })
                    },
                    block("entry", JsonObject(emptyMap())),
                    entryBlock(hanzi = null),
                    entryBlock(pinyin = null),
                    entryBlock(meaning = null),
                    block("unknown", buildJsonObject { put("word", "ignored") }),
                    entryBlock("再见", "zàijiàn", meaning("sampai jumpa")),
                ),
            ),
        )

        assertEquals(listOf("再见"), learnedWords(lesson).map { it.hanzi })
    }

    @Test
    fun 组合讲解卡与词卡合计最多取八个词() {
        val entries = Array(5) { index ->
            entryBlock("词${index + 1}", "cí${index + 1}", meaning("kata ${index + 1}"))
        }
        val cards = (6..10).map { index ->
            Step("w$index", "word_card", payload = wordPayload("词$index", "cí$index", meaning("kata $index")))
        }
        val lesson = lesson(
            Step("c1", "composite_card", payload = compositePayload(*entries)),
            *cards.toTypedArray(),
        )

        val words = learnedWords(lesson)

        assertEquals(8, words.size)
        assertEquals("词1", words.first().hanzi)
        assertEquals("词8", words.last().hanzi)
    }
}
