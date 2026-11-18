package com.echinese.engine.scoring.rules

import com.echinese.core.model.content.ScoringSpec
import com.echinese.core.model.score.ScoreResult
import com.echinese.engine.scoring.api.ScoringEngine
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlin.test.Test
import kotlin.test.assertEquals

class SetRuleTest {
    private val engine = ScoringEngine(builtInRules())

    /** 原始判分结果（含 detail）。 */
    private fun raw(spec: String, response: String): ScoreResult = engine.score(
        ScoringSpec("set", Json.parseToJsonElement(spec) as JsonObject),
        Json.parseToJsonElement(response) as JsonObject,
    )

    /** 只比较分数：detail（含 expected）由下面的专门用例检查。 */
    private fun score(spec: String, response: String): ScoreResult =
        raw(spec, response).let { (it as? ScoreResult.Graded)?.copy(detail = null) ?: it }

    @Test
    fun 结果带标准答案() {
        val graded = raw("""{"answer":["a","b"]}""", "{}") as ScoreResult.Graded
        assertEquals(Json.parseToJsonElement("""["a","b"]"""), graded.detail?.get("expected"))
    }

    @Test
    fun 多选全对_顺序无关() {
        assertEquals(
            ScoreResult.Graded(1.0),
            score("""{"answer":["a","b","c"]}""", """{"answer":["c","a","b"]}"""),
        )
    }

    @Test
    fun 多选全错() {
        assertEquals(
            ScoreResult.Graded(0.0),
            score("""{"answer":["a","b"]}""", """{"answer":["c","d"]}"""),
        )
    }

    @Test
    fun 按比例_部分正确() {
        assertEquals(
            ScoreResult.Graded(0.5),
            score("""{"answer":["a","b","c","d"],"mode":"proportional"}""", """{"answer":["a","b"]}"""),
        )
    }

    @Test
    fun 按比例_误选扣分() {
        assertEquals(
            ScoreResult.Graded(0.25),
            score("""{"answer":["a","b","c","d"],"mode":"partial"}""", """{"answer":["a","b","x"]}"""),
        )
    }

    @Test
    fun 空作答得零分() {
        assertEquals(ScoreResult.Graded(0.0), score("""{"answer":["a","b"]}""", "{}"))
    }

    @Test
    fun 参数缺失不判分() {
        assertEquals(ScoreResult.Ungraded, score("{}", """{"answer":["a"]}"""))
    }

    @Test
    fun 额外字段被忽略() {
        assertEquals(
            ScoreResult.Graded(1.0),
            score(
                """{"answer":["a","b"],"caption":"ignore","nested":{"x":1}}""",
                """{"answer":["b","a"],"elapsedMs":12}""",
            ),
        )
    }

    @Test
    fun 配对按对判分_顺序无关() {
        assertEquals(
            ScoreResult.Graded(1.0),
            score(
                """{"answer":[["l1","r1"],["l2","r2"]],"mode":"proportional"}""",
                """{"answer":[["l2","r2"],["l1","r1"]]}""",
            ),
        )
    }

    @Test
    fun 配对部分正确_错配扣分() {
        assertEquals(
            ScoreResult.Graded(0.5),
            score(
                """{"answer":[["l1","r1"],["l2","r2"],["l3","r3"],["l4","r4"]],"mode":"proportional"}""",
                """{"answer":[["l1","r1"],["l2","r2"],["l3","r3"],["l4","r9"]]}""",
            ),
        )
    }

    @Test
    fun 默认模式是全对才给分() {
        assertEquals(
            ScoreResult.Graded(0.0),
            score("""{"answer":["a","b"]}""", """{"answer":["a"]}"""),
        )
    }

    @Test
    fun 重复选择不算额外项() {
        assertEquals(
            ScoreResult.Graded(1.0),
            score("""{"answer":["a","b"]}""", """{"answer":["a","b","b"]}"""),
        )
    }

    @Test
    fun answer不是数组不判分() {
        assertEquals(ScoreResult.Ungraded, score("""{"answer":"a"}""", """{"answer":["a"]}"""))
    }
}
