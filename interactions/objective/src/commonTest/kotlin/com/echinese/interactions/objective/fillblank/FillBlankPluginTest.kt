package com.echinese.interactions.objective.fillblank

import com.echinese.core.designsystem.i18n.problems
import com.echinese.core.model.score.ScoreResult
import com.echinese.engine.step.api.PayloadException
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** I-03 选词填空：解码、编码往返、多空填入、替换、取回、自动跳空和逐空标记。 */
class FillBlankPluginTest {
    private fun char(c: String, pinyin: String? = null, isNew: Boolean = false) = buildJsonObject {
        put("c", c)
        if (pinyin != null) put("pinyin", pinyin)
        if (isNew) put("isNew", true)
    }

    private fun blank(index: Int) = buildJsonObject { put("blank", index) }

    private fun candidate(id: String, text: String, pinyin: String? = null) = buildJsonObject {
        put("id", id)
        put("text", text)
        if (pinyin != null) put("pinyin", pinyin)
    }

    /** 与 core/model/src/commonTest/resources/steps/fill_blank.json 同构：一个空 + 四个候选词。 */
    private val sample = FillBlankPlugin.decode(
        buildJsonObject {
            put(
                "sentence",
                buildJsonArray {
                    add(char("我", "wǒ"))
                    add(char("想", "xiǎng"))
                    add(char("喝", "hē"))
                    add(char("一", "yì"))
                    add(blank(0))
                    add(char("茶", "chá"))
                    add(char("。"))
                },
            )
            put(
                "translation",
                buildJsonObject {
                    put("id", "Saya mau minum secangkir teh.")
                    put("en", "I want to drink a cup of tea.")
                },
            )
            put(
                "candidates",
                buildJsonArray {
                    add(candidate("ge", "个", "gè"))
                    add(candidate("bei", "杯", "bēi"))
                    add(candidate("ben", "本", "běn"))
                    add(candidate("wan", "碗", "wǎn"))
                },
            )
        },
    )

    /** 两个空、三个候选词（一个是干扰词），用于多空填入和自动跳空。 */
    private val multi = FillBlankPlugin.decode(
        buildJsonObject {
            put(
                "sentence",
                buildJsonArray {
                    add(char("我", "wǒ"))
                    add(char("喝", "hē"))
                    add(char("一", "yì"))
                    add(blank(0))
                    add(char("茶", "chá"))
                    add(char("，"))
                    add(char("他", "tā"))
                    add(char("喝", "hē"))
                    add(char("一", "yì"))
                    add(blank(1))
                    add(char("水", "shuǐ"))
                    add(char("。"))
                },
            )
            put(
                "candidates",
                buildJsonArray {
                    add(candidate("bei", "杯", "bēi"))
                    add(candidate("wan", "碗", "wǎn"))
                    add(candidate("ge", "个", "gè"))
                },
            )
        },
    )

    @Test
    fun 解码句子空槽候选词和译文() {
        assertEquals(1, sample.blankCount)
        assertEquals(7, sample.sentence.size)
        assertEquals(FillSentenceChar("我", "wǒ"), sample.sentence[0])
        assertEquals(FillSentenceBlank(0), sample.sentence[4])
        assertEquals("Saya mau minum secangkir teh.", sample.translation?.get("id"))
        assertEquals(listOf("ge", "bei", "ben", "wan"), sample.candidates.map { it.id })
        assertEquals("杯", sample.candidates[1].text)
        assertEquals("bēi", sample.candidates[1].pinyin)
        assertNull(sample.sentence.last().let { (it as? FillSentenceChar)?.pinyin })
    }

    @Test
    fun 解码非法payload抛PayloadException() {
        assertFailsWith<PayloadException> { FillBlankPlugin.decode(JsonObject(emptyMap())) }
        assertFailsWith<PayloadException> {
            FillBlankPlugin.decode(
                buildJsonObject {
                    put("sentence", buildJsonArray { add(char("我")) })
                    put("candidates", buildJsonArray { add(candidate("bei", "杯")) })
                },
            )
        }
        assertFailsWith<PayloadException> {
            FillBlankPlugin.decode(
                buildJsonObject {
                    put("sentence", buildJsonArray { add(blank(0)); add(blank(0)) })
                    put("candidates", buildJsonArray { add(candidate("bei", "杯")) })
                },
            )
        }
        assertFailsWith<PayloadException> {
            FillBlankPlugin.decode(
                buildJsonObject {
                    put("sentence", buildJsonArray { add(blank(1)) })
                    put("candidates", buildJsonArray { add(candidate("bei", "杯")) })
                },
            )
        }
        assertFailsWith<PayloadException> {
            FillBlankPlugin.decode(
                buildJsonObject {
                    put("sentence", buildJsonArray { add(blank(0)) })
                    put(
                        "candidates",
                        buildJsonArray {
                            add(candidate("bei", "杯"))
                            add(candidate("bei", "本"))
                        },
                    )
                },
            )
        }
        assertFailsWith<PayloadException> {
            FillBlankPlugin.decode(
                buildJsonObject {
                    put("sentence", buildJsonArray { add(blank(0)); add(blank(1)) })
                    put("candidates", buildJsonArray { add(candidate("bei", "杯")) })
                },
            )
        }
    }

