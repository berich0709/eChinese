package com.echinese.engine.scoring

import com.echinese.core.model.content.ScoringSpec
import com.echinese.core.model.score.ScoreResult
import com.echinese.engine.scoring.api.ScoringEngine
import com.echinese.engine.scoring.rules.builtInRules
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlin.test.Test
import kotlin.test.assertEquals

class ExactRuleTest {
    private val engine = ScoringEngine(builtInRules())
    private fun spec(answer: JsonPrimitive) = ScoringSpec("exact", JsonObject(mapOf("answer" to answer)))
    private fun resp(answer: JsonPrimitive) = JsonObject(mapOf("answer" to answer))

    @Test fun 选对得满分() = assertEquals(1.0, (engine.score(spec(JsonPrimitive("b")), resp(JsonPrimitive("b"))) as ScoreResult.Graded).score)
    @Test fun 结果带标准答案() = assertEquals(JsonPrimitive("b"), (engine.score(spec(JsonPrimitive("b")), resp(JsonPrimitive("a"))) as ScoreResult.Graded).detail?.get("expected"))
    @Test fun 选错得零分() = assertEquals(0.0, (engine.score(spec(JsonPrimitive("b")), resp(JsonPrimitive("a"))) as ScoreResult.Graded).score)
    @Test fun 布尔答案() = assertEquals(1.0, (engine.score(spec(JsonPrimitive(true)), resp(JsonPrimitive(true))) as ScoreResult.Graded).score)
    @Test fun 没作答得零分() = assertEquals(0.0, (engine.score(spec(JsonPrimitive("b")), JsonObject(emptyMap())) as ScoreResult.Graded).score)
    @Test fun 展示类步骤不判分() = assertEquals(ScoreResult.Ungraded, engine.score(null, resp(JsonPrimitive("b"))))
    @Test fun 未注册的规则不判分() = assertEquals(ScoreResult.Ungraded, engine.score(ScoringSpec("future_rule"), resp(JsonPrimitive("b"))))
}
