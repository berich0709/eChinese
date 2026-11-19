package com.echinese.interactions.objective.match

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
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.test.assertTrue

class MatchPluginTest {
    private fun item(
        id: String,
        text: String? = null,
        pinyin: String? = null,
        render: String? = null,
        key: String? = null,
    ) = buildJsonObject {
        put("id", id)
        if (text != null) put("text", text)
        if (pinyin != null) put("pinyin", pinyin)
        if (render != null) put("render", render)
        if (key != null) put("key", key)
    }

    private fun payload(vararg left: JsonObject, right: List<JsonObject>) = buildJsonObject {
        put("layout", "pairs")
        put("left", buildJsonArray { left.forEach { add(it) } })
        put("right", buildJsonArray { right.forEach { add(it) } })
    }

    /** 与 core/model/src/commonTest/resources/steps/match.json 同构：四对，key 相同的两项是一对。 */
    private val sample = MatchPlugin.decode(
        payload(
            item("l1", "茶", "chá", key = "l1"),
            item("l2", "米饭", "mǐfàn", key = "l2"),
            item("l3", "菜单", "càidān", key = "l3"),
            item("l4", "服务员", "fúwùyuán", key = "l4"),
            right = listOf(
                item("r1", "nasi", key = "l2"),
                item("r2", "pelayan", key = "l4"),
                item("r3", "teh", key = "l1"),
                item("r4", "menu", key = "l3"),
            ),
        ),
    )

    /** 没有 key 的旧数据：退回「点满即成对，检查后判对错」。 */
    private val keyless = MatchPlugin.decode(
        payload(
            item("l1", "茶", "chá"),
            item("l2", "米饭", "mǐfàn"),
            right = listOf(item("r1", "nasi"), item("r2", "teh")),
        ),
    )

    private val correct = listOf(
        MatchPair("l1", "r3"),
        MatchPair("l2", "r1"),
        MatchPair("l3", "r4"),
        MatchPair("l4", "r2"),
    )

    private fun selected(side: MatchSide, id: String) = MatchSelection(side, id)

    @Test
    fun 解码示例payload保留两列顺序拼音和key() {
        assertEquals(4, sample.left.size)
        assertEquals(4, sample.right.size)
        assertEquals("l1", sample.left[0].id)
        assertEquals("茶", sample.left[0].text)
        assertEquals("chá", sample.left[0].pinyin)
        assertEquals("l1", sample.left[0].key)
        assertEquals("r1", sample.right[0].id)
        assertEquals("nasi", sample.right[0].text)
        assertEquals("l2", sample.right[0].key)
        assertEquals("text", sample.right[0].render)
        assertTrue(sample.keyed)
        assertFalse(keyless.keyed)
    }

    @Test
    fun 解码保留图片音频单元的渲染类型() {
        val decoded = MatchPlugin.decode(
            payload(
                item("l1", render = "image", key = "a"),
                item("l2", render = "audio", key = "b"),
                right = listOf(item("r1", "nasi", key = "a"), item("r2", "teh", key = "b")),
            ),
        )
        assertEquals("image", decoded.left[0].render)
        assertEquals("audio", decoded.left[1].render)
        assertNull(decoded.left[0].text)
    }

    @Test
    fun 解码非法payload抛PayloadException() {
        assertFailsWith<PayloadException> { MatchPlugin.decode(JsonObject(emptyMap())) }
        assertFailsWith<PayloadException> {
            MatchPlugin.decode(buildJsonObject { put("right", buildJsonArray { add(item("r1", "nasi")) }) })
        }
        assertFailsWith<PayloadException> {
            MatchPlugin.decode(buildJsonObject { put("left", buildJsonArray { }); put("right", buildJsonArray { add(item("r1")) }) })
        }
        assertFailsWith<PayloadException> {
            MatchPlugin.decode(payload(item("l1", "茶"), item("same", "米饭"), right = listOf(item("same", "nasi"), item("r2", "teh"))))
        }
        assertFailsWith<PayloadException> {
            MatchPlugin.decode(buildJsonObject {
                put("left", buildJsonArray { add(JsonPrimitive("not-an-object")) })
                put("right", buildJsonArray { add(item("r1", "nasi")) })
            })
        }
    }

    @Test
    fun 编码只含answer() {
        val response = MatchResponse(correct.take(2))
        val encoded = MatchPlugin.encodeResponse(response)
        assertEquals("""[["l1","r3"],["l2","r1"]]""", (encoded["answer"] as JsonArray).toString())
        assertNull(encoded["pairs"])
        assertEquals(response, MatchPlugin.decodeResponse(encoded))
    }

