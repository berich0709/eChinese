package com.echinese.engine.scoring.rules

import com.echinese.core.model.play.ScoringSpec
import com.echinese.core.model.score.ScoreResult
import com.echinese.engine.scoring.api.ScoringEngine
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlin.test.Test
import kotlin.test.assertEquals

class OrderRuleTest {
    private val engine = ScoringEngine(builtInRules())

    /** 原始判分结果（含 detail）。 */
    private fun raw(spec: String, response: String): ScoreResult = engine.score(
        ScoringSpec("order", Json.parseToJsonElement(spec) as JsonObject),
        Json.parseToJsonElement(response) as JsonObject,
    )

    /** 只比较分数：detail（含 expected）由下面的专门用例检查。 */
    private fun score(spec: String, response: String): ScoreResult =
        raw(spec, response).let { (it as? ScoreResult.Graded)?.copy(detail = null) ?: it }

    @Test
    fun 结果带标准答案() {
        val graded = raw("""{"answers":[["t2","t5"],["t5","t2"]]}""", "{}") as ScoreResult.Graded
        assertEquals(Json.parseToJsonElement("""["t2","t5"]"""), graded.detail?.get("expected"))
    }

    @Test
    fun 单一顺序全对得满分() {
        assertEquals(
            ScoreResult.Graded(1.0),
            score(
                """{"answers":[["t2","t5","t6","t3","t1"]]}""",
                """{"order":["t2","t5","t6","t3","t1"]}""",
            ),
        )
    }

    @Test
    fun 顺序错得零分() {
        assertEquals(
            ScoreResult.Graded(0.0),
            score(
                """{"answers":[["t2","t5","t6","t3","t1"]]}""",
                """{"order":["t5","t2","t6","t3","t1"]}""",
            ),
        )
    }

    @Test
    fun 缺少一个词得零分() {
        assertEquals(
            ScoreResult.Graded(0.0),
            score(
                """{"answers":[["t2","t5","t6","t3","t1"]]}""",
                """{"order":["t2","t5","t6","t3"]}""",
            ),
        )
    }

    @Test
    fun 多个可接受顺序_命中任意一种满分() {
        assertEquals(
            ScoreResult.Graded(1.0),
            score(
                """{"answers":[["t2","t5","t6","t3","t1"],["t5","t2","t6","t3","t1"]]}""",
                """{"order":["t5","t2","t6","t3","t1"]}""",
            ),
        )
    }

    @Test
    fun 多个可接受顺序_都不命中零分() {
        assertEquals(
            ScoreResult.Graded(0.0),
            score(
                """{"answers":[["t2","t5","t6","t3","t1"],["t5","t2","t6","t3","t1"]]}""",
                """{"order":["t2","t6","t5","t3","t1"]}""",
            ),
        )
    }

    @Test
    fun 空作答得零分() {
        assertEquals(
            ScoreResult.Graded(0.0),
            score("""{"answers":[["t2","t5"]]}""", "{}"),
        )
    }

    @Test
    fun order为空数组得零分() {
        assertEquals(
            ScoreResult.Graded(0.0),
            score("""{"answers":[["t2","t5"]]}""", """{"order":[]}"""),
        )
    }

    @Test
    fun order不是数组得零分() {
        assertEquals(
            ScoreResult.Graded(0.0),
            score("""{"answers":[["t2","t5"]]}""", """{"order":"t2"}"""),
        )
    }

    @Test
    fun 参数缺失不判分() {
        assertEquals(ScoreResult.Ungraded, score("{}", """{"order":["t2"]}"""))
    }

    @Test
    fun answers为空不判分() {
        assertEquals(ScoreResult.Ungraded, score("""{"answers":[]}""", """{"order":["t2"]}"""))
    }

    @Test
    fun 某种可接受顺序为空不判分() {
        assertEquals(
            ScoreResult.Ungraded,
            score("""{"answers":[[],["t2"]]}""", """{"order":["t2"]}"""),
        )
    }

    @Test
    fun answers内层不是数组不判分() {
        assertEquals(
            ScoreResult.Ungraded,
            score("""{"answers":["t2","t5"]}""", """{"order":["t2","t5"]}"""),
        )
    }

    @Test
    fun 额外字段被忽略() {
        assertEquals(
            ScoreResult.Graded(1.0),
            score(
                """{"answers":[["t2","t5"]],"caption":"ignore","nested":{"x":1}}""",
                """{"order":["t2","t5"],"elapsedMs":42}""",
            ),
        )
    }

    @Test
    fun 默认不忽略标点与空格() {
        assertEquals(
            ScoreResult.Graded(0.0),
            score(
                """{"answers":[["我","爱","中文","。"]]}""",
                """{"order":["我","爱","中文"]}""",
            ),
        )
    }

    @Test
    fun 忽略标点后命中() {
        assertEquals(
            ScoreResult.Graded(1.0),
            score(
                """{"answers":[["我","爱","中文","。"]],"ignore_punctuation":true}""",
                """{"order":["我","爱","中文"]}""",
            ),
        )
    }

    @Test
    fun 忽略空格后命中() {
        assertEquals(
            ScoreResult.Graded(1.0),
            score(
                """{"answers":[["我","要"," ","面条"]],"ignore_whitespace":true}""",
                """{"order":["我","要","面条"]}""",
            ),
        )
    }

    @Test
    fun 标点与空格同时忽略() {
        assertEquals(
            ScoreResult.Graded(1.0),
            score(
                """{"answers":[["我","要","一碗","面条","。"]],"ignore_punctuation":true,"ignore_whitespace":true}""",
                """{"order":["我 ","要","一碗","面条"]}""",
            ),
        )
    }

    @Test
    fun `P1-10 作答带被忽略的标点元素仍判对`() {
        assertEquals(
            ScoreResult.Graded(1.0),
            score(
                """{"answers":[["我","爱","中文"]],"ignore_punctuation":true}""",
                """{"order":["我","爱","中文","。"]}""",
            ),
        )
    }

    @Test
    fun `P1-10 作答带被忽略的空格元素仍判对`() {
        assertEquals(
            ScoreResult.Graded(1.0),
            score(
                """{"answers":[["我","要","面条"]],"ignore_whitespace":true}""",
                """{"order":["我","要"," ","面条"]}""",
            ),
        )
    }

    @Test
    fun 忽略空格后多余元素仍判错() {
        assertEquals(
            ScoreResult.Graded(0.0),
            score(
                """{"answers":[["ni","hao"]],"ignore_whitespace":true}""",
                """{"order":["ni","hao","ma"]}""",
            ),
        )
    }

    @Test
    fun 规范化后某种顺序为空不判分() {
        assertEquals(
            ScoreResult.Ungraded,
            score(
                """{"answers":[["。"]],"ignore_punctuation":true}""",
                """{"order":[]}""",
            ),
        )
    }
}
