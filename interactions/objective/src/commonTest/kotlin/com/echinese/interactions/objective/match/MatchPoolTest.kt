package com.echinese.interactions.objective.match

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

/** I-06 句库匹配（layout = pool）：解码、per_blank 编码往返、重复回答移动、自动跳题、检查标记。 */
class MatchPoolTest {
    private fun item(id: String, text: String) = buildJsonObject {
        put("id", id)
        put("text", text)
    }

    /** 与 core/model/src/commonTest/resources/steps/match_pool.json 同构。 */
    private fun poolPayload() = buildJsonObject {
        put("layout", "pool")
        put("questions", buildJsonArray {
            add(item("q1", "你想喝什么？"))
            add(item("q2", "这儿的菜怎么样？"))
            add(item("q3", "一共多少钱？"))
        })
        put("options", buildJsonArray {
            add(item("A", "很好吃，就是有点儿贵。"))
            add(item("B", "我坐出租车来的。"))
            add(item("C", "给我一杯热茶吧。"))
            add(item("D", "明天下午三点。"))
            add(item("E", "五十八块。"))
        })
    }

    private val pool = MatchPlugin.decode(poolPayload())

    @Test
    fun 解码pool布局保留问句和回答顺序() {
        assertEquals(MatchLayout.Pool, pool.layout)
        assertTrue(pool.isPool)
        assertEquals(listOf("q1", "q2", "q3"), pool.left.map { it.id })
        assertEquals(listOf("A", "B", "C", "D", "E"), pool.right.map { it.id })
        assertEquals("你想喝什么？", pool.left[0].text)
        assertFalse(pool.keyed)
    }

    @Test
    fun pool作答编码成blanks并按问句顺序往返() {
        val response = MatchResponse(blanks = listOf("C", null, "E"))
        val encoded = MatchPlugin.encodeResponse(response)
        assertEquals("""["C",null,"E"]""", (encoded["blanks"] as JsonArray).toString())
        assertNull(encoded["answer"])
        assertEquals(response, MatchPlugin.decodeResponse(encoded))
        assertTrue(response.isPool)

        // 旧 pairs 格式不受影响
        val pairs = MatchPlugin.encodeResponse(MatchResponse(listOf(MatchPair("l1", "r3"))))
        assertEquals("""[["l1","r3"]]""", (pairs["answer"] as JsonArray).toString())
        assertNull(pairs["blanks"])
    }

    @Test
    fun 重复使用回答时自动从原问句移走() {
        var response = MatchResponse()
        response = MatchPoolLogic.assign(pool, response, "q1", "C")
        assertEquals(listOf("C", null, null), response.blanks)

        // 同一个 C 填到 q2：q1 的 C 被移走，每个回答只能用一次
        response = MatchPoolLogic.assign(pool, response, "q2", "C")
        assertEquals(listOf(null, "C", null), response.blanks)

        response = MatchPoolLogic.assign(pool, response, "q3", "C")
        assertEquals(listOf(null, null, "C"), response.blanks)
        assertEquals(setOf("C"), MatchPoolLogic.usedOptions(pool, response))
    }

    @Test
    fun pool填完一道自动跳到下一道空问句() {
        val first = MatchPoolLogic.assign(pool, MatchResponse(), "q1", "C")
        assertEquals("q2", MatchPoolLogic.nextEmptyQuestion(pool, first))

        // 先填第三道，下一道空问句仍然是按题目顺序的第一道空问句
        val second = MatchPoolLogic.assign(pool, first, "q3", "E")
        assertEquals("q2", MatchPoolLogic.nextEmptyQuestion(pool, second))

        val all = MatchPoolLogic.assign(pool, second, "q2", "A")
        assertNull(MatchPoolLogic.nextEmptyQuestion(pool, all))
        assertTrue(MatchPoolLogic.isComplete(pool, all))
        assertEquals(listOf("C", "A", "E"), all.blanks)
    }

    @Test
    fun pool清空回答后作答为空时上报null() {
        val filled = MatchPoolLogic.assign(pool, MatchResponse(), "q1", "C")
        assertEquals(filled, MatchPoolLogic.reported(filled))

        val cleared = MatchPoolLogic.clear(pool, filled, "q1")
        assertEquals(listOf(null, null, null), cleared.blanks)
        assertNull(MatchPoolLogic.reported(cleared))
    }

