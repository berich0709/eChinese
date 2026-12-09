package com.echinese.engine.scoring.rules

import com.echinese.core.model.play.ScoringSpec
import com.echinese.core.model.score.ScoreResult
import com.echinese.engine.scoring.api.ScoringEngine
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

/**
 * 文本归一化逐条对照后端 `packages/edu/specs/src/common.ts` 的 normalizeTextValue
 * （docs/sop/24 第 3.3 节）：trim / trim-lower / trim-lower-stripPunct / collapse-space。
 */
class TextNormalizationTest {
    private val engine = ScoringEngine(builtInRules())

    @Test
    fun 四种策略() {
        assertEquals("bei", normalizeText("  bei  ", TextNormalization.Trim))
        assertEquals("bei4", normalizeText(" bei4 ", TextNormalization.Trim))
        assertEquals("ma", normalizeText(" MA ", TextNormalization.TrimLower))
        assertEquals("你好", normalizeText(" 你好！", TextNormalization.TrimLowerStripPunct))
        assertEquals("ni hao", normalizeText("  ni   hao  ", TextNormalization.CollapseSpace))
    }

    @Test
    fun 去标点保留字母数字和空白() {
        assertEquals("hello world", normalizeText("Hello, world!", TextNormalization.TrimLowerStripPunct))
        // 符号删除后两侧空白保留（后端只删 P / S）。
        assertEquals("a  b", normalizeText("a + b", TextNormalization.TrimLowerStripPunct))
        assertEquals("你好吗", normalizeText("你好，吗？", TextNormalization.TrimLowerStripPunct))
        // 空白保留（后端只删 P / S，不删空白）。
        assertEquals("你 好", normalizeText(" 你 好 ", TextNormalization.TrimLowerStripPunct))
    }

    @Test
    fun 压缩空格处理换行与制表符() {
        assertEquals("ni hao ma", normalizeText(" ni \n\t hao   ma ", TextNormalization.CollapseSpace))
        assertEquals("a b", normalizeText("a\u00A0b", TextNormalization.CollapseSpace))
    }

    @Test
    fun 不认识的策略返回null() {
        assertNull(TextNormalization.of(null))
        assertNull(TextNormalization.of(""))
        assertNull(TextNormalization.of("lower"))
        assertEquals(TextNormalization.TrimLower, TextNormalization.of(" trim-lower "))
    }

    @Test
    fun 归一化是幂等的() {
        TextNormalization.entries.forEach { strategy ->
            val once = normalizeText("  Ni  Hao!  ", strategy)
            assertEquals(once, normalizeText(once, strategy), strategy.id)
        }
    }

    @Test
    fun exact规则可用normalization比较字符串答案() {
        val result = engine.score(
            ScoringSpec("exact", Json.parseToJsonElement("""{"answer":"Hello","normalization":"trim-lower"}""") as JsonObject),
            Json.parseToJsonElement("""{"answer":"  HELLO "}""") as JsonObject,
        ) as ScoreResult.Graded
        assertEquals(1.0, result.score)
        assertEquals(Json.parseToJsonElement("\"Hello\""), result.detail?.get("expected"))
    }

    @Test
    fun exact规则布尔答案不受normalization影响() {
        val result = engine.score(
            ScoringSpec("exact", Json.parseToJsonElement("""{"answer":true,"normalization":"trim"}""") as JsonObject),
            Json.parseToJsonElement("""{"answer":"true"}""") as JsonObject,
        ) as ScoreResult.Graded
        assertEquals(0.0, result.score)
    }
}