    @Test
    fun 解码作答只读answer并忽略坏数据() {
        val fromAnswer = MatchPlugin.decodeResponse(
            buildJsonObject {
                put("answer", buildJsonArray {
                    add(buildJsonArray { add(JsonPrimitive("l2")); add(JsonPrimitive("r1")) })
                    add(JsonPrimitive("broken"))
                })
            },
        )
        assertEquals(MatchResponse(listOf(MatchPair("l2", "r1"))), fromAnswer)
        // 旧格式 / 多余字段不再读
        val fromPairs = MatchPlugin.decodeResponse(
            buildJsonObject {
                put("pairs", buildJsonArray { add(buildJsonArray { add(JsonPrimitive("l1")); add(JsonPrimitive("r3")) }) })
            },
        )
        assertEquals(MatchResponse(), fromPairs)
        assertEquals(MatchResponse(), MatchPlugin.decodeResponse(JsonObject(emptyMap())))
    }

    @Test
    fun 点一边再点另一边形成配对() {
        val first = MatchLogic.tap(sample, MatchResponse(), null, selected(MatchSide.Left, "l1"))
        assertEquals(MatchOutcome.Select(selected(MatchSide.Left, "l1")), first)

        val second = MatchLogic.tap(sample, MatchResponse(), selected(MatchSide.Left, "l1"), selected(MatchSide.Right, "r3"))
        val connected = assertIs<MatchOutcome.Connect>(second)
        assertEquals(listOf(MatchPair("l1", "r3")), connected.response.pairs)
    }

    @Test
    fun 有key时错配不成对并返回Reject_可以重试() {
        val wrong = MatchLogic.tap(sample, MatchResponse(), selected(MatchSide.Left, "l1"), selected(MatchSide.Right, "r1"), immediate = true)
        assertEquals(MatchOutcome.Reject(selected(MatchSide.Left, "l1"), selected(MatchSide.Right, "r1")), wrong)

        // 点错不产生作答；重新点同一对里 key 相同的项仍然可以配对
        val retry = MatchLogic.tap(sample, MatchResponse(), selected(MatchSide.Left, "l1"), selected(MatchSide.Right, "r3"), immediate = true)
        assertEquals(listOf(MatchPair("l1", "r3")), assertIs<MatchOutcome.Connect>(retry).response.pairs)
    }

    @Test
    fun 有key且key相同时成对() {
        val ok = MatchLogic.tap(sample, MatchResponse(), selected(MatchSide.Right, "r3"), selected(MatchSide.Left, "l1"), immediate = true)
        val connected = assertIs<MatchOutcome.Connect>(ok)
        assertEquals(listOf(MatchPair("l1", "r3")), connected.response.pairs)
    }

    @Test
    fun 考试模式不做即时判断() {
        val wrongKey = MatchLogic.tap(sample, MatchResponse(), selected(MatchSide.Left, "l1"), selected(MatchSide.Right, "r1"), immediate = false)
        val connected = assertIs<MatchOutcome.Connect>(wrongKey)
        assertEquals(listOf(MatchPair("l1", "r1")), connected.response.pairs)
    }

    @Test
    fun 数据没有key时退回点满即成对() {
        val first = MatchLogic.tap(keyless, MatchResponse(), null, selected(MatchSide.Left, "l1"), immediate = true)
        assertEquals(MatchOutcome.Select(selected(MatchSide.Left, "l1")), first)

        val second = MatchLogic.tap(keyless, MatchResponse(), selected(MatchSide.Left, "l1"), selected(MatchSide.Right, "r1"), immediate = true)
        val connected = assertIs<MatchOutcome.Connect>(second)
        assertEquals(listOf(MatchPair("l1", "r1")), connected.response.pairs)
    }

    @Test
    fun 重复点击同一个单元取消选择_同侧点击换选() {
        assertEquals(
            MatchOutcome.Select(null),
            MatchLogic.tap(sample, MatchResponse(), selected(MatchSide.Left, "l1"), selected(MatchSide.Left, "l1")),
        )
        assertEquals(
            MatchOutcome.Select(selected(MatchSide.Left, "l2")),
            MatchLogic.tap(sample, MatchResponse(), selected(MatchSide.Left, "l1"), selected(MatchSide.Left, "l2")),
        )
        assertEquals(
            MatchOutcome.Select(selected(MatchSide.Right, "r2")),
            MatchLogic.tap(sample, MatchResponse(), selected(MatchSide.Right, "r1"), selected(MatchSide.Right, "r2")),
        )
        assertEquals(
            MatchOutcome.Ignore,
            MatchLogic.tap(sample, MatchResponse(), null, selected(MatchSide.Left, "unknown")),
        )
    }

