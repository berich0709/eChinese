package com.echinese.interactions.cards.compositecard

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

class CompositeCardPluginTest {

    private fun text(zh: String, id: String = zh, en: String = zh) = buildJsonObject {
        put("id", id)
        put("en", en)
        put("zh", zh)
    }

    private fun imageBlock() = buildJsonObject {
        put("kind", "image")
        put(
            "data",
            buildJsonObject {
                put("image", buildJsonObject { put("url", "https://cdn.test/media/pic.png") })
                put("alt", text("图片替代说明"))
                put("caption", text("图片说明"))
            },
        )
    }

    private fun audioBlock() = buildJsonObject {
        put("kind", "audio")
        put(
            "data",
            buildJsonObject {
                put("audio", buildJsonObject { put("url", "https://cdn.test/media/a.mp3") })
                put("slow", false)
                put("transcript", text("听录音"))
            },
        )
    }

    private fun videoBlock() = buildJsonObject {
        put("kind", "video")
        put(
            "data",
            buildJsonObject {
                put("type", "video")
                put("id", "video:ci_video")
                put(
                    "video",
                    buildJsonObject {
                        put("url", "https://cdn.test/media/v.mp4")
                        put("startMs", 1500)
                        put("endMs", 4000)
                        put(
                            "captions",
                            buildJsonArray {
                                add(
                                    buildJsonObject {
                                        put("lang", "zh")
                                        put("text", "你好，欢迎来到中文课。")
                                    },
                                )
                            },
                        )
                    },
                )
            },
        )
    }

    private fun entryBlock() = buildJsonObject {
        put("kind", "entry")
        put(
            "data",
            buildJsonObject {
                put(
                    "word",
                    buildJsonObject {
                        put("id", "w_caidan")
                        put("hanzi", "菜单")
                        put("pinyin", "càidān")
                        put("meaning", text("菜单", "menu", "menu"))
                        put(
                            "examples",
                            buildJsonArray {
                                add(
                                    buildJsonObject {
                                        put(
                                            "chars",
                                            buildJsonArray {
                                                add(buildJsonObject { put("c", "菜"); put("pinyin", "cài") })
                                                add(buildJsonObject { put("c", "单"); put("pinyin", "dān") })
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
    }

    private val sample = CompositeCardPlugin.decode(
        buildJsonObject {
            put(
                "blocks",
                buildJsonArray {
                    add(
                        buildJsonObject {
                            put("kind", "text")
                            put(
                                "data",
                                buildJsonObject {
                                    put("title", text("打招呼"))
                                    put("body", text("见面打招呼"))
                                },
                            )
                        },
                    )
                    add(entryBlock())
                    add(imageBlock())
                    add(audioBlock())
                    add(videoBlock())
                },
            )
        },
    )

    @Test
    fun 组合讲解卡是展示类步骤_不需要作答() {
        assertEquals("composite_card", CompositeCardPlugin.type)
        assertFalse(CompositeCardPlugin.answerable)
    }

    @Test
    fun 解码按顺序保留五种块() {
        assertEquals(5, sample.blocks.size)
        val textBlock = assertIs<CompositeCardBlock.Text>(sample.blocks[0])
        assertEquals("打招呼", textBlock.title?.values?.get("zh"))
        assertEquals("见面打招呼", textBlock.body.values["zh"])
        assertIs<CompositeCardBlock.Entry>(sample.blocks[1])
        assertIs<CompositeCardBlock.Image>(sample.blocks[2])
        val audio = assertIs<CompositeCardBlock.Audio>(sample.blocks[3])
        assertEquals("听录音", audio.transcript?.values?.get("zh"))
        val video = assertIs<CompositeCardBlock.Video>(sample.blocks[4])
        assertEquals("https://cdn.test/media/v.mp4", video.source.url)
        assertEquals(1500L, video.source.clipStartMs)
        assertEquals(4000L, video.source.clipEndMs)
        assertEquals("你好，欢迎来到中文课。", video.source.captions.single().cues.single().text)
    }

    @Test
    fun 字词块的词条字段照搬协议() {
        val entry = assertIs<CompositeCardBlock.Entry>(sample.blocks[1])
        assertEquals("菜单", entry.word.hanzi)
        assertEquals("càidān", entry.word.pinyin)
        assertEquals("menu", entry.word.meaning["en"])
        assertEquals(2, entry.word.examples.single().chars.size)
    }

    @Test
    fun 未知kind与坏块跳过_不影响其它块() {
        val payload = CompositeCardPlugin.decode(
            buildJsonObject {
                put(
                    "blocks",
                    buildJsonArray {
                        add(buildJsonObject { put("kind", "slide"); put("data", buildJsonObject {}) })
                        add(buildJsonObject { put("kind", "text"); put("data", buildJsonObject { put("title", text("没有正文")) }) })
                        add(buildJsonObject { put("kind", "image"); put("data", buildJsonObject { put("alt", text("没有地址")) }) })
                        add(
                            buildJsonObject {
                                put(
                                    "data",
                                    buildJsonObject { put("body", text("缺 kind")) },
                                )
                            },
                        )
                        add(
                            buildJsonObject {
                                put("kind", "text")
                                put("data", buildJsonObject { put("body", text("留下的正文")) })
                            },
                        )
                    },
                )
            },
        )
        assertEquals(1, payload.blocks.size)
        assertEquals("留下的正文", assertIs<CompositeCardBlock.Text>(payload.blocks.single()).body.values["zh"])
    }

    @Test
    fun 缺blocks或没有可用块时抛PayloadException() {
        assertFailsWith<PayloadException> { CompositeCardPlugin.decode(JsonObject(emptyMap())) }
        assertFailsWith<PayloadException> {
            CompositeCardPlugin.decode(buildJsonObject { put("blocks", buildJsonArray {}) })
        }
        assertFailsWith<PayloadException> {
            CompositeCardPlugin.decode(
                buildJsonObject {
                    put(
                        "blocks",
                        buildJsonArray {
                            add(buildJsonObject { put("kind", "unknown"); put("data", buildJsonObject {}) })
                        },
                    )
                },
            )
        }
    }

    @Test
    fun 作答编码解码往返为空对象() {
        assertEquals(JsonObject(emptyMap()), CompositeCardPlugin.encodeResponse(Unit))
        assertEquals(Unit, CompositeCardPlugin.decodeResponse(JsonObject(emptyMap())))
    }

    @Test
    fun 图片地址两种形状都能解码() {
        val blocks = CompositeCardPlugin.decode(
            buildJsonObject {
                put(
                    "blocks",
                    buildJsonArray {
                        add(
                            buildJsonObject {
                                put("kind", "image")
                                put("data", buildJsonObject { put("url", "https://cdn.test/media/simple.png") })
                            },
                        )
                        add(
                            buildJsonObject {
                                put("kind", "image")
                                put(
                                    "data",
                                    buildJsonObject {
                                        put("image", buildJsonObject { put("url", "https://cdn.test/media/full.png") })
                                    },
                                )
                            },
                        )
                    },
                )
            },
        )
        assertEquals(2, blocks.blocks.size)
        assertTrue(blocks.blocks.all { it is CompositeCardBlock.Image })
    }
}
