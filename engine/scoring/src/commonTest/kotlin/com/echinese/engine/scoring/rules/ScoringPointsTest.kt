package com.echinese.engine.scoring.rules

import com.echinese.core.model.play.ScoringSpec
import com.echinese.core.model.score.ScoreResult
import com.echinese.engine.scoring.api.ScoringEngine
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * CT-9 ⑤⑥：规则参数 `points` 让 detail 带上逐计分点结果（与后端 PointEvaluationResult 同构）。
 * 样例来自后端 packages/edu/specs/src/specs/{choice,order,cloze,input,match}.ts / match.test.ts。
 */
class ScoringPointsTest {

    private val engine = ScoringEngine(builtInRules())

    private fun grade(rule: String, spec: String, response: String): ScoreResult.Graded {
        val result = engine.score(
            ScoringSpec(rule, Json.parseToJsonElement(spec) as JsonObject),
            Json.parseToJsonElement(response) as JsonObject,
        )
        assertTrue(result is ScoreResult.Graded, "应为已判分，实际 $result")
        return result
    }

    private fun points(graded: ScoreResult.Graded): String = graded.detail?.get("points").toString()

    @Test
    fun exact单选与判断一个点等于组件实例id() {
        val correct = grade(
            "exact",
            """{"answer":"b","points":["ci_a"]}""",
            """{"answer":"b"}""",
        )
        assertEquals(1.0, correct.score)
        assertEquals(
            """[{"pointId":"ci_a","outcome":"correct","score":1.0,"maxScore":1.0}]""",
            points(correct),
        )

        val wrong = grade(
            "exact",
            """{"answer":false,"points":["ci_b"]}""",
            """{"answer":true}""",
        )
        assertEquals(0.0, wrong.score)
        assertEquals(
            """[{"pointId":"ci_b","outcome":"incorrect","score":0.0,"maxScore":1.0}]""",
            points(wrong),
        )
    }

    @Test
    fun set多选一个点按正确项数给部分分() {
        val spec = """{"answer":["a","b"],"mode":"proportional","points":["ci_m"]}"""
        val full = grade("set", spec, """{"answer":["a","b"]}""")
        assertEquals(1.0, full.score)
        assertEquals(
            """[{"pointId":"ci_m","outcome":"correct","score":2.0,"maxScore":2.0}]""",
            points(full),
        )

        val partial = grade("set", spec, """{"answer":["a"]}""")
        assertEquals(0.5, partial.score)
        assertEquals(
            """[{"pointId":"ci_m","outcome":"partial","score":1.0,"maxScore":2.0}]""",
            points(partial),
        )

        val wrong = grade("set", spec, """{"answer":["c","d"]}""")
        assertEquals(0.0, wrong.score)
        assertEquals(
            """[{"pointId":"ci_m","outcome":"incorrect","score":0.0,"maxScore":2.0}]""",
            points(wrong),
        )

        val allOrNothing = grade(
            "set",
            """{"answer":["a","b"],"mode":"all_or_nothing","points":["ci_m"]}""",
            """{"answer":["a"]}""",
        )
        assertEquals(0.0, allOrNothing.score)
        assertEquals(
            """[{"pointId":"ci_m","outcome":"incorrect","score":0.0,"maxScore":2.0}]""",
            points(allOrNothing),
        )
    }

