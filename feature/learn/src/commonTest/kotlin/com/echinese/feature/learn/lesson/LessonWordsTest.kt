package com.echinese.feature.learn.lesson

import com.echinese.core.model.content.Lesson
import com.echinese.core.model.content.Step
import kotlinx.serialization.json.JsonObject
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
}