    @Test
    fun 编码解码往返保留空位() {
        val response = FillBlankResponse(listOf("bei", null))
        val encoded = FillBlankPlugin.encodeResponse(response)
        assertEquals("""["bei",null]""", (encoded["blanks"] as JsonArray).toString())
        assertEquals(response, FillBlankPlugin.decodeResponse(encoded))
    }

    @Test
    fun 缺少blanks时降级为空作答() {
        assertEquals(FillBlankResponse(emptyList()), FillBlankPlugin.decodeResponse(JsonObject(emptyMap())))
        assertEquals(
            FillBlankResponse(listOf(null)),
            FillBlankPlugin.decodeResponse(buildJsonObject { put("blanks", buildJsonArray { add(JsonPrimitive("")) }) }),
        )
    }

    @Test
    fun 多空填入按空序号保存并自动跳到下一个空() {
        var response: FillBlankResponse? = null
        assertEquals(0, FillBlankLogic.firstEmptyIndex(multi, response))

        response = FillBlankLogic.fill(response, multi, 0, "bei")
        assertEquals(listOf("bei", null), response?.blanks)
        assertEquals(1, FillBlankLogic.nextEmptyIndex(multi, response, 0))

        response = FillBlankLogic.fill(response, multi, 1, "wan")
        assertEquals(listOf("bei", "wan"), response?.blanks)
        assertNull(FillBlankLogic.nextEmptyIndex(multi, response, 1))
        assertNull(FillBlankLogic.firstEmptyIndex(multi, response))
        assertEquals(listOf("ge"), FillBlankLogic.available(multi, response).map { it.id })
    }

    @Test
    fun 先填后面的空再跳回前面的空() {
        var response = FillBlankLogic.fill(null, multi, 1, "wan")
        assertEquals(listOf(null, "wan"), response?.blanks)
        assertEquals(0, FillBlankLogic.nextEmptyIndex(multi, response, 1))

        response = FillBlankLogic.fill(response, multi, 0, "bei")
        assertEquals(listOf("bei", "wan"), response?.blanks)
        assertNull(FillBlankLogic.nextEmptyIndex(multi, response, 0))
    }

    @Test
    fun 已填的空可以替换_旧词回到候选区() {
        var response = FillBlankLogic.fill(null, multi, 0, "bei")
        response = FillBlankLogic.fill(response, multi, 0, "ge")

        assertEquals(listOf("ge", null), response?.blanks)
        assertEquals(listOf("bei", "wan"), FillBlankLogic.available(multi, response).map { it.id })

        response = FillBlankLogic.fill(response, multi, 0, "bei")
        assertEquals(listOf("bei", null), response?.blanks)
        assertEquals(listOf("wan", "ge"), FillBlankLogic.available(multi, response).map { it.id })
    }

    @Test
    fun 两空只填一个时上报null_全部填完才上报完整作答() {
        var response = FillBlankLogic.fill(null, multi, 0, "bei")
        assertEquals(listOf("bei", null), response?.blanks)
        assertNull(FillBlankLogic.completeResponse(multi, response))

        response = FillBlankLogic.fill(response, multi, 1, "wan")
        assertEquals(listOf("bei", "wan"), response?.blanks)
        assertEquals(response, FillBlankLogic.completeResponse(multi, response))
    }

    @Test
    fun 取回已填的词后候选区恢复_未填满时上报null() {
        var response = FillBlankLogic.fill(null, multi, 0, "bei")
        response = FillBlankLogic.fill(response, multi, 1, "wan")
        assertEquals(response, FillBlankLogic.completeResponse(multi, response))

        val cleared = FillBlankLogic.clear(response, multi, 1)
        assertEquals(listOf("bei", null), cleared?.blanks)
        assertEquals(listOf("wan", "ge"), FillBlankLogic.available(multi, cleared).map { it.id })
        assertNull(FillBlankLogic.completeResponse(multi, cleared))

        val empty = FillBlankLogic.clear(cleared, multi, 0)
        assertNull(FillBlankLogic.completeResponse(multi, empty))
        assertEquals(3, FillBlankLogic.available(multi, empty).size)
    }

    @Test
    fun 未知空和未知候选词不会产生非法作答() {
        val response = FillBlankLogic.fill(null, multi, 0, "bei")
        assertEquals(response, FillBlankLogic.fill(response, multi, 2, "ge"))
        assertEquals(response, FillBlankLogic.fill(response, multi, 0, "unknown"))
        assertEquals(response, FillBlankLogic.clear(response, multi, 5))
        // 同一个候选词不能同时出现在两个空里
        assertEquals(response, FillBlankLogic.fill(response, multi, 1, "bei"))
    }

