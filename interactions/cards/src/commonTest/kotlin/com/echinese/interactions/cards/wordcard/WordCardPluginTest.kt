package com.echinese.interactions.cards.wordcard

import com.echinese.core.designsystem.i18n.Strings
import com.echinese.core.designsystem.i18n.problems
import com.echinese.core.model.Langs
import com.echinese.core.model.play.Example
import com.echinese.core.model.play.HanziChar
import com.echinese.engine.step.api.PayloadException
import com.echinese.interactions.cards.common.PartOfSpeechLabels
import com.echinese.interactions.cards.common.hasMoreExamples
import com.echinese.interactions.cards.common.visibleExamples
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

class WordCardPluginTest {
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

    /** 与 core/model/src/commonTest/resources/steps/word_card.json 同构。 */
    private val sampleJson = buildJsonObject {
        put(
            "word",
            buildJsonObject {
                put("id", "w-caidan")
                put("hanzi", "菜单")
                put("pinyin", "càidān")
                put("meaning", text("menu", "menu", "菜单"))
                put("partOfSpeech", text("kata benda", "noun", "名词"))
                put("hskLevel", "HSK 2")
                put("audio", buildJsonObject { put("url", "media/audio/caidan.m4a") })
                put(
                    "examples",
                    buildJsonArray {
                        add(
                            buildJsonObject {
                                put(
                                    "chars",
                                    buildJsonArray {
                                        add(char("服", "fú"))
                                        add(char("务", "wù"))
                                        add(char("员", "yuán"))
                                        add(char("，"))
                                        add(char("菜", "cài", isNew = true))
                                        add(char("单", "dān"))
                                        add(char("。"))
                                    },
                                )
                                put("translation", text("Pelayan, tolong beri saya menu.", "Waiter, the menu please.", "服务员，请给我菜单。"))
                            },
                        )
                    },
                )
            },
        )
    }

    private val sample = WordCardPlugin.decode(sampleJson)

    @Test
    fun 词卡是展示类步骤_不需要作答() {
        assertEquals("word_card", WordCardPlugin.type)
        assertFalse(WordCardPlugin.answerable)
    }

    @Test
    fun 解码保留汉字拼音释义词性等级和音频() {
        assertEquals("菜单", sample.word.hanzi)
        assertEquals("càidān", sample.word.pinyin)
        assertEquals("menu", sample.word.meaning["id"])
        assertEquals("menu", sample.word.meaning["en"])
        assertEquals("noun", sample.word.partOfSpeech?.get("en"))
        assertEquals("HSK 2", sample.word.hskLevel)
        assertEquals("media/audio/caidan.m4a", sample.word.audio?.url)
    }

    @Test
    fun 解码保留例句逐字拼音和生字标记() {
        val example = sample.word.examples.single()
        assertEquals(7, example.chars.size)
        assertEquals("菜", example.chars[4].c)
        assertEquals("cài", example.chars[4].pinyin)
        assertTrue(example.chars[4].isNew)
        assertEquals("Pelayan, tolong beri saya menu.", example.translation?.get("id"))
    }

    @Test
    fun 作答编码解码往返为空对象() {
        assertEquals(JsonObject(emptyMap()), WordCardPlugin.encodeResponse(Unit))
        assertEquals(Unit, WordCardPlugin.decodeResponse(JsonObject(emptyMap())))
    }

    @Test
    fun 缺少word时抛PayloadException() {
        assertFailsWith<PayloadException> { WordCardPlugin.decode(JsonObject(emptyMap())) }
    }

    @Test
    fun word不合法时抛PayloadException() {
        assertFailsWith<PayloadException> {
            WordCardPlugin.decode(
                buildJsonObject {
                    put("word", buildJsonObject { put("id", "w1") })
                },
            )
        }
    }

