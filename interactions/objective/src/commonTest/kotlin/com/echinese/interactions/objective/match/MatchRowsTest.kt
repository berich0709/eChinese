package com.echinese.interactions.objective.match

import com.echinese.core.designsystem.tokens.Skins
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

/** CC-1 新版配对（layout = rows）：解码、作答往返、候选可复用、清空、已用次数、检查标记、标准答案文字。 */
class MatchRowsTest {
    private fun item(id: String, text: String) = buildJsonObject {
        put("id", id)
        put("text", text)
    }

    private fun row(id: String, text: String, correct: String? = null, example: Boolean = false) = buildJsonObject {
        put("id", id)
        put("text", text)
        if (correct != null) put("correctCandidateId", correct)
        if (example) put("example", true)
    }

    /** 与学习卡片里的示例一致：r1 / r2 共享候选 c1（可复用），r3 是示例行（预填 c3）。 */
    private fun rowsPayload() = buildJsonObject {
        put("layout", "rows")
        put("candidates", buildJsonArray {
            add(item("c1", "nǐ"))
            add(item("c2", "hǎo"))
            add(item("c3", "wǒ"))
        })
        put("rows", buildJsonArray {
            add(row("r1", "你", correct = "c1"))
            add(row("r2", "好", correct = "c1"))
            add(row("r3", "我", correct = "c3", example = true))
        })
    }

    private val payload = MatchPlugin.decode(rowsPayload())

    @Test
    fun 解码rows布局保留候选行示例标记与预填答案() {
        assertEquals(MatchLayout.Rows, payload.layout)
        assertTrue(payload.isRows)
        assertFalse(payload.isPool)
        assertFalse(payload.keyed)
        assertEquals(listOf("c1", "c2", "c3"), payload.candidates.map { it.id })
        assertEquals(listOf("nǐ", "hǎo", "wǒ"), payload.candidates.map { it.text })
        assertEquals(listOf("r1", "r2", "r3"), payload.rows.map { it.id })
        assertEquals(listOf(false, false, true), payload.rows.map { it.example })
        assertNull(payload.rows[0].correctCandidateId)
        assertNull(payload.rows[1].correctCandidateId)
        assertEquals("c3", payload.rows[2].correctCandidateId)
        assertEquals("我", payload.rows[2].item.text)
        assertTrue(payload.left.isEmpty() && payload.right.isEmpty())
    }

    @Test
    fun 非法rows布局抛PayloadException() {
        assertFailsWith<PayloadException> {
            MatchPlugin.decode(buildJsonObject {
                put("layout", "rows")
                put("rows", buildJsonArray { add(row("r1", "你", correct = "c1")) })
            })
        }
        assertFailsWith<PayloadException> {
            MatchPlugin.decode(buildJsonObject {
                put("layout", "rows")
                put("candidates", buildJsonArray { add(item("c1", "nǐ")) })
            })
        }
        // 候选 / 行各自 id 必须唯一。
        assertFailsWith<PayloadException> {
            MatchPlugin.decode(buildJsonObject {
                put("layout", "rows")
                put("candidates", buildJsonArray { add(item("c1", "nǐ")); add(item("c1", "hǎo")) })
                put("rows", buildJsonArray { add(row("r1", "你", correct = "c1")) })
            })
        }
        assertFailsWith<PayloadException> {
            MatchPlugin.decode(buildJsonObject {
                put("layout", "rows")
                put("candidates", buildJsonArray { add(item("c1", "nǐ")) })
                put("rows", buildJsonArray { add(row("r1", "你", correct = "c1")); add(row("r1", "好", correct = "c1")) })
            })
        }
        // 示例行指向不存在的候选。
        assertFailsWith<PayloadException> {
            MatchPlugin.decode(buildJsonObject {
                put("layout", "rows")
                put("candidates", buildJsonArray { add(item("c1", "nǐ")) })
                put("rows", buildJsonArray {
                    add(row("r1", "你", correct = "c1"))
                    add(row("r2", "我", correct = "c9", example = true))
                })
            })
        }
        // 没有计分行（只有示例行）的题不合法。
        assertFailsWith<PayloadException> {
            MatchPlugin.decode(buildJsonObject {
                put("layout", "rows")
                put("candidates", buildJsonArray { add(item("c1", "nǐ")) })
                put("rows", buildJsonArray { add(row("r1", "你", correct = "c1", example = true)) })
            })
        }
    }

