package com.echinese.engine.scoring.rules

import com.echinese.core.model.play.ScoringSpec
import com.echinese.core.model.score.ScoreResult
import com.echinese.engine.scoring.api.ScoringEngine
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

/**
 * 新版配对（per_row）对照测试：样例逐条取自后端
 * `packages/edu/specs/src/specs/match.test.ts` 的 matchEvaluate 用例（origin/main）。
 *
 * 后端 match 的行 id / 候选 id 是 ct_…；这里用 R1..R3 / C1..C3 对应测试里的 tokenId()：
 * - EXAMPLE_PAYLOAD：候选 C1/C2/C3，行 R1→C1、R2→C1（共享候选）、R3→C3 且 example: true；
 * - PAYLOAD：候选 C1/C2，行 R1→C1、R2→C2；
 * - 共享候选 / none 变体按后端测试构造。
 *
 * 13 条 matchEvaluate 样例逐条核对 score / max / 逐点 outcomes；
 * 后端另外 3 条 invalid-payload（无非示例行 / 非示例行缺正确候选）由适配器直接跳过（见 LearnMatchRowsAdapterTest），
 * 本规则对空 answers 返回 Ungraded，不参与对照。
 */
class PerRowRuleTest {
    private val engine = ScoringEngine(builtInRules())

    private data class Sample(
        val name: String,
        val spec: String,
        val response: String,
        val score: Double,
        val max: Double,
        val outcomes: List<String>,
    )

    private fun spec(
        answers: String,
        partialCredit: String? = null,
        candidates: String = """["C1","C2","C3"]""",
        points: String = """["R1","R2"]""",
    ): String = buildString {
        append("""{"answers":""").append(answers).append("""""")
        append(""","candidates":""").append(candidates).append("""""")
        if (partialCredit != null) append(""","partialCredit":""").append('"').append(partialCredit).append('"')
        append(""","points":""").append(points).append('}')
    }

    private val exampleAnswers = """{"R1":"C1","R2":"C1"}"""
    private val plainAnswers = """{"R1":"C1","R2":"C2"}"""

    /** matchEvaluate 的全部 13 条可对照样例（顺序按后端 match.test.ts 的 evaluate describe）。 */
    private val samples: List<Sample> = listOf(
        Sample(
            name = "只判非示例行，逐行给 points（默认 proportional，示例行不进入 points）",
            spec = spec(exampleAnswers),
            response = """{"rows":{"R1":"C1","R2":"C1"}}""",
            score = 2.0,
            max = 2.0,
            outcomes = listOf("correct", "correct"),
        ),
        Sample(
            name = "同一候选被多行选中合法、逐行判分：只有选错的那行判错",
            spec = spec(exampleAnswers),
            response = """{"rows":{"R1":"C1","R2":"C2"}}""",
            score = 1.0,
            max = 2.0,
            outcomes = listOf("correct", "incorrect"),
        ),
        Sample(
            name = "干扰项不影响判分（PAYLOAD 全对）",
            spec = spec(plainAnswers),
            response = """{"rows":{"R1":"C1","R2":"C2"}}""",
            score = 2.0,
            max = 2.0,
            outcomes = listOf("correct", "correct"),
        ),
        Sample(
            name = "干扰项不影响判分（共享候选两行都选它都正确）",
            spec = spec(exampleAnswers),
            response = """{"rows":{"R1":"C1","R2":"C1"}}""",
            score = 2.0,
            max = 2.0,
            outcomes = listOf("correct", "correct"),
        ),
        Sample(
            name = "全错",
            spec = spec(plainAnswers),
            response = """{"rows":{"R1":"C2","R2":"C1"}}""",
            score = 0.0,
            max = 2.0,
            outcomes = listOf("incorrect", "incorrect"),
        ),
        Sample(
            name = "空作答（rows 为空对象）",
            spec = spec(plainAnswers),
            response = """{"rows":{}}""",
            score = 0.0,
            max = 2.0,
            outcomes = listOf("incorrect", "incorrect"),
        ),
        Sample(
            name = "partialCredit=none 全对得满分",
            spec = spec(plainAnswers, partialCredit = "none"),
            response = """{"rows":{"R1":"C1","R2":"C2"}}""",
            score = 2.0,
            max = 2.0,
            outcomes = listOf("correct", "correct"),
        ),
        Sample(
            name = "partialCredit=none 只答对一行整题 0 分（逐点如实记录）",
            spec = spec(plainAnswers, partialCredit = "none"),
            response = """{"rows":{"R1":"C1"}}""",
            score = 0.0,
            max = 2.0,
            outcomes = listOf("correct", "incorrect"),
        ),
        Sample(
            name = "invalid-response：缺少 rows 字段",
            spec = spec(exampleAnswers),
            response = """{}""",
            score = 0.0,
            max = 2.0,
            outcomes = listOf("incorrect", "incorrect"),
        ),
        Sample(
            name = "invalid-response：未知行",
            spec = spec(exampleAnswers),
            response = """{"rows":{"R9":"C1"}}""",
            score = 0.0,
            max = 2.0,
            outcomes = listOf("incorrect", "incorrect"),
        ),
        Sample(
            name = "invalid-response：未知候选",
            spec = spec(exampleAnswers),
            response = """{"rows":{"R1":"C9"}}""",
            score = 0.0,
            max = 2.0,
            outcomes = listOf("incorrect", "incorrect"),
        ),
        Sample(
            name = "invalid-response：给示例行作答",
            spec = spec(exampleAnswers),
            response = """{"rows":{"R3":"C3","R2":"C1"}}""",
            score = 0.0,
            max = 2.0,
            outcomes = listOf("incorrect", "incorrect"),
        ),
        Sample(
            name = "invalid-response：多余字段",
            spec = spec(exampleAnswers),
            response = """{"rows":{"R1":"C1","R2":"C1"},"extra":1}""",
            score = 0.0,
            max = 2.0,
            outcomes = listOf("incorrect", "incorrect"),
        ),
    )