    @Test
    fun 已配对的单元再次点击被忽略_不会重复记录() {
        val once = assertIs<MatchOutcome.Connect>(
            MatchLogic.tap(sample, MatchResponse(), selected(MatchSide.Left, "l1"), selected(MatchSide.Right, "r3"), immediate = true),
        ).response

        assertEquals(MatchOutcome.Ignore, MatchLogic.tap(sample, once, null, selected(MatchSide.Left, "l1")))
        assertEquals(MatchOutcome.Ignore, MatchLogic.tap(sample, once, null, selected(MatchSide.Right, "r3")))
        // 选择过期（左列已经配对）时再点右边，只重新选择，不会产生第二对
        assertEquals(
            MatchOutcome.Select(selected(MatchSide.Right, "r4")),
            MatchLogic.tap(sample, once, selected(MatchSide.Left, "l1"), selected(MatchSide.Right, "r4")),
        )
        assertEquals(1, once.pairs.size)
    }

    @Test
    fun 错配不会重复也不会丢失已有配对() {
        var response = MatchResponse()
        listOf(selected(MatchSide.Left, "l1"), selected(MatchSide.Right, "r1"), selected(MatchSide.Left, "l2"), selected(MatchSide.Right, "r2"))
            .chunked(2)
            .forEach { (left, right) ->
                response = assertIs<MatchOutcome.Connect>(MatchLogic.tap(sample, response, left, right)).response
            }
        assertEquals(listOf(MatchPair("l1", "r1"), MatchPair("l2", "r2")), response.pairs)
        assertEquals(4, MatchLogic.pairedIds(response).size)
    }

    @Test
    fun 全部左列配完才算完成() {
        assertFalse(MatchLogic.isComplete(sample, MatchResponse(correct.take(3))))
        assertTrue(MatchLogic.isComplete(sample, MatchResponse(correct)))
    }

    @Test
    fun 检查后按标准答案标出正确和错配() {
        val expected = setOf(MatchPair("l1", "r3"), MatchPair("l2", "r1"))
        assertFalse(MatchLogic.isWrong(MatchPair("l1", "r3"), expected))
        assertTrue(MatchLogic.isWrong(MatchPair("l1", "r1"), expected))
        // 未判分（没有标准答案）时不标红
        assertFalse(MatchLogic.isWrong(MatchPair("l1", "r1"), emptySet()))
    }

    @Test
    fun 标准答案解析兼容缺失和坏数据() {
        assertEquals(emptySet(), MatchLogic.expectedPairs(null))
        assertEquals(emptySet(), MatchLogic.expectedPairs(ScoreResult.Graded(0.0)))

        val result = ScoreResult.Graded(
            0.5,
            detail = buildJsonObject {
                put("expected", buildJsonArray {
                    add(buildJsonArray { add(JsonPrimitive("l1")); add(JsonPrimitive("r3")) })
                    add(JsonPrimitive("broken"))
                })
            },
        )
        assertEquals(setOf(MatchPair("l1", "r3")), MatchLogic.expectedPairs(result))
    }

    @Test
    fun 配对题不点选即交() {
        assertFalse(MatchPlugin.submitOnSelect)
    }

    @Test
    fun 标准答案每对一行左横线右() {
        val expected = buildJsonArray {
            add(buildJsonArray { add(JsonPrimitive("l1")); add(JsonPrimitive("r3")) })
            add(buildJsonArray { add(JsonPrimitive("l2")); add(JsonPrimitive("r1")) })
            add(buildJsonArray { add(JsonPrimitive("l3")); add(JsonPrimitive("r4")) })
            add(buildJsonArray { add(JsonPrimitive("l4")); add(JsonPrimitive("r2")) })
        }
        assertEquals(
            "茶 — teh\n米饭 — nasi\n菜单 — menu\n服务员 — pelayan",
            MatchPlugin.answerText(sample, expected),
        )
    }

    @Test
    fun 配对坏数据返回null不崩溃() {
        assertNull(MatchPlugin.answerText(sample, JsonPrimitive("l1")))
        assertNull(MatchPlugin.answerText(sample, JsonObject(emptyMap())))
        assertNull(MatchPlugin.answerText(sample, buildJsonArray {}))
        assertNull(MatchPlugin.answerText(sample, buildJsonArray { add(JsonPrimitive("broken")) }))
        assertNull(
            MatchPlugin.answerText(
                sample,
                buildJsonArray { add(buildJsonArray { add(JsonPrimitive("l1")) }) },
            ),
        )
        assertEquals(
            "茶 — nasi",
            MatchPlugin.answerText(
                sample,
                buildJsonArray { add(buildJsonArray { add(JsonPrimitive("l1")); add(JsonPrimitive("r1")) }) },
            ),
        )
        assertNull(
            MatchPlugin.answerText(
                sample,
                buildJsonArray { add(buildJsonArray { add(JsonPrimitive("unknown")); add(JsonPrimitive("r3")) }) },
            ),
        )
        assertNull(
            MatchPlugin.answerText(
                sample,
                buildJsonArray { add(buildJsonArray { add(JsonPrimitive("l1")); add(JsonPrimitive("unknown")) }) },
            ),
        )
    }

    @Test
    fun 文案表三种语言键完整() {
        assertTrue(MatchStrings.problems().isEmpty(), MatchStrings.problems().joinToString())
    }
}
