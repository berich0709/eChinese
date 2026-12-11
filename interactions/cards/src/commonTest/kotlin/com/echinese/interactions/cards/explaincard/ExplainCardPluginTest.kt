package com.echinese.interactions.cards.explaincard

import com.echinese.engine.step.api.PayloadException
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertTrue

class ExplainCardPluginTest {
    private fun text(id: String, en: String, zh: String) = buildJsonObject {
        put("id", id)
        put("en", en)
        put("zh", zh)
    }

    private fun char(c: String, pinyin: String? = null) = buildJsonObject {
        put("c", c)
        if (pinyin != null) put("pinyin", pinyin)
    }

    /** 与 core/model/src/commonTest/resources/steps/explain_card.json 同构。 */
    private val sampleJson = buildJsonObject {
        put("title", text("Kata penggolong 杯 dan 碗", "Measure words 杯 and 碗", "量词「杯」和「碗」"))
        put(
            "blocks",
            buildJsonArray {
                add(
                    buildJsonObject {
                        put("type", "p")
                        put("text", text("Bilangan + kata penggolong + benda.", "Number + measure word + noun.", "数词 + 量词 + 名词。"))
                    },
                )
                add(
                    buildJsonObject {
                        put("type", "example")
                        put(
                            "chars",
                            buildJsonArray {
                                add(char("一", "yì"))
                                add(char("杯", "bēi"))
                                add(char("茶", "chá"))
                            },
                        )
                        put("translation", text("secangkir teh", "a cup of tea", "一杯茶"))
                    },
                )
                add(
                    buildJsonObject {
                        put("type", "example")
                        put(
                            "chars",
                            buildJsonArray {
                                add(char("一", "yì"))
                                add(char("碗", "wǎn"))
                                add(char("面", "miàn"))
                                add(char("条", "tiáo"))
                            },
                        )
                        put("translation", text("semangkuk mi", "a bowl of noodles", "一碗面条"))
                    },
                )
                add(
                    buildJsonObject {
                        put("type", "em")
                        put("text", text("Minuman → 杯, makanan berkuah → 碗", "Drinks → 杯, bowl food → 碗", "饮料用「杯」，碗装食物用「碗」"))
                    },
                )
            },
        )
    }

    private val sample = ExplainCardPlugin.decode(sampleJson)

    @Test
    fun 讲解卡是展示类步骤_不需要作答() {
        assertEquals("explain_card", ExplainCardPlugin.type)
        assertFalse(ExplainCardPlugin.answerable)
    }

    @Test
    fun 解码标题和三种块() {
        assertEquals("Kata penggolong 杯 dan 碗", sample.title["id"])
        assertEquals("Measure words 杯 and 碗", sample.title["en"])
        assertEquals(4, sample.blocks.size)

        val paragraph = assertIs<ExplainBlock.Paragraph>(sample.blocks[0])
        assertEquals("Number + measure word + noun.", paragraph.text["en"])

        val firstExample = assertIs<ExplainBlock.Example>(sample.blocks[1])
        assertEquals(listOf("一", "杯", "茶"), firstExample.chars.map { it.text })
        assertEquals(listOf("yì", "bēi", "chá"), firstExample.chars.map { it.pinyin })
        assertEquals("a cup of tea", firstExample.translation?.get("en"))

        val emphasis = assertIs<ExplainBlock.Emphasis>(sample.blocks[3])
        assertEquals("饮料用「杯」，碗装食物用「碗」", emphasis.text["zh"])
    }

    @Test
    fun 不认识的block类型被跳过() {
        val decoded = ExplainCardPlugin.decode(
            buildJsonObject {
                put("title", text("Judul", "Title", "标题"))
                put(
                    "blocks",
                    buildJsonArray {
                        add(buildJsonObject { put("type", "html"); put("text", text("a", "a", "a")) })
                        add(buildJsonObject { put("type", "p"); put("text", text("Paragraf", "Paragraph", "段落")) })
                        add(buildJsonObject { put("type", "image"); put("url", "media/x.png") })
                        add(buildJsonObject { put("type", "em"); put("text", text("Penting", "Important", "重点")) })
                    },
                )
            },
        )
        assertEquals(2, decoded.blocks.size)
        assertIs<ExplainBlock.Paragraph>(decoded.blocks[0])
        assertIs<ExplainBlock.Emphasis>(decoded.blocks[1])
    }

    @Test
    fun 坏掉的已知block也被跳过() {
        val decoded = ExplainCardPlugin.decode(
            buildJsonObject {
                put("title", text("Judul", "Title", "标题"))
                put(
                    "blocks",
                    buildJsonArray {
                        add(buildJsonObject { put("type", "p") })
                        add(
                            buildJsonObject {
                                put("type", "p")
                                put("text", text("  ", "", ""))
                            },
                        )
                        add(buildJsonObject { put("type", "example") })
                        add(buildJsonObject { put("type", "example"); put("chars", buildJsonArray { }) })
                        add(kotlinx.serialization.json.JsonPrimitive("not an object"))
                    },
                )
            },
        )
        assertTrue(decoded.blocks.isEmpty())
    }

