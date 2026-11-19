package com.echinese.interactions.objective.charcompose

import com.echinese.core.designsystem.i18n.problems
import com.echinese.core.model.score.ScoreResult
import com.echinese.engine.step.api.PayloadException
import com.echinese.engine.step.api.StepMode
import com.echinese.engine.step.api.StepPhase
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonNull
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

class CharComposePluginTest {
    private fun part(id: String, text: String, pinyin: String? = null) = buildJsonObject {
        put("id", id)
        put("text", text)
        if (pinyin != null) put("pinyin", pinyin)
    }

    private fun payload(
        structure: String = "left_right",
        result: String = "喝",
        parts: List<JsonObject>,
    ) = buildJsonObject {
        put("structure", structure)
        put("result", result)
        put(
            "target",
            buildJsonObject {
                put("pinyin", "hē")
                put(
                    "meaning",
                    buildJsonObject {
                        put("id", "minum")
                        put("en", "drink")
                        put("zh", "喝")
                    },
                )
            },
        )
        put("parts", buildJsonArray { parts.forEach { add(it) } })
    }

    /** 与 core/model/src/commonTest/resources/steps/char_compose.json 同构：5 个候选部件，正确答案 口 + 曷。 */
    private val sample = CharComposePlugin.decode(
        payload(
            parts = listOf(
                part("p1", "氵"),
                part("p2", "曷"),
                part("p3", "口"),
                part("p4", "可"),
                part("p5", "亻"),
            ),
        ),
    )

    private val correct = CharComposeResponse(listOf("p3", "p2"))

    @Test
    fun 解码保留结构与目标提示() {
        assertEquals(ComposeStructure.LeftRight, sample.structure)
        assertEquals("喝", sample.result)
        assertEquals(5, sample.parts.size)
        assertEquals("hē", sample.target?.pinyin)
        assertEquals("minum", sample.target?.meaning?.get("id"))
        assertEquals("drink", sample.target?.meaning?.get("en"))
    }

    @Test
    fun 三种结构都能解码() {
        val topBottom = CharComposePlugin.decode(
            payload(structure = "top_bottom", parts = listOf(part("a", "宀"), part("b", "子"))),
        )
        val enclose = CharComposePlugin.decode(
            payload(structure = "enclose", parts = listOf(part("a", "囗"), part("b", "玉"))),
        )
        assertEquals(ComposeStructure.TopBottom, topBottom.structure)
        assertEquals(ComposeStructure.Enclose, enclose.structure)
        assertEquals(2, ComposeStructure.LeftRight.slotCount)
        assertEquals(2, ComposeStructure.TopBottom.slotCount)
    }

    @Test
    fun 解码非法payload抛PayloadException() {
        assertFailsWith<PayloadException> { CharComposePlugin.decode(JsonObject(emptyMap())) }
        assertFailsWith<PayloadException> {
            CharComposePlugin.decode(payload(structure = "diagonal", parts = listOf(part("a", "口"), part("b", "曷"))))
        }
        assertFailsWith<PayloadException> {
            CharComposePlugin.decode(
                buildJsonObject {
                    put("structure", "left_right")
                    put("parts", buildJsonArray { add(part("a", "口")); add(part("b", "曷")) })
                },
            )
        }
        assertFailsWith<PayloadException> {
            CharComposePlugin.decode(
                buildJsonObject {
                    put("structure", "left_right")
                    put("result", "喝")
                    put("parts", buildJsonArray { add(part("a", "口")) })
                },
            )
        }
        assertFailsWith<PayloadException> {
            CharComposePlugin.decode(
                payload(parts = listOf(part("same", "口"), part("same", "曷"))),
            )
        }
    }

    @Test
    fun 编码解码往返() {
        val encoded = CharComposePlugin.encodeResponse(correct)
        val order = (encoded["order"] as JsonArray).map { (it as JsonPrimitive).content }
        assertEquals(listOf("p3", "p2"), order)
        assertEquals(correct, CharComposePlugin.decodeResponse(encoded))
    }