    @Test
    fun 作答编码成rows对象并往返() {
        val response = MatchResponse(rows = linkedMapOf("r1" to "c1", "r2" to "c1"))
        val encoded = MatchPlugin.encodeResponse(response)
        assertEquals("""{"r1":"c1","r2":"c1"}""", encoded["rows"].toString())
        assertNull(encoded["answer"])
        assertNull(encoded["blanks"])
        assertEquals(response, MatchPlugin.decodeResponse(encoded))
        assertTrue(response.isRows)
        assertEquals(encoded, MatchRowsLogic.encodeResponse(response))
    }

    @Test
    fun 解码作答rows忽略坏数据_旧格式不受影响() {
        val decoded = MatchPlugin.decodeResponse(buildJsonObject {
            put("rows", buildJsonObject {
                put("r1", "c1")
                put("r2", JsonPrimitive(1))
                put("r3", "")
                put("", "c2")
            })
        })
        assertEquals(MatchResponse(rows = mapOf("r1" to "c1")), decoded)
        // 旧 pairs / pool 的编码仍是 answer / blanks。
        val pairs = MatchPlugin.encodeResponse(MatchResponse(listOf(MatchPair("l1", "r3"))))
        assertEquals("""[["l1","r3"]]""", (pairs["answer"] as JsonArray).toString())
        val pool = MatchPlugin.encodeResponse(MatchResponse(blanks = listOf("C", null)))
        assertEquals("""["C",null]""", (pool["blanks"] as JsonArray).toString())
        assertEquals(MatchResponse(), MatchPlugin.decodeResponse(JsonObject(emptyMap())))
    }

    @Test
    fun 点行再点候选填入_同一候选可复用到多行() {
        var response = MatchRowsLogic.assign(payload, MatchResponse(), "r1", "c1")
        assertEquals(mapOf("r1" to "c1"), response.rows)
        response = MatchRowsLogic.assign(payload, response, "r2", "c1")
        assertEquals(mapOf("r1" to "c1", "r2" to "c1"), response.rows)
        // 换个候选替换同一行，不影响其它行。
        val replaced = MatchRowsLogic.assign(payload, response, "r1", "c2")
        assertEquals(mapOf("r1" to "c2", "r2" to "c1"), replaced.rows)
        // 示例行 / 不存在的行 / 不存在的候选都忽略。
        assertEquals(replaced, MatchRowsLogic.assign(payload, replaced, "r3", "c2"))
        assertEquals(replaced, MatchRowsLogic.assign(payload, replaced, "r9", "c1"))
        assertEquals(replaced, MatchRowsLogic.assign(payload, replaced, "r1", "c9"))
    }

    @Test
    fun 已用次数只统计用户作答_示例行预填不计_示例行不可清空() {
        val response = MatchResponse(rows = mapOf("r1" to "c1", "r2" to "c1"))
        assertEquals(
            mapOf("r1" to "c1", "r2" to "c1", "r3" to "c3"),
            MatchRowsLogic.answers(payload, response),
        )
        // CC-1 评审：示例行预填的 c3 不计入已用次数，只统计用户作答。
        assertEquals(mapOf("c1" to 2), MatchRowsLogic.usedCounts(payload, response))

        val cleared = MatchRowsLogic.clear(payload, response, "r1")
        assertEquals(mapOf("r2" to "c1"), cleared.rows)
        assertEquals(cleared, MatchRowsLogic.clear(payload, cleared, "r3"))
        assertEquals(cleared, MatchRowsLogic.clear(payload, cleared, "r9"))
    }

    @Test
    fun 没有待配对行时点已用候选解除所有用它的行() {
        val response = MatchResponse(rows = linkedMapOf("r1" to "c1", "r2" to "c2"))
        val cleared = MatchRowsLogic.clearByCandidate(payload, response, "c1")
        assertEquals(mapOf("r2" to "c2"), cleared.rows)
        // 同一个候选再清一次不再变化；未使用 / 未知候选原样返回。
        assertEquals(cleared, MatchRowsLogic.clearByCandidate(payload, cleared, "c1"))
        assertEquals(response, MatchRowsLogic.clearByCandidate(payload, response, "c3"))
        assertEquals(response, MatchRowsLogic.clearByCandidate(payload, response, "c9"))
    }

    @Test
    fun 编号从1起_示例行不编号_候选上并排显示复用的编号() {
        val ordinals = MatchRowsLogic.rowOrdinals(payload)
        assertEquals(mapOf("r1" to 1, "r2" to 2), ordinals)
        val response = MatchResponse(rows = linkedMapOf("r1" to "c1", "r2" to "c1"))
        assertEquals(
            mapOf("c1" to listOf(1, 2)),
            MatchRowsLogic.candidateBadges(payload, response, ordinals),
        )
        // 示例行预填的 c3 不出现在徽章里。
        assertEquals(
            emptyMap(),
            MatchRowsLogic.candidateBadges(payload, MatchResponse(), ordinals),
        )
    }