    @Test
    fun 没有任何block时标题仍然保留() {
        val decoded = ExplainCardPlugin.decode(
            buildJsonObject {
                put("title", text("Judul", "Title", "标题"))
            },
        )
        assertTrue(decoded.blocks.isEmpty())
        assertEquals("标题", decoded.title["zh"])
    }

    @Test
    fun 例句缺少译文时仍保留逐字() {
        val decoded = ExplainCardPlugin.decode(
            buildJsonObject {
                put("title", text("Judul", "Title", "标题"))
                put(
                    "blocks",
                    buildJsonArray {
                        add(
                            buildJsonObject {
                                put("type", "example")
                                put("chars", buildJsonArray { add(char("茶", "chá")) })
                            },
                        )
                    },
                )
            },
        )
        val example = assertIs<ExplainBlock.Example>(decoded.blocks.single())
        assertEquals("茶", example.chars.single().text)
        assertEquals(null, example.translation)
    }

    @Test
    fun 缺少标题时抛PayloadException() {
        assertFailsWith<PayloadException> { ExplainCardPlugin.decode(JsonObject(emptyMap())) }
        assertFailsWith<PayloadException> {
            ExplainCardPlugin.decode(buildJsonObject { put("title", "plain string") })
        }
        assertFailsWith<PayloadException> {
            ExplainCardPlugin.decode(buildJsonObject { put("title", text(" ", "", "")) })
        }
    }

    @Test
    fun 作答编码解码往返为空对象() {
        assertEquals(JsonObject(emptyMap()), ExplainCardPlugin.encodeResponse(Unit))
        assertEquals(Unit, ExplainCardPlugin.decodeResponse(JsonObject(emptyMap())))
    }

    @Test
    fun 未知字段被忽略() {
        val decoded = ExplainCardPlugin.decode(
            buildJsonObject {
                put("title", text("Judul", "Title", "标题"))
                put("futureField", "ignored")
                put(
                    "blocks",
                    buildJsonArray {
                        add(
                            buildJsonObject {
                                put("type", "p")
                                put("text", text("Paragraf", "Paragraph", "段落"))
                                put("futureField", 1)
                            },
                        )
                    },
                )
            },
        )
        assertEquals(1, decoded.blocks.size)
    }
    @Test
    fun 视频块解码成VideoSource并支持起止与字幕() {
        val decoded = ExplainCardPlugin.decode(
            buildJsonObject {
                put("title", text("Video", "Video", "视频"))
                put(
                    "blocks",
                    buildJsonArray {
                        add(
                            buildJsonObject {
                                put("type", "video")
                                put("id", "video:ci_1")
                                put(
                                    "video",
                                    buildJsonObject {
                                        put("url", "https://cdn.test/v.mp4")
                                        put("startMs", 12_000)
                                        put("endMs", 30_000)
                                        put(
                                            "captions",
                                            buildJsonArray {
                                                add(
                                                    buildJsonObject {
                                                        put("lang", "zh")
                                                        put("text", "你好，欢迎。")
                                                    },
                                                )
                                                add(
                                                    buildJsonObject {
                                                        put("lang", "id")
                                                        put("text", "Halo, selamat datang.")
                                                    },
                                                )
                                            },
                                        )
                                    },
                                )
                            },
                        )
                    },
                )
            },
        )
        assertEquals(1, decoded.blocks.size)
        val video = assertIs<ExplainBlock.Video>(decoded.blocks.single()).source
        assertEquals("video:ci_1", video.id)
        assertEquals("https://cdn.test/v.mp4", video.url)
        assertEquals(12_000L, video.clipStartMs)
        assertEquals(30_000L, video.clipEndMs)
        assertEquals(listOf("zh", "id"), video.captions.map { it.lang })
        assertEquals("你好，欢迎。", video.captions.first().cues.single().text)
        assertEquals(0L, video.captions.first().cues.single().startMs)
    }

    @Test
    fun 没有地址的视频块被跳过() {
        val decoded = ExplainCardPlugin.decode(
            buildJsonObject {
                put("title", text("Judul", "Title", "标题"))
                put(
                    "blocks",
                    buildJsonArray {
                        add(buildJsonObject { put("type", "video"); put("video", buildJsonObject { put("startMs", 1) }) })
                        add(buildJsonObject { put("type", "p"); put("text", text("Paragraf", "Paragraph", "段落")) })
                    },
                )
            },
        )
        assertEquals(1, decoded.blocks.size)
        assertIs<ExplainBlock.Paragraph>(decoded.blocks.single())
    }
}
