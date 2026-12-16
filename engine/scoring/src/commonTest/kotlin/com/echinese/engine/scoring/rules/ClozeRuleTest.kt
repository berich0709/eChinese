package com.echinese.engine.scoring.rules

import com.echinese.core.model.play.ScoringSpec
import com.echinese.core.model.score.ScoreResult
import com.echinese.engine.scoring.api.ScoringEngine
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.contentOrNull
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

/**
 * 新版填空（cloze）对照测试：样例逐条取自后端
 * `packages/edu/specs/src/specs/cloze.test.ts` 的 clozeEvaluate 用例（origin/main）。
 *
 * 后端空 id / 候选 id 是 bl_… / opt_…；这里用 B1..B3 / C1..C5 对应测试里的 blankId() / optionId()：
 * - INPUT：两个 input 空，B2 用 trim-lower；
 * - SELECT：select 空候选 C1 / C2，正确 C1；
 * - BANK：共享词库 C1..C4，B1 是示例空（正确答案 C1），B2 / B3 计分（C2 / C3）；
 * - SHARED：B1 / B2 都选 C1（候选可复用）。
 *
 * 16 条 clozeEvaluate 样例逐条核对 score / max / 逐点 outcomes / 逐空 results。
 * 后端另外 3 条 invalid-payload（没有非示例空、非示例空没有答案、答案不在词库）由适配器直接跳过
 * （见 core/data 的 LearnClozeAdapterTest），本规则对空 answers 返回 Ungraded，不参与对照。
 */
class ClozeRuleTest {
    private val engine = ScoringEngine(builtInRules())

    private data class Sample(
        val name: String,
        val spec: String,
        val response: String,
        val score: Double,
        val max: Double,
        val outcomes: List<String>,
    )

    private val inputSpec =
        """{"answers":{"B1":["好"],"B2":["MA"]},"normalization":{"B1":"trim","B2":"trim-lower"},"points":["B1","B2"]}"""
    private val selectSpec =
        """{"answers":{"B1":["C1"]},"candidates":{"B1":["C1","C2"]},"points":["B1"]}"""
    private val bankSpec =
        """{"answers":{"B2":["C2"],"B3":["C3"]},"candidates":{"B2":["C1","C2","C3","C4"],"B3":["C1","C2","C3","C4"]},"points":["B2","B3"]}"""
    private val sharedSpec =
        """{"answers":{"B1":["C1"],"B2":["C1"]},"candidates":{"B1":["C1","C2"],"B2":["C1","C2"]},"points":["B1","B2"]}"""

    /** 后端 clozeEvaluate 的 16 条可对照样例（顺序按后端 cloze.test.ts 的 evaluate describe）。 */
    private val samples: List<Sample> = listOf(
        Sample(
            name = "input 归一化全对（trim / trim-lower）",
            spec = inputSpec,
            response = """{"blanks":{"B1":" 好 ","B2":"MA "}}""",
            score = 2.0,
            max = 2.0,
            outcomes = listOf("correct", "correct"),
        ),
        Sample(
            name = "input 部分对：输出的逐空 points 如实记录",
            spec = inputSpec,
            response = """{"blanks":{"B1":"好","B2":"呀"}}""",
            score = 1.0,
            max = 2.0,
            outcomes = listOf("correct", "incorrect"),
        ),
        Sample(
            name = "input 空作答对象（缺空按答错）",
            spec = inputSpec,
            response = """{"blanks":{}}""",
            score = 0.0,
            max = 2.0,
            outcomes = listOf("incorrect", "incorrect"),
        ),
        Sample(
            name = "select 候选 ID 精确比较：正确",
            spec = selectSpec,
            response = """{"blanks":{"B1":"C1"}}""",
            score = 1.0,
            max = 1.0,
            outcomes = listOf("correct"),
        ),
        Sample(
            name = "select 候选 ID 精确比较：错误",
            spec = selectSpec,
            response = """{"blanks":{"B1":"C2"}}""",
            score = 0.0,
            max = 1.0,
            outcomes = listOf("incorrect"),
        ),
        Sample(
            name = "bank 全对：示例空 B1 不进入 points",
            spec = bankSpec,
            response = """{"blanks":{"B2":"C2","B3":"C3"}}""",
            score = 2.0,
            max = 2.0,
            outcomes = listOf("correct", "correct"),
        ),
        Sample(
            name = "bank 部分对：选到干扰项 C4 的那空判错",
            spec = bankSpec,
            response = """{"blanks":{"B2":"C4","B3":"C3"}}""",
            score = 1.0,
            max = 2.0,
            outcomes = listOf("incorrect", "correct"),
        ),
        Sample(
            name = "共享候选：两个空都选 C1 合法、逐空判分",
            spec = sharedSpec,
            response = """{"blanks":{"B1":"C1","B2":"C1"}}""",
            score = 2.0,
            max = 2.0,
            outcomes = listOf("correct", "correct"),
        ),
        Sample(
            name = "invalid-response：缺少 blanks 字段",
            spec = inputSpec,
            response = """{}""",
            score = 0.0,
            max = 2.0,
            outcomes = listOf("incorrect", "incorrect"),
        ),
        Sample(
            name = "invalid-response：未知空 id",
            spec = inputSpec,
            response = """{"blanks":{"B9":"x"}}""",
            score = 0.0,
            max = 2.0,
            outcomes = listOf("incorrect", "incorrect"),
        ),
        Sample(
            name = "invalid-response：blanks 不是对象",
            spec = inputSpec,
            response = """{"blanks":"x"}""",
            score = 0.0,
            max = 2.0,
            outcomes = listOf("incorrect", "incorrect"),
        ),
        Sample(
            name = "invalid-response：select 填了不存在的候选",
            spec = selectSpec,
            response = """{"blanks":{"B1":"C9"}}""",
            score = 0.0,
            max = 1.0,
            outcomes = listOf("incorrect"),
        ),
        Sample(
            name = "invalid-response：给示例空作答（B1）",
            spec = bankSpec,
            response = """{"blanks":{"B1":"C1"}}""",
            score = 0.0,
            max = 2.0,
            outcomes = listOf("incorrect", "incorrect"),
        ),
        Sample(
            name = "invalid-response：bank 填了不存在的候选",
            spec = bankSpec,
            response = """{"blanks":{"B2":"C9"}}""",
            score = 0.0,
            max = 2.0,
            outcomes = listOf("incorrect", "incorrect"),
        ),
        Sample(
            name = "invalid-response：多余字段",
            spec = bankSpec,
            response = """{"blanks":{"B2":"C2","B3":"C3"},"extra":1}""",
            score = 0.0,
            max = 2.0,
            outcomes = listOf("incorrect", "incorrect"),
        ),
        Sample(
            name = "invalid-response：bank 缺少 blanks 字段",
            spec = bankSpec,
            response = """{}""",
            score = 0.0,
            max = 2.0,
            outcomes = listOf("incorrect", "incorrect"),
        ),
    )

