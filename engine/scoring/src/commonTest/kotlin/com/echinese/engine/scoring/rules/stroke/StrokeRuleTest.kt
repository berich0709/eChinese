package com.echinese.engine.scoring.rules.stroke

import com.echinese.core.model.content.ScoringSpec
import com.echinese.core.model.score.ScoreResult
import com.echinese.engine.scoring.api.ScoringEngine
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.boolean
import kotlinx.serialization.json.int
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class StrokeRuleTest {
    private val engine = ScoringEngine(listOf(StrokeRule))

    private fun grade(spec: String, response: String): ScoreResult = engine.score(
        ScoringSpec("stroke", Json.parseToJsonElement(spec) as JsonObject),
        Json.parseToJsonElement(response) as JsonObject,
    )

    private fun graded(result: ScoreResult): ScoreResult.Graded = result as ScoreResult.Graded

    private fun detail(result: ScoreResult): JsonObject = graded(result).detail!!

    private fun verdicts(result: ScoreResult): List<String> =
        detail(result)["verdicts"]!!.jsonArray.map { it.jsonPrimitive.content }

    private fun spec(tolerance: String = DEFAULT_TOLERANCE, strokes: String = STANDARD): String =
        """{"strokes":$strokes,"tolerance":$tolerance}"""

    @Test
    fun 全部正确得满分() {
        val result = grade(spec(), ALL_CORRECT)
        assertEquals(1.0, graded(result).score)
        assertTrue(graded(result).correct)
        assertEquals(listOf("Ok", "Ok", "Ok"), verdicts(result))
        assertEquals(false, detail(result)["countMismatch"]!!.jsonPrimitive.boolean)
        assertEquals(3, detail(result)["expectedCount"]!!.jsonPrimitive.int)
        assertEquals(3, detail(result)["actualCount"]!!.jsonPrimitive.int)
    }

    @Test
    fun 少一笔直接判错() {
        val result = grade(spec(), """{"strokes":[{"points":[[22,41],[52,41],[82,41]]},{"points":[[52,15],[52,28],[24,87]]}]}""")
        assertEquals(0.0, graded(result).score)
        assertEquals(true, detail(result)["countMismatch"]!!.jsonPrimitive.boolean)
        assertEquals(3, detail(result)["expectedCount"]!!.jsonPrimitive.int)
        assertEquals(2, detail(result)["actualCount"]!!.jsonPrimitive.int)
        assertEquals(listOf("Ok", "Ok", "TooShort"), verdicts(result))
    }

    @Test
    fun 多一笔直接判错() {
        val extra = """{"strokes":[
            {"points":[[22,41],[52,41],[82,41]]},
            {"points":[[52,15],[52,28],[52,41],[50.5,53],[46,65],[38,76],[24,87]]},
            {"points":[[54,47],[59,57],[65,66],[72,74],[79,81],[86,87]]},
            {"points":[[10,90],[20,90],[30,90]]}
        ]}"""
        val result = grade(spec(), extra)
        assertEquals(0.0, graded(result).score)
        assertEquals(true, detail(result)["countMismatch"]!!.jsonPrimitive.boolean)
        assertEquals(4, detail(result)["actualCount"]!!.jsonPrimitive.int)
        assertEquals(listOf("Ok", "Ok", "Ok"), verdicts(result))
    }

    @Test
    fun 方向反了判错() {
        val reversed = """
            {"strokes":[
              {"points":[[82,41],[52,41],[22,41]]},
              {"points":[[52,15],[52,28],[52,41],[50.5,53],[46,65],[38,76],[24,87]]},
              {"points":[[54,47],[59,57],[65,66],[72,74],[79,81],[86,87]]}
            ]}
        """.trimIndent()
        val result = grade(spec(), reversed)
        assertEquals(0.0, graded(result).score)
        assertEquals("WrongStart", verdicts(result).first())
    }

    @Test
    fun 起点阈值参数生效() {
        val track = """{"strokes":[{"points":[[40,40],[50,40],[80,40]]}]}"""
        val lenient = grade(spec(tolerance = """{"start":30}""", strokes = ONE_STROKE), track)
        val strict = grade(spec(tolerance = """{"start":5}""", strokes = ONE_STROKE), track)
        assertEquals(1.0, graded(lenient).score)
        assertEquals(0.0, graded(strict).score)
        assertEquals("WrongStart", verdicts(strict).first())
    }

    @Test
    fun 平均偏离阈值参数生效() {
        val track = """{"strokes":[{"points":[[20,46],[50,46],[80,46]]}]}"""
        val lenient = grade(spec(tolerance = """{"mean":9}""", strokes = ONE_STROKE), track)
        val strict = grade(spec(tolerance = """{"mean":4}""", strokes = ONE_STROKE), track)
        assertEquals(1.0, graded(lenient).score)
        assertEquals(0.0, graded(strict).score)
        assertEquals("OffPath", verdicts(strict).first())
    }

    @Test
    fun 最少点数阈值参数生效() {
        val track = """{"strokes":[{"points":[[22,41],[52,41],[82,41]]}]}"""
        val lenient = grade(spec(tolerance = """{"min_points":3}""", strokes = ONE_STROKE), track)
        val strict = grade(spec(tolerance = """{"min_points":5}""", strokes = ONE_STROKE), track)
        assertEquals(1.0, graded(lenient).score)
        assertEquals(0.0, graded(strict).score)
        assertEquals("TooShort", verdicts(strict).first())
    }

    @Test
    fun 标准笔画也可以来自payload() {
        val payloadSpec = """{"payload":{"strokes":$STANDARD},"tolerance":$DEFAULT_TOLERANCE}"""
        val result = grade(payloadSpec, ALL_CORRECT)
        assertEquals(1.0, graded(result).score)
        assertEquals(listOf("Ok", "Ok", "Ok"), verdicts(result))
    }

    @Test
    fun 标准笔画缺省时不判分() {
        assertEquals(ScoreResult.Ungraded, grade("""{"tolerance":$DEFAULT_TOLERANCE}""", ALL_CORRECT))
        assertEquals(ScoreResult.Ungraded, grade("""{"strokes":[],"tolerance":$DEFAULT_TOLERANCE}""", ALL_CORRECT))
    }

    @Test
    fun 标准笔画格式非法时不判分() {
        val broken = """{"strokes":[{"median":[[20,40]]}],"tolerance":$DEFAULT_TOLERANCE}"""
        assertEquals(ScoreResult.Ungraded, grade(broken, ALL_CORRECT))
    }

    @Test
    fun 非法阈值参数时不判分() {
        assertEquals(ScoreResult.Ungraded, grade(spec(tolerance = """{"start":-1}"""), ALL_CORRECT))
        assertEquals(ScoreResult.Ungraded, grade(spec(tolerance = """{"mean":"abc"}"""), ALL_CORRECT))
        assertEquals(ScoreResult.Ungraded, grade(spec(tolerance = """{"min_points":0}"""), ALL_CORRECT))
    }

    @Test
    fun 空作答得零分() {
        val result = grade(spec(), "{}")
        assertEquals(0.0, graded(result).score)
        assertEquals(true, detail(result)["countMismatch"]!!.jsonPrimitive.boolean)
        assertEquals(listOf("TooShort", "TooShort", "TooShort"), verdicts(result))
    }

    @Test
    fun 作答点格式非法按空轨迹判错() {
        val result = grade(spec(), """{"strokes":[{"points":[[22]]},{}]}""")
        assertEquals(0.0, graded(result).score)
        assertEquals(listOf("TooShort", "TooShort", "TooShort"), verdicts(result))
    }

    @Test
    fun detail带每一笔的序号和标准笔画() {
        val result = grade(spec(), ALL_CORRECT)
        val strokes = detail(result)["strokes"]!!.jsonArray
        assertEquals(listOf(0, 1, 2), strokes.map { it.jsonObject["index"]!!.jsonPrimitive.int })
        assertEquals(listOf("Ok", "Ok", "Ok"), strokes.map { it.jsonObject["verdict"]!!.jsonPrimitive.content })
        val expected = detail(result)["expected"]!!.jsonObject["strokes"]!!.jsonArray
        assertEquals(3, expected.size)
        assertEquals(3, expected[0].jsonObject["points"]!!.jsonArray.size)
    }

    private companion object {
        const val DEFAULT_TOLERANCE = """{"start":16,"end":18,"mean":9}"""

        const val ONE_STROKE = """[{"median":[[20,40],[50,40],[80,40]]}]"""

        const val STANDARD = """[
            {"median":[[20,40],[50,40],[80,40]]},
            {"median":[[50,14],[50,27],[50,40],[48.5,52],[44,64],[36,75],[22,86]]},
            {"median":[[52,46],[57,56],[63,65],[70,73],[77,80],[84,86]]}
        ]"""

        const val ALL_CORRECT = """{"strokes":[
            {"points":[[22,41],[52,41],[82,41]]},
            {"points":[[52,15],[52,28],[52,41],[50.5,53],[46,65],[38,76],[24,87]]},
            {"points":[[54,47],[59,57],[65,66],[72,74],[79,81],[86,87]]}
        ]}"""
    }
}