    @Test
    fun 检查后按per_blank标准答案逐空标对错() {
        val result = ScoreResult.Graded(
            0.5,
            detail = buildJsonObject {
                put(
                    "expected",
                    buildJsonArray {
                        add(buildJsonArray { add(JsonPrimitive("bei")) })
                        add(buildJsonArray { add(JsonPrimitive("wan")); add(JsonPrimitive("ben")) })
                    },
                )
            },
        )
        val accepted = FillBlankLogic.acceptedAnswers(result)
        assertEquals(setOf("bei"), accepted[0])
        assertEquals(setOf("wan", "ben"), accepted[1])
        assertEquals(FillMark.Right, FillBlankLogic.mark("bei", accepted[0]))
        assertEquals(FillMark.Right, FillBlankLogic.mark("ben", accepted[1]))
        assertEquals(FillMark.Wrong, FillBlankLogic.mark("ge", accepted[0]))
        assertEquals(FillMark.None, FillBlankLogic.mark(null, accepted[0]))
        assertEquals(FillMark.None, FillBlankLogic.mark("bei", emptySet()))
        assertTrue(FillBlankLogic.acceptedAnswers(null).isEmpty())
    }

    @Test
    fun 填空题不点选即交() {
        assertFalse(FillBlankPlugin.submitOnSelect)
    }

    @Test
    fun 标准答案按顺序填回句子() {
        val expected = buildJsonArray {
            add(buildJsonArray { add(JsonPrimitive("bei")) })
        }
        assertEquals("我想喝一杯茶。", FillBlankPlugin.answerText(sample, expected))

        val multiExpected = buildJsonArray {
            add(buildJsonArray { add(JsonPrimitive("bei")) })
            add(buildJsonArray { add(JsonPrimitive("wan")); add(JsonPrimitive("ge")) })
        }
        assertEquals("我喝一杯茶，他喝一碗水。", FillBlankPlugin.answerText(multi, multiExpected))
    }

    @Test
    fun 多个可接受答案取第一个填回句子() {
        val expected = buildJsonArray {
            add(buildJsonArray { add(JsonPrimitive("wan")); add(JsonPrimitive("bei")) })
        }
        assertEquals("我想喝一碗茶。", FillBlankPlugin.answerText(sample, expected))
    }

    @Test
    fun 拼不出句子时退回各空答案顿号连接() {
        val noBlank = FillBlankPayload(
            sentence = listOf(FillSentenceChar("我"), FillSentenceChar("。")),
            candidates = sample.candidates,
            blankCount = 1,
        )
        val expected = buildJsonArray {
            add(buildJsonArray { add(JsonPrimitive("bei")) })
        }
        assertEquals("杯", FillBlankPlugin.answerText(noBlank, expected))
    }

    @Test
    fun 填空坏数据返回null不崩溃() {
        assertNull(FillBlankPlugin.answerText(sample, JsonPrimitive("bei")))
        assertNull(FillBlankPlugin.answerText(sample, JsonObject(emptyMap())))
        assertNull(FillBlankPlugin.answerText(sample, buildJsonArray {}))
        assertNull(FillBlankPlugin.answerText(sample, buildJsonArray { add(buildJsonArray {}) }))
        assertNull(FillBlankPlugin.answerText(sample, buildJsonArray { add(buildJsonArray { add(JsonPrimitive("unknown")) }) }))
        assertNull(FillBlankPlugin.answerText(sample, buildJsonArray { add(buildJsonArray { add(JsonPrimitive(7)) }) }))
    }

    @Test
    fun 词库候选透传图片音频_纯图纯音不按缺文字跳过() {
        val decoded = FillBlankPlugin.decode(
            buildJsonObject {
                put("layout", "cloze")
                put(
                    "sentence",
                    buildJsonArray {
                        add(char("我"))
                        add(
                            buildJsonObject {
                                put("blank", 0)
                                put("id", "bl_1")
                                put("mode", "bank")
                            },
                        )
                        add(char("茶"))
                    },
                )
                put(
                    "bank",
                    buildJsonArray {
                        add(
                            buildJsonObject {
                                put("id", "c1")
                                put("image", buildJsonObject { put("url", "u/rice.png") })
                                put("imageAlt", "米饭图")
                            },
                        )
                        add(
                            buildJsonObject {
                                put("id", "c2")
                                put("audio", buildJsonObject { put("url", "u/tea.wav") })
                            },
                        )
                    },
                )
            },
        )
        val imageOnly = decoded.bank[0]
        assertNull(imageOnly.text)
        assertEquals("u/rice.png", imageOnly.image?.url)
        assertEquals("米饭图", imageOnly.imageAlt)
        assertEquals("米饭图", imageOnly.label)
        val audioOnly = decoded.bank[1]
        assertNull(audioOnly.text)
        assertEquals("u/tea.wav", audioOnly.audio?.url)
        assertEquals("c2", audioOnly.label)
    }

    @Test
    fun 文案表三种语言键完整() {
        assertTrue(FillBlankStrings.problems().isEmpty(), FillBlankStrings.problems().joinToString())
    }
}