    @Test
    fun pool检查后按per_blank标准答案逐空标对错() {
        val result = ScoreResult.Graded(
            2.0 / 3,
            detail = buildJsonObject {
                put("expected", buildJsonArray {
                    add(buildJsonArray { add(JsonPrimitive("C")) })
                    add(buildJsonArray { add(JsonPrimitive("A")) })
                    add(buildJsonArray { add(JsonPrimitive("E")) })
                })
            },
        )
        assertEquals(listOf("C", "A", "E"), MatchPoolLogic.expectedBlanks(result))
        assertEquals(PoolMark.Right, MatchPoolLogic.mark("C", "C"))
        assertEquals(PoolMark.Wrong, MatchPoolLogic.mark("B", "C"))
        assertEquals(PoolMark.None, MatchPoolLogic.mark(null, "C"))
        assertEquals(PoolMark.None, MatchPoolLogic.mark("C", null))
        assertEquals(emptyList<String?>(), MatchPoolLogic.expectedBlanks(null))
    }

    @Test
    fun pool解码非法数据抛PayloadException() {
        assertFailsWith<PayloadException> {
            MatchPlugin.decode(buildJsonObject {
                put("layout", "pool")
                put("questions", buildJsonArray { add(item("q1", "你想喝什么？")) })
            })
        }
        assertFailsWith<PayloadException> {
            MatchPlugin.decode(buildJsonObject {
                put("layout", "pool")
                put("questions", buildJsonArray { add(item("q1", "a")); add(item("q1", "b")) })
                put("options", buildJsonArray { add(item("A", "x")) })
            })
        }
        assertFailsWith<PayloadException> {
            MatchPlugin.decode(buildJsonObject {
                put("layout", "pool")
                put("questions", buildJsonArray { add(item("q1", "a")) })
                put("options", buildJsonArray { add(item("A", "x")); add(item("A", "y")) })
            })
        }
    }

    @Test
    fun 空作答的pool响应不误判成pairs() {
        assertEquals(MatchResponse(), MatchPlugin.decodeResponse(JsonObject(emptyMap())))
        val blank = MatchResponse(blanks = listOf(null))
        assertTrue(blank.isPool)
        assertEquals("""[null]""", (MatchPlugin.encodeResponse(blank)["blanks"] as JsonArray).toString())
    }

    @Test
    fun 标准答案按问句顺序每行问句横线回答() {
        val expected = buildJsonArray {
            add(buildJsonArray { add(JsonPrimitive("C")) })
            add(buildJsonArray { add(JsonPrimitive("A")) })
            add(buildJsonArray { add(JsonPrimitive("E")) })
        }
        assertEquals(
            "你想喝什么？ — 给我一杯热茶吧。\n这儿的菜怎么样？ — 很好吃，就是有点儿贵。\n一共多少钱？ — 五十八块。",
            MatchPlugin.answerText(pool, expected),
        )
    }

    @Test
    fun pool坏数据返回null不崩溃() {
        assertNull(MatchPlugin.answerText(pool, JsonPrimitive("C")))
        assertNull(MatchPlugin.answerText(pool, JsonObject(emptyMap())))
        assertNull(
            MatchPlugin.answerText(
                pool,
                buildJsonArray {
                    add(buildJsonArray { add(JsonPrimitive("C")) })
                    add(buildJsonArray { add(JsonPrimitive("A")) })
                },
            ),
        )
        assertNull(
            MatchPlugin.answerText(
                pool,
                buildJsonArray {
                    add(buildJsonArray { add(JsonPrimitive("unknown")) })
                    add(buildJsonArray { add(JsonPrimitive("A")) })
                    add(buildJsonArray { add(JsonPrimitive("E")) })
                },
            ),
        )
        assertNull(
            MatchPlugin.answerText(
                pool,
                buildJsonArray {
                    add(buildJsonArray {})
                    add(buildJsonArray { add(JsonPrimitive("A")) })
                    add(buildJsonArray { add(JsonPrimitive("E")) })
                },
            ),
        )
    }
}