    private fun grade(sample: Sample): ScoreResult.Graded {
        val spec = Json.parseToJsonElement(sample.spec) as JsonObject
        val response = Json.parseToJsonElement(sample.response) as JsonObject
        val result = engine.score(ScoringSpec("per_row", spec), response)
        assertTrue(result is ScoreResult.Graded, "${sample.name}：应为已判分，实际 $result")
        return result
    }

    @Test
    fun 后端matchEvaluate样例逐条一致() {
        samples.forEach { sample ->
            val graded = grade(sample)
            assertEquals(sample.score, graded.score, "${sample.name}：score")
            assertEquals(sample.max, graded.max, "${sample.name}：max")
            val spec = Json.parseToJsonElement(sample.spec) as JsonObject
            val answers = spec["answers"] as JsonObject
            assertEquals(
                buildJsonObject { put("rows", answers) },
                graded.detail?.get("expected"),
                "${sample.name}：expected 与作答同构",
            )
            val points = assertNotNull(graded.detail?.get("points") as? JsonArray, sample.name).map {
                it as JsonObject
            }
            assertEquals(
                answers.keys.toList(),
                points.map { (it["pointId"] as JsonPrimitive).content },
                "${sample.name}：每个非示例行一个计分点（pointId = 行 id）",
            )
            assertEquals(
                sample.outcomes,
                points.map { (it["outcome"] as JsonPrimitive).content },
                "${sample.name}：逐点 outcome",
            )
            assertTrue(
                points.all { (it["maxScore"] as JsonPrimitive).content.toDouble() == 1.0 },
                "${sample.name}：每个点满分 1",
            )
            assertTrue(
                points.all { point ->
                    val outcome = (point["outcome"] as JsonPrimitive).content
                    val score = (point["score"] as JsonPrimitive).content.toDouble()
                    if (outcome == "correct") score == 1.0 else score == 0.0
                },
                "${sample.name}：逐点分数与 outcome 自洽",
            )
        }
    }

    @Test
    fun 对照样例数量() {
        assertEquals(13, samples.size, "match.test.ts 的 matchEvaluate 可对照样例数")
    }

    @Test
    fun 没有points参数时不输出逐点结果() {
        val graded = engine.score(
            ScoringSpec(
                "per_row",
                Json.parseToJsonElement("""{"answers":{"R1":"C1"},"candidates":["C1","C2"]}""") as JsonObject,
            ),
            Json.parseToJsonElement("""{"rows":{"R1":"C1"}}""") as JsonObject,
        ) as ScoreResult.Graded
        assertEquals(1.0, graded.score)
        assertEquals(1.0, graded.max)
        assertTrue(graded.detail?.get("points") == null)
    }

    @Test
    fun 参数缺失或没有计分行时不判分() {
        assertUngraded("""{"candidates":["C1"]}""", """{"rows":{"R1":"C1"}}""")
        assertUngraded("""{"answers":{}}""", """{"rows":{}}""")
        assertUngraded("""{"answers":{"R1":1}}""", """{"rows":{"R1":"C1"}}""")
    }

    private fun assertUngraded(spec: String, response: String) {
        val result = engine.score(
            ScoringSpec("per_row", Json.parseToJsonElement(spec) as JsonObject),
            Json.parseToJsonElement(response) as JsonObject,
        )
        assertEquals(ScoreResult.Ungraded, result)
    }
}
