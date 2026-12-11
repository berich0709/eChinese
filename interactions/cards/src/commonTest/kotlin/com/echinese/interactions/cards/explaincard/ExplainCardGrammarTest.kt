package com.echinese.interactions.cards.explaincard

import com.echinese.core.model.LocalizedText
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.add
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** 语法讲解卡（V-07）：badge / pattern / contrast / pitfall 和带 audio 的 example 的解析。 */
class ExplainCardGrammarTest {
    private val sample = ExplainCardPlugin.decode(ExplainCardGrammarFixtures.sampleJson)

    @Test
    fun 解码语法讲解卡的四种新块() {
        assertEquals(8, sample.blocks.size)

        val badge = assertIs<ExplainBlock.Badge>(sample.blocks[0])
        assertEquals("HSK 3 · 语法", badge.text["zh"])

        val pattern = assertIs<ExplainBlock.Pattern>(sample.blocks[1])
        assertEquals("一 + 量词 + 名词", pattern.text)

        val contrast = assertIs<ExplainBlock.Contrast>(sample.blocks[3])
        assertEquals("对比印尼语", contrast.title["zh"])
        assertTrue(contrast.text["id"].contains("segelas teh"))

        val pitfall = assertIs<ExplainBlock.Pitfall>(sample.blocks[4])
        assertEquals("我要一茶。", pitfall.wrong)
        assertEquals("我要一杯茶。", pitfall.right)
        assertEquals("印尼学员常错：漏掉量词。", pitfall.note["zh"])
    }

    @Test
    fun 例句的音频和逐字拼音一起解码() {
        val first = assertIs<ExplainBlock.Example>(sample.blocks[5])
        assertEquals(listOf("一", "杯", "茶"), first.chars.map { it.text })
        assertEquals(listOf("yì", "bēi", "chá"), first.chars.map { it.pinyin })
        assertEquals("segelas teh", first.translation?.get("id"))
        assertEquals("tts:一杯茶", first.audio?.url)

        val second = assertIs<ExplainBlock.Example>(sample.blocks[6])
        assertEquals("tts:一碗面条", second.audio?.url)
    }

    @Test
    fun 没有音频的例句仍然显示() {
        val decoded = decodeWithExample(audio = null)
        val example = assertIs<ExplainBlock.Example>(decoded.blocks.single())
        assertEquals("一杯茶", example.chars.joinToString("") { it.text })
        assertNull(example.audio)
    }

    @Test
    fun 坏掉的音频只让例句不可点() {
        val decoded = ExplainCardPlugin.decode(
            buildJsonObject {
                put("title", ExplainCardGrammarFixtures.localized("Judul", "Title", "标题"))
                put(
                    "blocks",
                    buildJsonArray {
                        add(exampleBlock(audioUrl = ""))
                        add(exampleBlock(audioUrl = null, extraAudioField = true))
                    },
                )
            },
        )
        assertEquals(2, decoded.blocks.size)
        assertNull(assertIs<ExplainBlock.Example>(decoded.blocks[0]).audio)
        assertNull(assertIs<ExplainBlock.Example>(decoded.blocks[1]).audio)
    }

    @Test
    fun 不认识的block和坏掉的新块被跳过() {
        val decoded = ExplainCardPlugin.decode(
            buildJsonObject {
                put("title", ExplainCardGrammarFixtures.localized("Judul", "Title", "标题"))
                put(
                    "blocks",
                    buildJsonArray {
                        // 未知类型 / 非对象：跳过。
                        add(buildJsonObject { put("type", "html"); put("text", "bukan blok") })
                        add(buildJsonObject { put("type", "hologram"); put("url", "media/x.mp4") })
                        add(JsonPrimitive("not an object"))
                        // 坏掉的新块：缺必填字段或类型不对，全部跳过。
                        add(buildJsonObject { put("type", "badge") })
                        add(buildJsonObject { put("type", "pattern"); put("text", 3) })
                        add(buildJsonObject { put("type", "pattern"); put("text", "  ") })
                        add(buildJsonObject { put("type", "contrast"); put("title", text("T", "T", "标题")) })
                        add(buildJsonObject { put("type", "pitfall"); put("wrong", "我要一茶。") })
                        // 合法的新块仍然保留。
                        add(
                            buildJsonObject {
                                put("type", "badge")
                                put("text", text("HSK 3 · Tata bahasa", "HSK 3 · Grammar", "HSK 3 · 语法"))
                            },
                        )
                        add(buildJsonObject { put("type", "pattern"); put("text", "一 + 量词 + 名词") })
                        add(
                            buildJsonObject {
                                put("type", "pitfall")
                                put("wrong", "我要一茶。")
                                put("right", "我要一杯茶。")
                            },
                        )
                    },
                )
            },
        )
        assertEquals(3, decoded.blocks.size)
        assertIs<ExplainBlock.Badge>(decoded.blocks[0])
        assertEquals("一 + 量词 + 名词", assertIs<ExplainBlock.Pattern>(decoded.blocks[1]).text)
        assertEquals(LocalizedText.Empty, assertIs<ExplainBlock.Pitfall>(decoded.blocks[2]).note)
    }

    @Test
    fun 对比卡缺少标题时只显示正文() {
        val decoded = ExplainCardPlugin.decode(
            buildJsonObject {
                put("title", ExplainCardGrammarFixtures.localized("Judul", "Title", "标题"))
                put(
                    "blocks",
                    buildJsonArray {
                        add(
                            buildJsonObject {
                                put("type", "contrast")
                                put("text", text("Bahasa Indonesia memakai se-", "Indonesian uses se-", "印尼语用 se-"))
                            },
                        )
                    },
                )
            },
        )
        val contrast = assertIs<ExplainBlock.Contrast>(decoded.blocks.single())
        assertEquals(LocalizedText.Empty, contrast.title)
        assertEquals("印尼语用 se-", contrast.text["zh"])
    }

    private fun text(id: String, en: String, zh: String) = ExplainCardGrammarFixtures.localized(id, en, zh)

    private fun decodeWithExample(audio: String?): ExplainCardPayload = ExplainCardPlugin.decode(
        buildJsonObject {
            put("title", ExplainCardGrammarFixtures.localized("Judul", "Title", "标题"))
            put("blocks", buildJsonArray { add(exampleBlock(audioUrl = audio)) })
        },
    )

    /** 例句块：chars 必须有；audio 按需带，[extraAudioField] 用来造出缺少 url 的坏音频。 */
    private fun exampleBlock(audioUrl: String?, extraAudioField: Boolean = false) = buildJsonObject {
        put("type", "example")
        put(
            "chars",
            buildJsonArray {
                add(ExplainCardGrammarFixtures.char("一", "yì"))
                add(ExplainCardGrammarFixtures.char("杯", "bēi"))
                add(ExplainCardGrammarFixtures.char("茶", "chá"))
            },
        )
        when {
            audioUrl != null -> put("audio", buildJsonObject { put("url", audioUrl) })
            extraAudioField -> put("audio", buildJsonObject { put("hash", "sha256:abc") })
        }
    }
}
