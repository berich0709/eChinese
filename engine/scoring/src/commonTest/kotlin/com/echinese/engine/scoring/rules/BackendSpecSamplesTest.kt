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
 * 对照测试：从后端 `packages/edu/specs/src/specs/{match,order,cloze,input}.test.ts` 与
 * `common.test.ts` 摘出的样例（输入 + 期望 outcome / score / maxScore），逐条跑本仓库的判分规则。
 *
 * 后端返回原始得分（0..maxScore）；本仓库 Graded 用 score / max 表示（per_blank 是答对空数 / 空数，
 * 其余规则是 0..1 比例 / 1），所以换算成「score / max × maxScore」比较。
 * 后端 outcome：满分 correct、大于 0 小于满分 partial、0 incorrect。
 */
class BackendSpecSamplesTest {
    private val engine = ScoringEngine(builtInRules())

    private data class Sample(
        val name: String,
        val rule: String,
        val spec: String,
        val response: String,
        val outcome: String,
        val score: Int,
        val maxScore: Int,
    )

    /** 直接判分；不是已判分就失败，避免「Ungraded 也算过」的假通过。 */
    private fun grade(sample: Sample): ScoreResult.Graded {
        val result = engine.score(
            ScoringSpec(sample.rule, Json.parseToJsonElement(sample.spec) as JsonObject),
            Json.parseToJsonElement(sample.response) as JsonObject,
        )
        assertTrue(result is ScoreResult.Graded, "${sample.name}：应为已判分，实际 $result")
        return result
    }

    @Test
    fun 后端spec样例逐条一致() {
        samples.forEach { sample ->
            val graded = grade(sample)
            val ratio = if (graded.max > 0.0) graded.score / graded.max else 0.0
            assertEquals(
                sample.score.toDouble(),
                ratio * sample.maxScore,
                1e-9,
                "${sample.name}：分数",
            )
            val outcome = when {
                ratio >= 1.0 -> "correct"
                ratio > 0.0 -> "partial"
                else -> "incorrect"
            }
            assertEquals(sample.outcome, outcome, "${sample.name}：outcome")
        }
    }

    @Test
    fun 对照样例数量() {
        assertEquals(29, samples.size)
    }

    @Test
    fun perBlank的逐空结果给界面标记() {
        val graded = grade(samples.first { it.name == "cloze 部分对" })
        assertEquals(Json.parseToJsonElement("""[true,false]"""), graded.detail?.get("results"))
        assertEquals(
            Json.parseToJsonElement("""[["好"],["MA"]]"""),
            graded.detail?.get("expected"),
        )
    }

