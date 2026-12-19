package com.echinese.interactions.cards.sentence

import com.echinese.core.designsystem.i18n.problems
import com.echinese.engine.step.api.PayloadException
import com.echinese.engine.step.stem.text.HanziTextChar
import com.echinese.engine.step.stem.text.PinyinMode
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class SentencePluginTest {
    private fun text(id: String, en: String, zh: String) = buildJsonObject {
        put("id", id)
        put("en", en)
        put("zh", zh)
    }

    private fun char(c: String, pinyin: String? = null, isNew: Boolean? = null) = buildJsonObject {
        put("c", c)
        if (pinyin != null) put("pinyin", pinyin)
        if (isNew != null) put("isNew", isNew)
    }

    /** 与 core/model/src/commonTest/resources/steps/sentence.json 同构。 */
    private val sampleJson = buildJsonObject {
        put(
            "chars",
            buildJsonArray {
                add(char("服", "fú"))
                add(char("务", "wù"))
                add(char("员", "yuán"))
                add(char("，"))
                add(char("请", "qǐng"))
                add(char("给", "gěi"))
                add(char("我", "wǒ"))
                add(char("一", "yì"))
                add(char("杯", "bēi"))
                add(char("热", "rè", isNew = true))
                add(char("茶", "chá"))
                add(char("。"))
            },
        )
        put(
            "translation",
            text(
                "Pelayan, tolong beri saya secangkir teh panas.",
                "Waiter, a cup of hot tea please.",
                "服务员，请给我一杯热茶。",
            ),
        )
        put("audio", buildJsonObject { put("url", "media/audio/s-sentence-1.m4a") })
    }

    private val sample = SentencePlugin.decode(sampleJson)

    @Test
    fun 句子是展示类步骤_不需要作答() {
        assertEquals("sentence", SentencePlugin.type)
        assertFalse(SentencePlugin.answerable)
    }

    @Test
    fun 解码保留逐字拼音生字标记和标点() {
        assertEquals(12, sample.chars.size)
        assertEquals("服", sample.chars[0].text)
        assertEquals("fú", sample.chars[0].pinyin)
        assertEquals("热", sample.chars[9].text)
        assertEquals("rè", sample.chars[9].pinyin)
        assertTrue(sample.chars[9].isNew)
        assertTrue(sample.chars[3].isPunctuation)
        assertFalse(sample.chars[0].isPunctuation)
    }

    @Test
    fun 解码保留译文和整句发音() {
        assertEquals("Pelayan, tolong beri saya secangkir teh panas.", sample.translation?.get("id"))
        assertEquals("Waiter, a cup of hot tea please.", sample.translation?.get("en"))
        assertEquals("服务员，请给我一杯热茶。", sample.translation?.get("zh"))
        assertEquals("media/audio/s-sentence-1.m4a", sample.audio?.url)
    }

    @Test
    fun 没有译文和发音也能解码() {
        val decoded = SentencePlugin.decode(
            buildJsonObject {
                put("chars", buildJsonArray { add(char("茶", "chá")) })
            },
        )
        assertNull(decoded.translation)
        assertNull(decoded.audio)
        assertEquals("茶", decoded.chars.single().text)
    }

    @Test
    fun 作答编码解码往返为空对象() {
        assertEquals(JsonObject(emptyMap()), SentencePlugin.encodeResponse(Unit))
        assertEquals(Unit, SentencePlugin.decodeResponse(JsonObject(emptyMap())))
    }

    @Test
    fun 缺少chars时抛PayloadException() {
        assertFailsWith<PayloadException> { SentencePlugin.decode(JsonObject(emptyMap())) }
    }

    @Test
    fun chars为空时抛PayloadException() {
        assertFailsWith<PayloadException> {
            SentencePlugin.decode(buildJsonObject { put("chars", buildJsonArray {}) })
        }
    }

    @Test
    fun 只有标点时抛PayloadException() {
        assertFailsWith<PayloadException> {
            SentencePlugin.decode(
                buildJsonObject {
                    put("chars", buildJsonArray { add(char("，")); add(char("。")) })
                },
            )
        }
    }

    @Test
    fun 坏掉的单个字被丢弃_其余字照常显示() {
        val decoded = SentencePlugin.decode(
            buildJsonObject {
                put(
                    "chars",
                    buildJsonArray {
                        add(buildJsonObject { put("pinyin", "a") })
                        add(char("茶", "chá"))
                    },
                )
            },
        )
        assertEquals(listOf("茶"), decoded.chars.map { it.text })
    }

    @Test
    fun 发音缺少url时抛PayloadException() {
        assertFailsWith<PayloadException> {
            SentencePlugin.decode(
                buildJsonObject {
                    put("chars", buildJsonArray { add(char("茶", "chá")) })
                    put("audio", buildJsonObject {})
                },
            )
        }
    }

    @Test
    fun 未知字段被忽略() {
        val decoded = SentencePlugin.decode(
            buildJsonObject {
                put("chars", buildJsonArray { add(char("茶", "chá")) })
                put("futureField", "ignored")
                put("audio", buildJsonObject { put("url", "media/audio/cha.m4a"); put("hash", "abc") })
            },
        )
        assertEquals("茶", decoded.chars.single().text)
        assertEquals("abc", decoded.audio?.hash)
    }

    @Test
    fun 文案表三种语言完整() {
        assertTrue(SentenceStrings.problems().isEmpty(), SentenceStrings.problems().toString())
    }

    @Test
    fun 句子拼音全小写并按档位显示() {
        val hot = HanziTextChar("热", "Rè", isNew = true)
        assertEquals("rè", pinyinOf(hot, PinyinMode.All))
        assertEquals("rè", pinyinOf(hot, PinyinMode.NewWords))
        assertNull(pinyinOf(HanziTextChar("茶", "Chá"), PinyinMode.NewWords))
        assertNull(pinyinOf(hot, PinyinMode.Off))
        assertNull(pinyinOf(HanziTextChar("，"), PinyinMode.All))
    }

    @Test
    fun 句子拼音字号是汉字的零点五五倍() {
        assertEquals(32f * 0.55f, SentencePinyinStyle.fontSize.value, 0.001f)
        assertEquals(SentencePinyinStyle.lineHeight.value, 21.12f, 0.001f)
    }
}