    @Test
    fun 汉字为空时抛PayloadException() {
        assertFailsWith<PayloadException> {
            WordCardPlugin.decode(
                buildJsonObject {
                    put(
                        "word",
                        buildJsonObject {
                            put("id", "w1")
                            put("hanzi", " ")
                            put("pinyin", "a")
                            put("meaning", text("a", "a", "a"))
                        },
                    )
                },
            )
        }
    }

    @Test
    fun 未知字段被忽略() {
        val decoded = WordCardPlugin.decode(
            buildJsonObject {
                put(
                    "word",
                    buildJsonObject {
                        put("id", "w1")
                        put("hanzi", "茶")
                        put("pinyin", "chá")
                        put("meaning", text("teh", "tea", "茶"))
                        put("futureField", "ignored")
                    },
                )
                put("extra", 1)
            },
        )
        assertEquals("茶", decoded.word.hanzi)
    }

    @Test
    fun 文案表三种语言完整() {
        assertTrue(WordCardStrings.problems().isEmpty(), WordCardStrings.problems().toString())
    }

    @Test
    fun 已知词性代码映射成三语全称() {
        val id = Strings(Langs.ID, listOf(WordCardStrings))
        val en = Strings(Langs.EN, listOf(WordCardStrings))
        val zh = Strings(Langs.ZH, listOf(WordCardStrings))
        assertEquals("kata benda", PartOfSpeechLabels.label("noun", { id[it] }))
        assertEquals("Noun", PartOfSpeechLabels.label("noun", { en[it] }))
        assertEquals("名词", PartOfSpeechLabels.label("noun", { zh[it] }))
        assertEquals("kata penggolong", PartOfSpeechLabels.label(" Measure ", { id[it] }))
        assertEquals("partikel", PartOfSpeechLabels.label("particle", { id[it] }))
        assertEquals("frasa", PartOfSpeechLabels.label("phrase", { id[it] }))
        assertEquals("idiom", PartOfSpeechLabels.label("idiom", { id[it] }))
    }

    @Test
    fun 旧数据的本地化词性原样显示_不是代码时不映射() {
        val id = Strings(Langs.ID, listOf(WordCardStrings))
        assertEquals("kata benda", PartOfSpeechLabels.label("kata benda", { id[it] }))
        assertEquals("名词", PartOfSpeechLabels.label("名词", { id[it] }))
        assertEquals("n.", PartOfSpeechLabels.label("n.", { id[it] }))
        assertEquals("", PartOfSpeechLabels.label("  ", { id[it] }))
        assertEquals("", PartOfSpeechLabels.label(null, { id[it] }))
        assertNull(PartOfSpeechLabels.key("kata benda"))
        assertNull(PartOfSpeechLabels.key("名词"))
        assertNull(PartOfSpeechLabels.key(""))
        assertNull(PartOfSpeechLabels.key(null))
    }

    @Test
    fun 所有已知词性代码在三语文案表里都有全称() {
        val codes = listOf(
            "noun", "verb", "adjective", "adverb", "pronoun", "numeral", "measure",
            "preposition", "conjunction", "particle", "interjection", "onomatopoeia", "phrase", "idiom",
        )
        codes.forEach { code ->
            val key = PartOfSpeechLabels.key(code)
            assertTrue(key != null, "缺少映射：$code")
            assertTrue(key!!.startsWith("wordcard.pos."))
            assertTrue(WordCardStrings.id.getValue(key).isNotBlank())
            assertTrue(WordCardStrings.en.getValue(key).isNotBlank())
            assertTrue(WordCardStrings.zh.getValue(key).isNotBlank())
        }
    }

    @Test
    fun 例句多于一条才出现展开更多_展开显示其余例句() {
        val one = listOf(Example(chars = listOf(HanziChar("茶"))))
        val two = one + Example(chars = listOf(HanziChar("水")))
        assertFalse(hasMoreExamples(one))
        assertTrue(hasMoreExamples(two))
        assertEquals(one, visibleExamples(two, expanded = false))
        assertEquals(two, visibleExamples(two, expanded = true))
    }
}