    private fun grade(sample: Sample): ScoreResult.Graded {
        val spec = Json.parseToJsonElement(sample.spec) as JsonObject
        val response = Json.parseToJsonElement(sample.response) as JsonObject
        val result = engine.score(ScoringSpec("cloze", spec), response)
        assertTrue(result is ScoreResult.Graded, "${sample.name}：应为已判分，实际 $result")
        return result
    }

    @Test
    fun 后端clozeEvaluate样例逐条一致() {
        samples.forEach { sample ->
            val graded = grade(sample)
            assertEquals(sample.score, graded.score, "${sample.name}：score")
            assertEquals(sample.max, graded.max, "${sample.name}：max")
            val spec = Json.parseToJsonElement(sample.spec) as JsonObject
            val answers = spec["answers"] as JsonObject
            val points = assertNotNull(graded.detail?.get("points") as? JsonArray, sample.name).map {
                it as JsonObject
            }
            assertEquals(
                answers.keys.toList(),
                points.map { (it["pointId"] as JsonPrimitive).content },
                "${sample.name}：每个非示例空一个计分点（pointId = 空 id）",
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
            // expected / results：与作答同构的空 id 映射，插件据此标标准答案与对错。
            val expected = ((graded.detail?.get("expected") as? JsonObject)?.get("blanks") as JsonObject)
            assertEquals(answers.keys, expected.keys, "${sample.name}：expected 只列非示例空")
            for ((blankId, value) in answers) {
                val first = when (value) {
                    is JsonArray -> (value.first() as JsonPrimitive).content
                    else -> (value as JsonPrimitive).content
                }
                assertEquals(first, (expected[blankId] as JsonPrimitive).content, "${sample.name}：$blankId expected")
            }
            val results = ((graded.detail?.get("results") as? JsonObject)?.get("blanks") as JsonObject)
            assertEquals(answers.keys, results.keys, "${sample.name}：results 只列非示例空")
            assertEquals(
                sample.outcomes.map { it == "correct" },
                answers.keys.map { (results[it] as JsonPrimitive).booleanOrNull },
                "${sample.name}：逐空 results 与 outcome 一致",
            )
        }
    }

    @Test
    fun 对照样例数量() {
        assertEquals(16, samples.size, "cloze.test.ts 的 clozeEvaluate 可对照样例数")
    }

    @Test
    fun 没有points参数或点id对不上时不输出逐点结果() {
        val withoutPoints = engine.score(
            ScoringSpec(
                "cloze",
                Json.parseToJsonElement("""{"answers":{"B1":["好"]},"normalization":{"B1":"trim"}}""") as JsonObject,
            ),
            Json.parseToJsonElement("""{"blanks":{"B1":" 好 "}}""") as JsonObject,
        ) as ScoreResult.Graded
        assertEquals(1.0, withoutPoints.score)
        assertEquals(1.0, withoutPoints.max)
        assertTrue(withoutPoints.detail?.get("points") == null)
        assertTrue(withoutPoints.detail?.get("results") != null)

        val wrongPoints = engine.score(
            ScoringSpec(
                "cloze",
                Json.parseToJsonElement("""{"answers":{"B1":["好"]},"points":["B2"]}""") as JsonObject,
            ),
            Json.parseToJsonElement("""{"blanks":{"B1":"好"}}""") as JsonObject,
        ) as ScoreResult.Graded
        assertEquals(1.0, wrongPoints.score)
        assertTrue(wrongPoints.detail?.get("points") == null, "points 与 answers 的键对不上时不输出逐点结果")
    }

    @Test
    fun 参数缺失或答案不合法时不判分() {
        assertUngraded("""{"points":["B1"]}""", """{"blanks":{"B1":"好"}}""")
        assertUngraded("""{"answers":{}}""", """{"blanks":{}}""")
        assertUngraded("""{"answers":{"B1":[]}}""", """{"blanks":{"B1":"好"}}""")
        assertUngraded("""{"answers":{"B1":1}}""", """{"blanks":{"B1":"1"}}""")
    }

    private fun assertUngraded(spec: String, response: String) {
        val result = engine.score(
            ScoringSpec("cloze", Json.parseToJsonElement(spec) as JsonObject),
            Json.parseToJsonElement(response) as JsonObject,
        )
        assertEquals(ScoreResult.Ungraded, result)
    }
}
