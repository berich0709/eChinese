package com.echinese.interactions.objective.fillblank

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

/**
 * CC-2 新版填空（layout=cloze）：共享词库候选可复用、select 空各自的候选、
 * 示例空预填不可操作且不计分、按空 id 编码作答、从 cloze 判分结果逐空标对错。
 * 池布局（旧演示题）回归在 FillBlankPluginTest / FillBlankTypingTest。
 */
class FillBlankClozeTest {
    private fun char(c: String) = buildJsonObject { put("c", c) }

    private fun candidate(id: String, text: String, pinyin: String? = null) = buildJsonObject {
        put("id", id)
        put("text", text)
        if (pinyin != null) put("pinyin", pinyin)
    }

    private fun blank(
        index: Int,
        id: String,
        mode: String,
        example: Boolean = false,
        prefill: String? = null,
        candidates: List<JsonObject> = emptyList(),
    ) = buildJsonObject {
        put("blank", index)
        put("id", id)
        put("mode", mode)
        if (example) {
            put("example", true)
            if (prefill != null) put("prefill", prefill)
        }
        if (candidates.isNotEmpty()) put("candidates", buildJsonArray { candidates.forEach { add(it) } })
    }

    /** 0 示例 bank、1 计分 input、2 计分 bank、3 计分 select、4 计分 bank（词库 / select 候选不重叠）。 */
    private val cloze = FillBlankPlugin.decode(
        buildJsonObject {
            put("layout", "cloze")
            put(
                "sentence",
                buildJsonArray {
                    add(char("我"))
                    add(blank(0, "bl_ex", "bank", example = true, prefill = "爱"))
                    add(char("，"))
                    add(blank(1, "bl_in", "input"))
                    add(char("，"))
                    add(blank(2, "bl_bank", "bank"))
                    add(char("，"))
                    add(
                        blank(
                            3,
                            "bl_sel",
                            "select",
                            candidates = listOf(candidate("opt_c1", "天气", "tiānqì"), candidate("opt_c2", "心情")),
                        ),
                    )
                    add(char("，"))
                    add(blank(4, "bl_bank2", "bank"))
                    add(char("。"))
                },
            )
            put(
                "bank",
                buildJsonArray {
                    add(candidate("opt_a", "是", "shì"))
                    add(candidate("opt_b", "有", "yǒu"))
                },
            )
            put("translation", buildJsonObject { put("id", "Saya cinta membaca.") })
        },
    )

    @Test
    fun 解码cloze布局_空位模式词库候选与示例空预填() {
        assertTrue(cloze.isCloze)
        assertEquals(FillBlankLayout.Cloze, cloze.layout)
        assertEquals(5, cloze.blankCount)
        assertEquals(listOf("opt_a", "opt_b"), cloze.bank.map { it.id })
        assertEquals("Saya cinta membaca.", cloze.translation?.get("id"))
        assertTrue(cloze.candidates.isEmpty(), "cloze 布局不把候选词放进池")
        assertEquals(FillBlankMode.Bank, cloze.blankAt(0)?.mode)
        assertTrue(cloze.blankAt(0)?.example == true)
        assertEquals("爱", cloze.blankAt(0)?.prefill)
        assertEquals(FillBlankMode.Input, cloze.blankAt(1)?.mode)
        assertEquals(FillBlankMode.Bank, cloze.blankAt(2)?.mode)
        assertEquals(FillBlankMode.Select, cloze.blankAt(3)?.mode)
        assertEquals(listOf("opt_c1", "opt_c2"), cloze.blankAt(3)?.candidates?.map { it.id })
        // 示例空不计分、不编号、不参与打字。
        assertEquals(setOf(1), cloze.inputBlankIndices)
        assertEquals(listOf(2, 3, 4), cloze.choiceBlankIndices)
        assertEquals(listOf(1, 2, 3, 4), cloze.gradedBlankIndices)
        assertEquals(0, cloze.gradedOrdinalOf(0))
        assertEquals(1, cloze.gradedOrdinalOf(1))
        assertEquals(4, cloze.gradedOrdinalOf(4))
        assertEquals("天气", cloze.candidateById("opt_c1")?.text)
        assertEquals("shì", cloze.candidateById("opt_a")?.pinyin)
    }

    @Test
    fun 没有layout时仍是旧池布局() {
        val pooled = FillBlankPlugin.decode(
            buildJsonObject {
                put("sentence", buildJsonArray { add(blank(0, "", "select")) ; add(char("。")) })
                put("candidates", buildJsonArray { add(candidate("bei", "杯")) })
            },
        )
        // cloze 布局要求 id；旧池布局的空怎么写都行，这里只验证没有 layout 字段时不会被当成 cloze。
        assertFalse(pooled.isCloze)
        assertEquals(FillBlankLayout.Pool, pooled.layout)
    }