    @Test
    fun 缺少order的解码降级为空作答() {
        assertEquals(CharComposeResponse(emptyList()), CharComposePlugin.decodeResponse(JsonObject(emptyMap())))
    }

    @Test
    fun 点部件填入第一个空槽之后再点槽位取回() {
        var response: CharComposeResponse? = null
        response = CharComposeLogic.place(response, sample, "p3")
        assertEquals(listOf("p3"), response?.order)
        assertEquals(listOf("p3", null), CharComposeLogic.slots(sample, response).map { it?.id })

        response = CharComposeLogic.place(response, sample, "p2")
        assertEquals(listOf("p3", "p2"), response?.order)
        assertEquals(listOf("p3", "p2"), CharComposeLogic.slots(sample, response).map { it?.id })

        response = CharComposeLogic.remove(response, "p3")
        assertEquals(listOf("p2"), response?.order)
        assertEquals(listOf("p2", null), CharComposeLogic.slots(sample, response).map { it?.id })

        response = CharComposeLogic.remove(response, "p2")
        assertNull(response)
    }

    @Test
    fun 槽位未填满时上报null_填满后才产生完整作答() {
        val one = CharComposeLogic.place(null, sample, "p3")
        assertEquals(listOf("p3"), one?.order)
        assertNull(CharComposeLogic.completeResponse(one, sample))

        val two = CharComposeLogic.place(one, sample, "p2")
        assertEquals(CharComposeResponse(listOf("p3", "p2")), CharComposeLogic.completeResponse(two, sample))

        assertNull(CharComposeLogic.completeResponse(null, sample))
        assertNull(CharComposeLogic.completeResponse(CharComposeLogic.remove(two, "p3"), sample))
    }

    @Test
    fun 未知部件和重复放入不会产生非法作答() {
        assertNull(CharComposeLogic.place(null, sample, "unknown"))
        val once = CharComposeLogic.place(null, sample, "p3")
        assertEquals(once, CharComposeLogic.place(once, sample, "p3"))
        assertEquals(once, CharComposeLogic.remove(once, "unknown"))
    }

    @Test
    fun 槽位填满后不再接受新部件() {
        val full = CharComposeLogic.place(correct, sample, "p1")
        assertEquals(correct, full)
        assertEquals(listOf("p1", "p4", "p5"), CharComposeLogic.available(sample, correct).map { it.id })
        assertEquals(listOf("p3", "p2"), CharComposeLogic.slots(sample, correct).map { it?.id })
    }

    @Test
    fun 检查通过才显示合成字且考试模式不显示() {
        val correctResult = ScoreResult.Graded(1.0)
        val wrongResult = ScoreResult.Graded(0.0)
        assertFalse(CharComposeLogic.showsComposed(StepPhase.Answering, correctResult, StepMode.Learn))
        assertTrue(CharComposeLogic.showsComposed(StepPhase.Checked, correctResult, StepMode.Learn))
        assertTrue(CharComposeLogic.showsComposed(StepPhase.Locked, correctResult, StepMode.Review))
        assertFalse(CharComposeLogic.showsComposed(StepPhase.Checked, wrongResult, StepMode.Learn))
        assertFalse(CharComposeLogic.showsComposed(StepPhase.Checked, correctResult, StepMode.Exam))
    }

    @Test
    fun 组字题不点选即交() {
        assertFalse(CharComposePlugin.submitOnSelect)
    }

    @Test
    fun 标准答案返回目标汉字() {
        val expected = buildJsonArray {
            add(JsonPrimitive("p3"))
            add(JsonPrimitive("p2"))
        }
        assertEquals("喝", CharComposePlugin.answerText(sample, expected))
    }

    @Test
    fun 取不到目标汉字时返回null() {
        assertNull(CharComposePlugin.answerText(sample.copy(result = ""), JsonObject(emptyMap())))
        assertNull(CharComposePlugin.answerText(sample.copy(result = " "), JsonNull))
    }

    @Test
    fun 文案表三种语言键完整() {
        assertTrue(CharComposeStrings.problems().isEmpty(), CharComposeStrings.problems().joinToString())
    }
}