    @Test
    fun set配对match的逐行点与后端match样例一致() {
        val matched = """{"answer":[["ct_l1","ct_r1"],["ct_l2","ct_r2"]],"mode":"matched","points":["ct_l1","ct_l2"]}"""
        val full = grade("set", matched, """{"answer":[["ct_l1","ct_r1"],["ct_l2","ct_r2"]]}""")
        assertEquals(2.0, full.score)
        assertEquals(2.0, full.max)
        assertEquals(
            """[{"pointId":"ct_l1","outcome":"correct","score":1.0,"maxScore":1.0},""" +
                """{"pointId":"ct_l2","outcome":"correct","score":1.0,"maxScore":1.0}]""",
            points(full),
        )

        val partial = grade("set", matched, """{"answer":[["ct_l1","ct_r1"]]}""")
        assertEquals(1.0, partial.score)
        assertEquals(2.0, partial.max)
        assertEquals(
            """[{"pointId":"ct_l1","outcome":"correct","score":1.0,"maxScore":1.0},""" +
                """{"pointId":"ct_l2","outcome":"incorrect","score":0.0,"maxScore":1.0}]""",
            points(partial),
        )

        val wrong = grade("set", matched, """{"answer":[["ct_l1","ct_r2"],["ct_l2","ct_r1"]]}""")
        assertEquals(0.0, wrong.score)
        assertEquals(2.0, wrong.max)
        assertEquals(
            """[{"pointId":"ct_l1","outcome":"incorrect","score":0.0,"maxScore":1.0},""" +
                """{"pointId":"ct_l2","outcome":"incorrect","score":0.0,"maxScore":1.0}]""",
            points(wrong),
        )

        val empty = grade("set", matched, """{"answer":[]}""")
        assertEquals(0.0, empty.score)
        assertEquals(
            """[{"pointId":"ct_l1","outcome":"incorrect","score":0.0,"maxScore":1.0},""" +
                """{"pointId":"ct_l2","outcome":"incorrect","score":0.0,"maxScore":1.0}]""",
            points(empty),
        )

        // 后端 match.test.ts：partialCredit=none 时整题全对或 0，逐行点仍如实记录对错。
        val none = """{"answer":[["ct_l1","ct_r1"],["ct_l2","ct_r2"]],"mode":"all_or_nothing","points":["ct_l1","ct_l2"]}"""
        val nonePartial = grade("set", none, """{"answer":[["ct_l1","ct_r1"]]}""")
        assertEquals(0.0, nonePartial.score)
        assertEquals(2.0, nonePartial.max)
        assertEquals(
            """[{"pointId":"ct_l1","outcome":"correct","score":1.0,"maxScore":1.0},""" +
                """{"pointId":"ct_l2","outcome":"incorrect","score":0.0,"maxScore":1.0}]""",
            points(nonePartial),
        )
        assertEquals(2.0, grade("set", none, """{"answer":[["ct_l1","ct_r1"],["ct_l2","ct_r2"]]}""").score)

        // 后端 match.test.ts：错配不额外扣分（命中 1/3）。
        val three = """{"answer":[["ct_l1","ct_r1"],["ct_l2","ct_r2"],["ct_l3","ct_r3"]],"mode":"matched","points":["ct_l1","ct_l2","ct_l3"]}"""
        val mixed = grade("set", three, """{"answer":[["ct_l1","ct_r1"],["ct_l2","ct_r3"],["ct_l3","ct_r2"]]}""")
        assertEquals(1.0, mixed.score)
        assertEquals(3.0, mixed.max)
        assertEquals(
            """[{"pointId":"ct_l1","outcome":"correct","score":1.0,"maxScore":1.0},""" +
                """{"pointId":"ct_l2","outcome":"incorrect","score":0.0,"maxScore":1.0},""" +
                """{"pointId":"ct_l3","outcome":"incorrect","score":0.0,"maxScore":1.0}]""",
            points(mixed),
        )
    }

    @Test
    fun set配对match非法作答整题零分且逐行点全错() {
        val matched = """{"answer":[["ct_l1","ct_r1"],["ct_l2","ct_r2"]],"mode":"matched","points":["ct_l1","ct_l2"]}"""
        // 未知右项 / 重复右项 / 未知左项都是后端 invalid-response。
        for (response in listOf(
            """{"answer":[["ct_l1","ct_r9"],["ct_l2","ct_r2"]]}""",
            """{"answer":[["ct_l1","ct_r1"],["ct_l2","ct_r1"]]}""",
            """{"answer":[["ct_x","ct_r1"]]}""",
            """{"answer":"ct_l1"}""",
            """{}""",
        )) {
            val graded = grade("set", matched, response)
            assertEquals(0.0, graded.score, response)
            assertEquals(2.0, graded.max, response)
            assertEquals(
                """[{"pointId":"ct_l1","outcome":"incorrect","score":0.0,"maxScore":1.0},""" +
                    """{"pointId":"ct_l2","outcome":"incorrect","score":0.0,"maxScore":1.0}]""",
                points(graded),
                response,
            )
        }
    }