    @Test
    fun 作答按空id编码解码往返_旧列表格式不变() {
        val response = FillBlankResponse(
            byId = linkedMapOf("bl_in" to "好", "bl_bank" to "opt_a", "bl_sel" to "opt_c1", "bl_bank2" to "opt_a"),
        )
        val encoded = FillBlankPlugin.encodeResponse(response)
        assertEquals(
            """{"blanks":{"bl_in":"好","bl_bank":"opt_a","bl_sel":"opt_c1","bl_bank2":"opt_a"}}""",
            encoded.toString(),
        )
        assertEquals(response, FillBlankPlugin.decodeResponse(encoded))

        // 旧池布局仍是列表。
        val old = FillBlankResponse(listOf("bei", null))
        assertEquals("""["bei",null]""", (FillBlankPlugin.encodeResponse(old)["blanks"] as JsonArray).toString())
        assertEquals(old, FillBlankPlugin.decodeResponse(FillBlankPlugin.encodeResponse(old)))
        assertEquals(FillBlankResponse(), FillBlankPlugin.decodeResponse(JsonObject(emptyMap())))
    }

    @Test
    fun 词库候选可复用_同一候选能填进两个bank空_已用次数角标计用户作答() {
        var response = FillBlankLogic.fill(null, cloze, 2, "opt_a")
        assertEquals(mapOf("bl_bank" to "opt_a"), response?.byId)
        // 词库候选没有被移走：把同一个词再填给第二个 bank 空。
        response = FillBlankLogic.fill(response, cloze, 4, "opt_a")
        assertEquals(mapOf("bl_bank" to "opt_a", "bl_bank2" to "opt_a"), response?.byId)
        assertEquals(2, FillBlankLogic.usedCounts(cloze, response)["opt_a"])
        // 再填一次 select 空：它用自己空里的候选，和词库分开。
        response = FillBlankLogic.fill(response, cloze, 3, "opt_c1")
        assertEquals("opt_c1", response?.byId?.get("bl_sel"))
        // 词库里的词不能填进 select 空，select 的候选也不能填进词库空。
        assertEquals(response, FillBlankLogic.fill(response, cloze, 3, "opt_a"))
        assertEquals(response, FillBlankLogic.fill(response, cloze, 2, "opt_c1"))
        // 示例空、打字空都不可点选填入。
        assertEquals(response, FillBlankLogic.fill(response, cloze, 0, "opt_a"))
        assertEquals(response, FillBlankLogic.fill(response, cloze, 1, "opt_a"))
        // 词库（payload）本身一直保留全部候选（含干扰项）。
        assertEquals(listOf("opt_a", "opt_b"), cloze.bank.map { it.id })
        assertEquals(listOf("opt_c1", "opt_c2"), cloze.blankAt(3)?.candidates?.map { it.id })
    }

    @Test
    fun 示例空不参与完成判定_全部计分空填满才上报() {
        var response = FillBlankLogic.fill(null, cloze, 2, "opt_a")
        assertNull(FillBlankLogic.completeResponse(cloze, response))
        response = FillBlankLogic.fill(response, cloze, 4, "opt_a")
        response = FillBlankLogic.fill(response, cloze, 3, "opt_c1")
        assertNull(FillBlankLogic.completeResponse(cloze, response), "还差打字空")
        response = FillBlankLogic.setText(response, cloze, 1, "好")
        val complete = FillBlankLogic.completeResponse(cloze, response)
        assertEquals(
            mapOf("bl_in" to "好", "bl_bank" to "opt_a", "bl_sel" to "opt_c1", "bl_bank2" to "opt_a"),
            complete?.byId,
        )
        assertNull(complete?.byId?.get("bl_ex"), "示例空不进作答")

        // 只有空白字符的打字空按未作答（与后端 isClozeComplete 的 trim 一致）。
        assertNull(FillBlankLogic.completeResponse(cloze, FillBlankLogic.setText(response, cloze, 1, "  ")))
        // 清空一个空就变回不完整；示例空的预填不能补上计分空。
        val cleared = FillBlankLogic.clear(response, cloze, 2)
        assertNull(cleared?.byId?.get("bl_bank"))
        assertNull(FillBlankLogic.completeResponse(cloze, cleared))
        assertEquals(1, FillBlankLogic.usedCounts(cloze, cleared)["opt_a"])
        // 取回示例空 / 打字空的请求不改变作答。
        assertEquals(response, FillBlankLogic.clear(response, cloze, 0))
        assertEquals(response, FillBlankLogic.clear(response, cloze, 1))
    }