    private val samples: List<Sample> = listOf(
        // ── match：后端 match.test.ts / match.ts 的 matchEvaluate ──
        Sample(
            name = "match 全对",
            rule = "set",
            spec = """{"answer":[["L1","R1"],["L2","R2"]],"mode":"matched"}""",
            response = """{"answer":[["L1","R1"],["L2","R2"]]}""",
            outcome = "correct",
            score = 2,
            maxScore = 2,
        ),
        Sample(
            name = "match 部分对（默认 proportional）",
            rule = "set",
            spec = """{"answer":[["L1","R1"],["L2","R2"]],"mode":"matched"}""",
            response = """{"answer":[["L1","R1"]]}""",
            outcome = "partial",
            score = 1,
            maxScore = 2,
        ),
        Sample(
            name = "match partialCredit=none 部分对",
            rule = "set",
            spec = """{"answer":[["L1","R1"],["L2","R2"]],"mode":"all_or_nothing"}""",
            response = """{"answer":[["L1","R1"]]}""",
            outcome = "incorrect",
            score = 0,
            maxScore = 2,
        ),
        Sample(
            name = "match partialCredit=none 全对",
            rule = "set",
            spec = """{"answer":[["L1","R1"],["L2","R2"]],"mode":"all_or_nothing"}""",
            response = """{"answer":[["L1","R1"],["L2","R2"]]}""",
            outcome = "correct",
            score = 2,
            maxScore = 2,
        ),
        Sample(
            name = "match 全错",
            rule = "set",
            spec = """{"answer":[["L1","R1"],["L2","R2"]],"mode":"matched"}""",
            response = """{"answer":[["L1","R2"],["L2","R1"]]}""",
            outcome = "incorrect",
            score = 0,
            maxScore = 2,
        ),
        Sample(
            name = "match 空作答",
            rule = "set",
            spec = """{"answer":[["L1","R1"],["L2","R2"]],"mode":"matched"}""",
            response = """{"answer":[]}""",
            outcome = "incorrect",
            score = 0,
            maxScore = 2,
        ),
        Sample(
            name = "match 错配不额外扣分（命中 1/3）",
            rule = "set",
            spec = """{"answer":[["L1","R1"],["L2","R2"],["L3","R3"]],"mode":"matched"}""",
            response = """{"answer":[["L1","R1"],["L2","R3"],["L3","R2"]]}""",
            outcome = "partial",
            score = 1,
            maxScore = 3,
        ),
        // ── order：后端 order.test.ts / order.ts 的 orderEvaluate ──
        Sample(
            name = "order 位置全对",
            rule = "order",
            spec = """{"answers":[["T1","T2"]],"partialCredit":"position"}""",
            response = """{"order":["T1","T2"]}""",
            outcome = "correct",
            score = 2,
            maxScore = 2,
        ),
        Sample(
            name = "order 位置部分对",
            rule = "order",
            spec = """{"answers":[["T1","T2"]],"partialCredit":"position"}""",
            response = """{"order":["T1"]}""",
            outcome = "partial",
            score = 1,
            maxScore = 2,
        ),
        Sample(
            name = "order 顺序错",
            rule = "order",
            spec = """{"answers":[["T1","T2"]],"partialCredit":"position"}""",
            response = """{"order":["T2","T1"]}""",
            outcome = "incorrect",
            score = 0,
            maxScore = 2,
        ),
        Sample(
            name = "order partialCredit=none 部分对",
            rule = "order",
            spec = """{"answers":[["T1","T2"]],"partialCredit":"none"}""",
            response = """{"order":["T1"]}""",
            outcome = "incorrect",
            score = 0,
            maxScore = 2,
        ),
        Sample(
            name = "order partialCredit=none 全对",
            rule = "order",
            spec = """{"answers":[["T1","T2"]],"partialCredit":"none"}""",
            response = """{"order":["T1","T2"]}""",
            outcome = "correct",
            score = 2,
            maxScore = 2,
        ),
        Sample(
            name = "order 空作答",
            rule = "order",
            spec = """{"answers":[["T1","T2"]],"partialCredit":"position"}""",
            response = """{}""",
            outcome = "incorrect",
            score = 0,
            maxScore = 2,
        ),
        Sample(
            name = "order 重复词块（后端非法作答）",
            rule = "order",
            spec = """{"answers":[["T1","T2"]],"partialCredit":"position"}""",
            response = """{"order":["T1","T1"]}""",
            outcome = "incorrect",
            score = 0,
            maxScore = 2,
        ),
        Sample(
            name = "order 超过槽位（后端非法作答）",
            rule = "order",
            spec = """{"answers":[["T1","T2"]],"partialCredit":"position"}""",
            response = """{"order":["T1","T2","T3"]}""",
            outcome = "incorrect",
            score = 0,
            maxScore = 2,
        ),
        // ── cloze：后端 cloze.test.ts / cloze.ts 的 clozeEvaluate ──
        Sample(
            name = "cloze 归一化全对",
            rule = "per_blank",
            spec = """{"answers":[["好"],["MA"]],"normalization":["trim","trim-lower"]}""",
            response = """{"blanks":[" 好 ","MA "]}""",
            outcome = "correct",
            score = 2,
            maxScore = 2,
        ),
        Sample(
            name = "cloze 部分对",
            rule = "per_blank",
            spec = """{"answers":[["好"],["MA"]],"normalization":["trim","trim-lower"]}""",
            response = """{"blanks":["好","呀"]}""",
            outcome = "partial",
            score = 1,
            maxScore = 2,
        ),
        Sample(
            name = "cloze 空作答",
            rule = "per_blank",
            spec = """{"answers":[["好"],["MA"]],"normalization":["trim","trim-lower"]}""",
            response = """{"blanks":[]}""",
            outcome = "incorrect",
            score = 0,
            maxScore = 2,
        ),
        Sample(
            name = "cloze 下拉空全对",
            rule = "per_blank",
            spec = """{"answers":[["opt_c1"]],"normalization":["trim"]}""",
            response = """{"blanks":["opt_c1"]}""",
            outcome = "correct",
            score = 1,
            maxScore = 1,
        ),
        Sample(
            name = "cloze 下拉空错",
            rule = "per_blank",
            spec = """{"answers":[["opt_c1"]],"normalization":["trim"]}""",
            response = """{"blanks":["opt_c2"]}""",
            outcome = "incorrect",
            score = 0,
            maxScore = 1,
        ),
        // ── input：后端 input.test.ts / input.ts 的 inputEvaluate ──
        Sample(
            name = "input 文本归一化（trim-lower）",
            rule = "per_blank",
            spec = """{"answers":[["hello","你好"]],"normalization":["trim-lower"]}""",
            response = """{"blanks":["  HELLO "]}""",
            outcome = "correct",
            score = 1,
            maxScore = 1,
        ),
        Sample(
            name = "input 可接受答案之一（中文）",
            rule = "per_blank",
            spec = """{"answers":[["hello","你好"]],"normalization":["trim-lower"]}""",
            response = """{"blanks":["你好"]}""",
            outcome = "correct",
            score = 1,
            maxScore = 1,
        ),
        Sample(
            name = "input 错误文本",
            rule = "per_blank",
            spec = """{"answers":[["hello","你好"]],"normalization":["trim-lower"]}""",
            response = """{"blanks":["nope"]}""",
            outcome = "incorrect",
            score = 0,
            maxScore = 1,
        ),
        Sample(
            name = "input number 模式数值等价（01 == 1）",
            rule = "per_blank",
            spec = """{"answers":[["1"]],"normalization":["trim"],"numeric":true}""",
            response = """{"blanks":["01"]}""",
            outcome = "correct",
            score = 1,
            maxScore = 1,
        ),
        Sample(
            name = "input number 模式不接受汉字数字",
            rule = "per_blank",
            spec = """{"answers":[["1"]],"normalization":["trim"],"numeric":true}""",
            response = """{"blanks":["二"]}""",
            outcome = "incorrect",
            score = 0,
            maxScore = 1,
        ),
        Sample(
            name = "input 空作答",
            rule = "per_blank",
            spec = """{"answers":[["hello","你好"]],"normalization":["trim-lower"]}""",
            response = """{"blanks":[""]}""",
            outcome = "incorrect",
            score = 0,
            maxScore = 1,
        ),
        // ── 归一化额外样例：common.ts 的 stripPunct / collapse-space ──
        Sample(
            name = "cloze 忽略标点（trim-lower-stripPunct）",
            rule = "per_blank",
            spec = """{"answers":[["你好！"]],"normalization":["trim-lower-stripPunct"]}""",
            response = """{"blanks":["你好"]}""",
            outcome = "correct",
            score = 1,
            maxScore = 1,
        ),
        Sample(
            name = "cloze 压缩空格（collapse-space）",
            rule = "per_blank",
            spec = """{"answers":[["ni hao"]],"normalization":["collapse-space"]}""",
            response = """{"blanks":[" ni   hao "]}""",
            outcome = "correct",
            score = 1,
            maxScore = 1,
        ),
        Sample(
            name = "per_blank 支持 acceptedAnswers 别名",
            rule = "per_blank",
            spec = """{"acceptedAnswers":[["bei","bei4"]]}""",
            response = """{"blanks":["bei4"]}""",
            outcome = "correct",
            score = 1,
            maxScore = 1,
        ),
    )
}
