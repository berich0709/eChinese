package com.echinese.engine.scoring.rules

import com.echinese.core.model.play.ScoringSpec
import com.echinese.core.model.score.ScoreResult
import com.echinese.engine.scoring.api.ScoringEngine
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlin.test.Test
import kotlin.test.assertEquals

class PerBlankRuleTest {
    private val engine = ScoringEngine(builtInRules())

    /** 原始判分结果（含 detail）。 */
    private fun raw(spec: String, response: String): ScoreResult = engine.score(
        ScoringSpec("per_blank", Json.parseToJsonElement(spec) as JsonObject),
        Json.parseToJsonElement(response) as JsonObject,
    )

    /** 只比较分数：detail（含 expected）由下面的专门用例检查。 */
    private fun score(spec: String, response: String): ScoreResult =
        raw(spec, response).let { (it as? ScoreResult.Graded)?.copy(detail = null) ?: it }

    @Test
    fun 结果带标准答案() {
        val graded = raw("""{"answers":[["bei"],["C"]]}""", "{}") as ScoreResult.Graded
        assertEquals(Json.parseToJsonElement("""[["bei"],["C"]]"""), graded.detail?.get("expected"))
    }

    @Test
    fun 全部填空正确得满分() {
        assertEquals(
            ScoreResult.Graded(4.0, max = 4.0),
            score(
                """{"answers":[["bei"],["C"],["A"],["E"]]}""",
                """{"blanks":["bei","C","A","E"]}""",
            ),
        )
    }

    @Test
    fun 全部填空错误得零分() {
        assertEquals(
            ScoreResult.Graded(0.0, max = 4.0),
            score(
                """{"answers":[["bei"],["C"],["A"],["E"]]}""",
                """{"blanks":["x","y","z","w"]}""",
            ),
        )
    }

    @Test
    fun 部分填空正确按答对空数给分() {
        assertEquals(
            ScoreResult.Graded(2.0, max = 4.0),
            score(
                """{"answers":[["bei"],["C"],["A"],["E"]]}""",
                """{"blanks":["bei","C","x","y"]}""",
            ),
        )
    }

    @Test
    fun 空数组作答得零分() {
        assertEquals(
            ScoreResult.Graded(0.0, max = 2.0),
            score("""{"answers":[["bei"],["C"]]}""", """{"blanks":[]}"""),
        )
    }

    @Test
    fun 缺少blanks字段得零分() {
        assertEquals(
            ScoreResult.Graded(0.0, max = 2.0),
            score("""{"answers":[["bei"],["C"]]}""", "{}"),
        )
    }

    @Test
    fun 参数缺失不判分() {
        assertEquals(ScoreResult.Ungraded, score("{}", """{"blanks":["bei"]}"""))
    }

    @Test
    fun 一个空多个正确答案_命中任意一个即可() {
        assertEquals(
            ScoreResult.Graded(2.0, max = 2.0),
            score(
                """{"answers":[["bei","bei4"],["C","c"]]}""",
                """{"blanks":["bei4","c"]}""",
            ),
        )
    }

    @Test
    fun 一个空多个正确答案_都不命中算错() {
        assertEquals(
            ScoreResult.Graded(0.0, max = 2.0),
            score(
                """{"answers":[["bei","bei4"],["C","c"]]}""",
                """{"blanks":["bei3","d"]}""",
            ),
        )
    }

    @Test
    fun 额外字段被忽略() {
        assertEquals(
            ScoreResult.Graded(2.0, max = 2.0),
            score(
                """{"answers":[["bei"],["C"]],"note":"ignore"}""",
                """{"blanks":["bei","C"],"elapsedMs":42}""",
            ),
        )
    }

    @Test
    fun 少填的空按答错处理() {
        assertEquals(
            ScoreResult.Graded(1.0, max = 2.0),
            score("""{"answers":[["bei"],["C"]]}""", """{"blanks":["bei"]}"""),
        )
    }

    @Test
    fun `P1-9 per_blank 满分等于空数_得分等于答对空数`() {
        val graded = raw(
            """{"answers":[["bei"],["C"],["A"],["E"]]}""",
            """{"blanks":["bei","C","x","y"]}""",
        ) as ScoreResult.Graded
        assertEquals(2.0, graded.score)
        assertEquals(4.0, graded.max)
    }

    @Test
    fun answers为空不判分() {
        assertEquals(ScoreResult.Ungraded, score("""{"answers":[]}""", """{"blanks":[]}"""))
    }

    @Test
    fun answers不是数组不判分() {
        assertEquals(ScoreResult.Ungraded, score("""{"answers":"bei"}""", """{"blanks":["bei"]}"""))
    }
}
