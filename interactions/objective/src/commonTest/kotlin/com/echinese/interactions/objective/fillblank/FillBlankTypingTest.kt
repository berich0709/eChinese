package com.echinese.interactions.objective.fillblank

import com.echinese.core.designsystem.i18n.problems
import com.echinese.core.model.score.ScoreResult
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * 填空的打字作答形态（CT-2）：后端 cloze 的 input 空与 input 组件的单空形态。
 * 覆盖解码、文本作答、完成判定、逐空标记、标准答案回填和编码往返；候选词形态的回归在 FillBlankPluginTest。
 */
class FillBlankTypingTest {
    private fun char(c: String, pinyin: String? = null) = buildJsonObject {
        put("c", c)
        if (pinyin != null) put("pinyin", pinyin)
    }

    private fun blank(index: Int, input: Boolean = false, mode: String? = null) = buildJsonObject {
        put("blank", index)
        if (input) put("input", true)
        if (mode != null) put("inputMode", mode)
    }

    private fun candidate(id: String, text: String) = buildJsonObject {
        put("id", id)
        put("text", text)
    }

    /** 混合形态：空 0 是打字空，空 1 是点选空。 */
    private val mixed = FillBlankPlugin.decode(
        buildJsonObject {
            put(
                "sentence",
                buildJsonArray {
                    add(blank(0, input = true))
                    add(char("是"))
                    add(blank(1))
                    add(char("。"))
                },
            )
            put("candidates", buildJsonArray { add(candidate("ren", "中国人")); add(candidate("laoshi", "老师")) })
        },
    )

    /** input 组件的形态：单空打字，没有候选词、没有句子文字。 */
    private val single = FillBlankPlugin.decode(
        buildJsonObject {
            put("sentence", buildJsonArray { add(blank(0, input = true, mode = "number")) })
        },
    )

    @Test
    fun 打字空与点选空分别解码() {
        assertEquals(2, mixed.blankCount)
        assertEquals(setOf(0), mixed.inputBlankIndices)
        assertEquals(1, mixed.selectBlankCount)
        assertTrue(mixed.isInput(0))
        assertFalse(mixed.isInput(1))
        assertEquals(listOf("ren", "laoshi"), mixed.candidates.map { it.id })
    }

    @Test
    fun 单空打字没有候选词也能解码并声明数字键盘() {
        assertEquals(1, single.blankCount)
        assertEquals(setOf(0), single.inputBlankIndices)
        assertEquals(0, single.selectBlankCount)
        assertTrue(single.candidates.isEmpty())
        assertEquals("number", single.inputModeOf(0))
        assertNull(mixed.inputModeOf(0))
    }

    @Test
    fun 打字和点选都填满才算完整作答() {
        var response = FillBlankLogic.setText(null, mixed, 0, "好")
        assertEquals(listOf("好", null), response?.blanks)
        assertNull(FillBlankLogic.completeResponse(mixed, response))
        // 自动跳空只看点选空：打字空不参与候选词放置。
        assertEquals(1, FillBlankLogic.firstEmptyIndex(mixed, response))

        response = FillBlankLogic.fill(response, mixed, 1, "ren")
        assertEquals(FillBlankResponse(listOf("好", "ren")), FillBlankLogic.completeResponse(mixed, response))
    }

    @Test
    fun 候选词不能填进打字空_清空也不作用于打字空() {
        val response = FillBlankLogic.setText(null, mixed, 0, "好")
        assertEquals(response, FillBlankLogic.fill(response, mixed, 0, "ren"))
        assertEquals(response, FillBlankLogic.clear(response, mixed, 0))
        // 打字空只有一个；点选空 1 仍然可以被清空。
        assertEquals(listOf("好", null), FillBlankLogic.clear(response, mixed, 1)?.blanks)
    }

    @Test
    fun 输入文本不算用掉候选词() {
        val response = FillBlankLogic.setText(null, mixed, 0, "ren")
        assertEquals(listOf("ren", "laoshi"), FillBlankLogic.available(mixed, response).map { it.id })
    }

