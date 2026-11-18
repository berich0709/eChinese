package com.echinese.engine.scoring.rules

import com.echinese.core.model.content.ScoringSpec
import com.echinese.core.model.score.ScoreResult
import com.echinese.engine.scoring.api.ScoringEngine
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlin.test.Test
import kotlin.test.assertEquals

class NumericRuleTest {
    private val engine = ScoringEngine(builtInRules())

    private fun score(spec: String, response: String): ScoreResult = engine.score(
        ScoringSpec("numeric", Json.parseToJsonElement(spec) as JsonObject),
        Json.parseToJsonElement(response) as JsonObject,
    )

    @Test
    fun 整数全对得满分() {
        assertEquals(ScoreResult.Graded(1.0), score("""{"answer":42}""", """{"answer":42}"""))
    }

    @Test
    fun 误差边界内算对() {
        assertEquals(
            ScoreResult.Graded(1.0),
            score("""{"answer":3.14,"tolerance":0.01}""", """{"answer":3.15}"""),
        )
    }

    @Test
    fun 超出误差算错() {
        assertEquals(
            ScoreResult.Graded(0.0),
            score("""{"answer":3.14,"tolerance":0.01}""", """{"answer":3.151}"""),
        )
    }

    @Test
    fun 负数全错得零分() {
        assertEquals(ScoreResult.Graded(0.0), score("""{"answer":-2}""", """{"answer":2}"""))
    }

    @Test
    fun 空作答得零分() {
        assertEquals(ScoreResult.Graded(0.0), score("""{"answer":3.14}""", "{}"))
    }

    @Test
    fun 参数缺失不判分() {
        assertEquals(ScoreResult.Ungraded, score("{}", """{"answer":3.14}"""))
    }

    @Test
    fun 额外字段被忽略() {
        assertEquals(
            ScoreResult.Graded(1.0),
            score(
                """{"answer":3.14,"tolerance":0.001,"unit":"cm"}""",
                """{"answer":3.1405,"elapsedMs":9}""",
            ),
        )
    }

    @Test
    fun 数字字符串作答也接受() {
        assertEquals(
            ScoreResult.Graded(1.0),
            score("""{"answer":"3.14","tolerance":0.01}""", """{"answer":"3.145"}"""),
        )
    }

    @Test
    fun tolerance缺省时精确相等() {
        assertEquals(
            ScoreResult.Graded(0.0),
            score("""{"answer":5}""", """{"answer":5.1}"""),
        )
    }

    @Test
    fun 非数字作答得零分() {
        assertEquals(ScoreResult.Graded(0.0), score("""{"answer":5}""", """{"answer":"abc"}"""))
    }

    @Test
    fun 非法tolerance不判分() {
        assertEquals(
            ScoreResult.Ungraded,
            score("""{"answer":5,"tolerance":-1}""", """{"answer":5}"""),
        )
    }
}