    @Test
    fun 配对编号徽章色板去掉状态语义色并六色循环() {
        val colors = Skins.default.colors
        val expected = listOf(
            colors.brand,
            colors.ai,
            colors.coverInk,
            colors.coverOchre,
            colors.blueDark,
            colors.ink2,
        )
        val first = (1..6).map { matchPairColor(colors, it) }
        assertEquals(expected, first)
        assertEquals(first, (7..12).map { matchPairColor(colors, it) })
        assertEquals(matchPairColor(colors, 1), matchPairColor(colors, 7))
        // 徽章不借用成败 / 提示的语义色。
        assertFalse(first.contains(colors.ok))
        assertFalse(first.contains(colors.bad))
        assertFalse(first.contains(colors.gold))
    }

    @Test
    fun 只上报计分行的合法作答_空作答上报null() {
        assertNull(MatchRowsLogic.reported(payload, MatchResponse()))
        assertEquals(
            MatchResponse(rows = mapOf("r1" to "c1")),
            MatchRowsLogic.reported(
                payload,
                MatchResponse(rows = linkedMapOf("r1" to "c1", "r2" to "c9", "r3" to "c3", "r9" to "c1")),
            ),
        )
    }

    @Test
    fun 所有非示例行填完才算完成() {
        assertFalse(MatchRowsLogic.isComplete(payload, MatchResponse()))
        assertFalse(MatchRowsLogic.isComplete(payload, MatchResponse(rows = mapOf("r1" to "c1"))))
        assertTrue(MatchRowsLogic.isComplete(payload, MatchResponse(rows = mapOf("r1" to "c1", "r2" to "c2"))))
        // 没有计分行的 payload 不算完成（正常解码不会出现）。
        val exampleOnly = MatchPayload(layout = MatchLayout.Rows, candidates = payload.candidates, rows = payload.rows.drop(2))
        assertFalse(MatchRowsLogic.isComplete(exampleOnly, MatchResponse()))
    }

    @Test
    fun 从perRow结果读标准答案并逐行标记() {
        val result = ScoreResult.Graded(
            1.0,
            max = 2.0,
            detail = buildJsonObject {
                put("expected", buildJsonObject {
                    put("rows", buildJsonObject {
                        put("r1", "c1")
                        put("r2", "c1")
                    })
                })
            },
        )
        val expected = MatchRowsLogic.expectedRows(result)
        assertEquals(mapOf("r1" to "c1", "r2" to "c1"), expected)
        assertEquals(RowMark.Right, MatchRowsLogic.mark("r1", "c1", expected))
        assertEquals(RowMark.Wrong, MatchRowsLogic.mark("r2", "c2", expected))
        // 没填的行检查后按答错标；示例行不进入 expected，保持不标记。
        assertEquals(RowMark.Wrong, MatchRowsLogic.mark("r2", null, expected))
        assertEquals(RowMark.None, MatchRowsLogic.mark("r3", "c3", expected))
        // 未判分 / 坏数据不标。
        assertEquals(emptyMap(), MatchRowsLogic.expectedRows(null))
        assertEquals(emptyMap(), MatchRowsLogic.expectedRows(ScoreResult.Graded(0.0)))
        assertEquals(emptyMap(), MatchRowsLogic.expectedRows(ScoreResult.Graded(0.0, detail = buildJsonObject { put("expected", "bad") })))
    }

    @Test
    fun 标准答案文字每个计分行一行_示例行不列() {
        val expected = buildJsonObject {
            put("rows", buildJsonObject {
                put("r1", "c1")
                put("r2", "c1")
            })
        }
        assertEquals("你 — nǐ\n好 — nǐ", MatchPlugin.answerText(payload, expected))
        assertNull(MatchPlugin.answerText(payload, JsonPrimitive("r1")))
        assertNull(MatchPlugin.answerText(payload, JsonObject(emptyMap())))
        assertNull(MatchPlugin.answerText(payload, buildJsonObject { put("rows", JsonObject(emptyMap())) }))
        // 期望里缺行 / 指向不存在的候选时整段返回 null，不崩溃。
        assertNull(
            MatchPlugin.answerText(
                payload,
                buildJsonObject { put("rows", buildJsonObject { put("r1", "c1") }) },
            ),
        )
        assertNull(
            MatchPlugin.answerText(
                payload,
                buildJsonObject { put("rows", buildJsonObject { put("r1", "c9") }) },
            ),
        )
    }

    @Test
    fun 配对题不点选即交() {
        assertFalse(MatchPlugin.submitOnSelect)
    }
}