    @Test
    fun 标准答案里打字空直接用文本_点选空换成词() {
        val expected = buildJsonArray {
            add(buildJsonArray { add(JsonPrimitive("好")) })
            add(buildJsonArray { add(JsonPrimitive("ren")); add(JsonPrimitive("laoshi")) })
        }
        assertEquals("好是中国人。", FillBlankPlugin.answerText(mixed, expected))
    }

    @Test
    fun 逐空标记优先用判分结果的results() {
        val result = ScoreResult.Graded(
            0.5,
            detail = buildJsonObject {
                put(
                    "expected",
                    buildJsonArray {
                        add(buildJsonArray { add(JsonPrimitive("好")) })
                        add(buildJsonArray { add(JsonPrimitive("ren")) })
                    },
                )
                put(
                    "results",
                    buildJsonArray { add(JsonPrimitive(true)); add(JsonPrimitive(false)) },
                )
            },
        )
        val results = FillBlankLogic.blankResults(result)
        assertEquals(listOf(true, false), results)
        assertEquals(FillMark.Right, FillBlankLogic.mark("好", emptySet(), results[0]))
        assertEquals(FillMark.Wrong, FillBlankLogic.mark("laoshi", setOf("ren"), results[1]))
        assertNull(results.getOrNull(2))
        assertTrue(FillBlankLogic.blankResults(ScoreResult.Graded(0.0)).isEmpty())
    }

    @Test
    fun 编码解码往返保留打字文本() {
        val response = FillBlankResponse(listOf("好", "ren"))
        val encoded = FillBlankPlugin.encodeResponse(response)
        assertEquals("""["好","ren"]""", (encoded["blanks"] as JsonArray).toString())
        assertEquals(response, FillBlankPlugin.decodeResponse(encoded))
    }

    @Test
    fun 空文本按未作答() {
        val touched = FillBlankLogic.setText(null, mixed, 0, "")
        assertEquals(listOf(null, null), touched?.blanks)
        assertNull(FillBlankLogic.completeResponse(mixed, touched))
    }

    @Test
    fun 打字空的payload缺少候选词时不报错_但点选空仍要求候选词() {
        // 混合形态只写一个候选词（点选空 1 个）是合法的。
        val one = FillBlankPlugin.decode(
            buildJsonObject {
                put("sentence", buildJsonArray { add(blank(0, input = true)); add(blank(1)) })
                put("candidates", buildJsonArray { add(candidate("ren", "中国人")) })
            },
        )
        assertEquals(1, one.candidates.size)
        // 两个点选空只给一个候选词仍然报错（与既有校验一致）。
        val bad = runCatching {
            FillBlankPlugin.decode(
                buildJsonObject {
                    put("sentence", buildJsonArray { add(blank(0)); add(blank(1)) })
                    put("candidates", buildJsonArray { add(candidate("ren", "中国人")) })
                },
            )
        }
        assertTrue(bad.isFailure)
    }

    @Test
    fun 文案表有打字空的序号占位() {
        assertEquals("Blank {0}", FillBlankStrings.en["fillblank.blank"])
        assertEquals("第 {0} 空", FillBlankStrings.zh["fillblank.blank"])
        assertEquals("Bagian {0}", FillBlankStrings.id["fillblank.blank"])
        assertTrue(FillBlankStrings.problems().isEmpty(), FillBlankStrings.problems().joinToString())
    }

    @Test
    fun 未知类型payload字段被忽略() {
        // 后端 cloze 的空位对象还带 id / mode；插件只读自己需要的字段。
        val decoded = FillBlankPlugin.decode(
            JsonObject(
                mapOf(
                    "sentence" to buildJsonArray { add(blank(0, input = true)); add(char("好")) },
                    "candidates" to JsonArray(emptyList()),
                    "translation" to JsonObject(mapOf("zh" to JsonPrimitive("你好"))),
                ),
            ),
        )
        assertEquals("你好", decoded.translation?.get("zh"))
    }
}