    @Test
    fun match左项缺pair按不合法题目整题零分且点全错() {
        // 后端 match.test.ts：left 多出 L3 但 pairs 没有覆盖 → match.invalid-payload，
        // 整题 maxScore = 3、score = 0，三个左项的点都记 0 分。
        val spec = """{"answer":[["ct_l1","ct_r1"],["ct_l2","ct_r2"]],"mode":"matched",""" +
            """"points":["ct_l1","ct_l2","ct_l3"]}"""
        val graded = grade("set", spec, """{"answer":[["ct_l1","ct_r1"],["ct_l2","ct_r2"]]}""")
        assertEquals(0.0, graded.score)
        assertEquals(3.0, graded.max)
        assertEquals(
            """[{"pointId":"ct_l1","outcome":"incorrect","score":0.0,"maxScore":1.0},""" +
                """{"pointId":"ct_l2","outcome":"incorrect","score":0.0,"maxScore":1.0},""" +
                """{"pointId":"ct_l3","outcome":"incorrect","score":0.0,"maxScore":1.0}]""",
            points(graded),
        )
    }

    @Test
    fun order一个点满分等于槽位数并按位置给分() {
        val spec = """{"answers":[["ct_1","ct_2","ct_3"]],"partialCredit":"position","points":["ci_order"]}"""
        val full = grade("order", spec, """{"order":["ct_1","ct_2","ct_3"]}""")
        assertEquals(1.0, full.score)
        assertEquals(
            """[{"pointId":"ci_order","outcome":"correct","score":3.0,"maxScore":3.0}]""",
            points(full),
        )

        val partial = grade("order", spec, """{"order":["ct_1","ct_3","ct_2"]}""")
        assertEquals(1.0 / 3.0, partial.score, 1e-9)
        assertEquals(
            """[{"pointId":"ci_order","outcome":"partial","score":1.0,"maxScore":3.0}]""",
            points(partial),
        )

        val wrong = grade("order", spec, """{"order":["ct_2","ct_3","ct_1"]}""")
        assertEquals(0.0, wrong.score)
        assertEquals(
            """[{"pointId":"ci_order","outcome":"incorrect","score":0.0,"maxScore":3.0}]""",
            points(wrong),
        )

        val none = """{"answers":[["ct_1","ct_2","ct_3"]],"partialCredit":"none","points":["ci_order"]}"""
        val nonePartial = grade("order", none, """{"order":["ct_1"]}""")
        assertEquals(0.0, nonePartial.score)
        assertEquals(
            """[{"pointId":"ci_order","outcome":"incorrect","score":0.0,"maxScore":3.0}]""",
            points(nonePartial),
        )
        assertEquals(1.0, grade("order", none, """{"order":["ct_1","ct_2","ct_3"]}""").score)
    }

    @Test
    fun perBlank每个空位一个点且得分0或1() {
        val spec = """{"answers":[["好"],["MA"]],"normalization":["trim","trim-lower"],"points":["bl_1","bl_2"]}"""
        val full = grade("per_blank", spec, """{"blanks":[" 好 ","ma"]}""")
        assertEquals(2.0, full.score)
        assertEquals(2.0, full.max)
        assertEquals(
            """[{"pointId":"bl_1","outcome":"correct","score":1.0,"maxScore":1.0},""" +
                """{"pointId":"bl_2","outcome":"correct","score":1.0,"maxScore":1.0}]""",
            points(full),
        )

        val partial = grade("per_blank", spec, """{"blanks":["好","x"]}""")
        assertEquals(1.0, partial.score)
        assertEquals(2.0, partial.max)
        assertEquals(
            """[{"pointId":"bl_1","outcome":"correct","score":1.0,"maxScore":1.0},""" +
                """{"pointId":"bl_2","outcome":"incorrect","score":0.0,"maxScore":1.0}]""",
            points(partial),
        )

        val input = grade(
            "per_blank",
            """{"answers":[["mingzi","ming zi"]],"normalization":["trim-lower"],"points":["ci_input"]}""",
            """{"blanks":["MINGZI"]}""",
        )
        assertEquals(1.0, input.score)
        assertEquals(
            """[{"pointId":"ci_input","outcome":"correct","score":1.0,"maxScore":1.0}]""",
            points(input),
        )
    }

    @Test
    fun 本地内容没有points参数时不输出逐点结果() {
        val graded = grade("exact", """{"answer":"b"}""", """{"answer":"b"}""")
        assertEquals(null, graded.detail?.get("points"))
    }
}