    @Test
    fun 检查后按cloze结果逐空标对错_示例空不标() {
        val result = ScoreResult.Graded(
            3.0,
            max = 4.0,
            detail = buildJsonObject {
                put(
                    "expected",
                    buildJsonObject {
                        put(
                            "blanks",
                            buildJsonObject {
                                put("bl_in", "好")
                                put("bl_bank", "opt_a")
                                put("bl_sel", "opt_c1")
                                put("bl_bank2", "opt_a")
                            },
                        )
                    },
                )
                put(
                    "results",
                    buildJsonObject {
                        put(
                            "blanks",
                            buildJsonObject {
                                put("bl_in", true)
                                put("bl_bank", false)
                                put("bl_sel", true)
                                put("bl_bank2", true)
                            },
                        )
                    },
                )
            },
        )
        val expected = FillBlankLogic.expectedById(result)
        assertFalse(expected.containsKey("bl_ex"), "示例空不进标准答案")
        assertEquals("opt_a", expected["bl_bank"])
        val results = FillBlankLogic.resultsById(result)
        assertFalse(results.containsKey("bl_ex"), "示例空不标对错")
        assertEquals(false, results["bl_bank"])
        assertEquals(FillMark.Right, FillBlankLogic.mark("好", setOf("好"), results["bl_in"]))
        assertEquals(
            FillMark.Wrong,
            FillBlankLogic.mark("opt_b", setOf(expected.getValue("bl_bank")), results["bl_bank"]),
        )
        assertEquals(FillMark.None, FillBlankLogic.mark(null, setOf("opt_a"), results["bl_bank"]))
        assertTrue(FillBlankLogic.expectedById(null).isEmpty())
        assertTrue(FillBlankLogic.resultsById(null).isEmpty())
    }

    @Test
    fun cloze标准答案按空id回填句子_示例空用预填文字() {
        val expected = buildJsonObject {
            put(
                "blanks",
                buildJsonObject {
                    put("bl_in", "好")
                    put("bl_bank", "opt_a")
                    put("bl_sel", "opt_c1")
                    put("bl_bank2", "opt_a")
                },
            )
        }
        assertEquals("我爱，好，是，天气，是。", FillBlankPlugin.answerText(cloze, expected))
        // 缺一个计分空的答案或候选找不到时返回 null。
        assertNull(FillBlankPlugin.answerText(cloze, JsonObject(emptyMap())))
        val unknown = buildJsonObject {
            put(
                "blanks",
                buildJsonObject {
                    put("bl_in", "好")
                    put("bl_bank", "opt_missing")
                    put("bl_sel", "opt_c1")
                    put("bl_bank2", "opt_a")
                },
            )
        }
        assertNull(FillBlankPlugin.answerText(cloze, unknown))
    }

    @Test
    fun 非法cloze载荷抛PayloadException() {
        fun payload(block: kotlinx.serialization.json.JsonObjectBuilder.() -> Unit) =
            buildJsonObject {
                put("layout", "cloze")
                put("sentence", buildJsonArray { add(blank(0, "bl_a", "input")) })
                put("bank", buildJsonArray { add(candidate("opt_a", "甲")) })
                block()
            }

        // 未知布局。
        assertFailsWith<PayloadException> {
            FillBlankPlugin.decode(buildJsonObject { put("layout", "rows") })
        }
        // 缺 id。
        assertFailsWith<PayloadException> {
            FillBlankPlugin.decode(
                buildJsonObject {
                    put("layout", "cloze")
                    put("sentence", buildJsonArray { add(buildJsonObject { put("blank", 0); put("mode", "input") }) })
                },
            )
        }
        // 未知 mode。
        assertFailsWith<PayloadException> {
            FillBlankPlugin.decode(
                buildJsonObject {
                    put("layout", "cloze")
                    put(
                        "sentence",
                        buildJsonArray {
                            add(buildJsonObject { put("blank", 0); put("id", "bl_a"); put("mode", "drag") })
                        },
                    )
                },
            )
        }
        // select 空没有候选。
        assertFailsWith<PayloadException> {
            FillBlankPlugin.decode(
                buildJsonObject {
                    put("layout", "cloze")
                    put(
                        "sentence",
                        buildJsonArray { add(blank(0, "bl_a", "select")) },
                    )
                },
            )
        }
        // 示例空没有预填文字。
        assertFailsWith<PayloadException> {
            FillBlankPlugin.decode(
                buildJsonObject {
                    put("layout", "cloze")
                    put(
                        "sentence",
                        buildJsonArray { add(blank(0, "bl_a", "input", example = true)) },
                    )
                },
            )
        }
        // 没有计分空。
        assertFailsWith<PayloadException> {
            FillBlankPlugin.decode(
                buildJsonObject {
                    put("layout", "cloze")
                    put(
                        "sentence",
                        buildJsonArray { add(blank(0, "bl_a", "input", example = true, prefill = "好")) },
                    )
                },
            )
        }
        // bank 空却没有词库。
        assertFailsWith<PayloadException> {
            FillBlankPlugin.decode(
                buildJsonObject {
                    put("layout", "cloze")
                    put("sentence", buildJsonArray { add(blank(0, "bl_a", "bank")) })
                },
            )
        }
        // 空 id 重复。
        assertFailsWith<PayloadException> {
            FillBlankPlugin.decode(
                buildJsonObject {
                    put("layout", "cloze")
                    put(
                        "sentence",
                        buildJsonArray {
                            add(blank(0, "bl_a", "input"))
                            add(blank(1, "bl_a", "input"))
                        },
                    )
                },
            )
        }
        // 合法的最小载荷能解码。
        val minimal = FillBlankPlugin.decode(payload { })
        assertEquals(1, minimal.blankCount)
    }
}
