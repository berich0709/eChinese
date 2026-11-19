package com.echinese.interactions.objective.reorder

import com.echinese.core.designsystem.i18n.problems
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

class ReorderPluginTest {
    private fun token(id: String, text: String, pinyin: String? = null) = buildJsonObject {
        put("id", id)
        put("text", text)
        if (pinyin != null) put("pinyin", pinyin)
    }

    private fun payload(vararg tokens: JsonObject) = buildJsonObject {
        put("tokens", buildJsonArray { tokens.forEach { add(it) } })
    }

    /** 与 core/model/src/commonTest/resources/steps/reorder.json 同构：正确答案 5 个词 + 干扰词「茶」。 */
    private val sample = ReorderPlugin.decode(
        payload(
            token("t2", "我", "wǒ"),
            token("t5", "要", "yào"),
            token("t6", "一", "yì"),
            token("t3", "碗", "wǎn"),
            token("t1", "面条", "miàntiáo"),
            token("t4", "茶", "chá"),
        ),
    )

    private val correctOrder = listOf("t2", "t5", "t6", "t3", "t1")

    @Test
    fun 解码保留候选词拼音和干扰词() {
        assertEquals(6, sample.tokens.size)
        assertEquals(ReorderToken("t1", "面条", "miàntiáo"), sample.tokens[4])
        assertEquals("茶", sample.tokens[5].text)
    }

    @Test
    fun 解码缺少拼音时为null() {
        val decoded = ReorderPlugin.decode(payload(token("a", "我"), token("b", "要")))
        assertNull(decoded.tokens[0].pinyin)
    }

    @Test
    fun 解码非法payload抛PayloadException() {
        assertFailsWith<PayloadException> { ReorderPlugin.decode(JsonObject(emptyMap())) }
        assertFailsWith<PayloadException> { ReorderPlugin.decode(payload(token("only", "我"))) }
        assertFailsWith<PayloadException> {
            ReorderPlugin.decode(payload(token("same", "我"), token("same", "要")))
        }
    }

    @Test
    fun 编码解码往返() {
        val response = ReorderResponse(correctOrder)
        val encoded = ReorderPlugin.encodeResponse(response)
        val order = (encoded["order"] as JsonArray).map { (it as JsonPrimitive).content }
        assertEquals(correctOrder, order)
        assertEquals(response, ReorderPlugin.decodeResponse(encoded))
    }

    @Test
    fun 缺少order的解码降级为空作答() {
        assertEquals(ReorderResponse(emptyList()), ReorderPlugin.decodeResponse(JsonObject(emptyMap())))
    }

    @Test
    fun 点一下进入答案线再点一下放回() {
        var response: ReorderResponse? = null
        response = ReorderLogic.place(response, sample, "t2")
        response = ReorderLogic.place(response, sample, "t5")
        assertEquals(listOf("t2", "t5"), response?.order)

        response = ReorderLogic.remove(response, "t2")
        assertEquals(listOf("t5"), response?.order)

        response = ReorderLogic.remove(response, "t5")
        assertNull(response)
    }

    @Test
    fun 干扰词留在候选区不影响作答顺序() {
        var response: ReorderResponse? = null
        correctOrder.forEach { response = ReorderLogic.place(response, sample, it) }

        assertEquals(correctOrder, response?.order)
        assertEquals(correctOrder, ReorderLogic.selected(sample, response).map { it.id })
        assertEquals(listOf("t4"), ReorderLogic.available(sample, response).map { it.id })
    }

    @Test
    fun 重复放入和未知词不会产生重复或非法作答() {
        val once = ReorderLogic.place(null, sample, "t2")
        assertEquals(once, ReorderLogic.place(once, sample, "t2"))
        assertNull(ReorderLogic.place(null, sample, "unknown"))
        assertEquals(once, ReorderLogic.remove(once, "t4"))
    }

    @Test
    fun 组句题不点选即交() {
        assertFalse(ReorderPlugin.submitOnSelect)
    }

    @Test
    fun 标准答案按顺序拼出整句() {
        val expected = buildJsonArray { correctOrder.forEach { add(JsonPrimitive(it)) } }
        assertEquals("我要一碗面条", ReorderPlugin.answerText(sample, expected))
    }

    @Test
    fun 组句坏数据返回null不崩溃() {
        assertNull(ReorderPlugin.answerText(sample, JsonPrimitive("t2")))
        assertNull(ReorderPlugin.answerText(sample, JsonObject(emptyMap())))
        assertNull(ReorderPlugin.answerText(sample, buildJsonArray {}))
        assertNull(ReorderPlugin.answerText(sample, buildJsonArray { add(JsonPrimitive("unknown")) }))
        assertNull(
            ReorderPlugin.answerText(
                sample,
                buildJsonArray {
                    add(JsonPrimitive("t2"))
                    add(JsonPrimitive(7))
                },
            ),
        )
        assertNull(
            ReorderPlugin.answerText(
                sample,
                buildJsonArray {
                    add(JsonPrimitive("t2"))
                    add(JsonPrimitive("unknown"))
                },
            ),
        )
    }

    @Test
    fun 文案表三种语言键完整() {
        assertTrue(ReorderStrings.problems().isEmpty(), ReorderStrings.problems().joinToString())
    }
}
