package com.echinese.engine.scoring.rules

import com.echinese.core.model.play.ScoringSpec
import com.echinese.core.model.score.ScoreResult
import com.echinese.engine.scoring.api.ScoringEngine
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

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

    @Test
    fun `REQ-013 四种独立中文归一化策略及组合配置`() {
        assertEquals("ni hao 3", normalizeChinese("ｎｉ\u3000ｈａｏ\u3000３", ChineseNormalization.FullwidthFold))
        assertEquals("你好,世界!?(测试)\"对\"'好'", normalizeChinese("你好，世界！？（测试）“对”‘好’", ChineseNormalization.ZhPunctFold))
        assertEquals("ni hao nv lv", normalizeChinese("nǐ hǎo nǚ lu:", ChineseNormalization.PinyinToneless))
        assertEquals("ni hao lv lv nv 2024", normalizeChinese("ni3 hao3 lv4 lu:4 nu:3 2024", ChineseNormalization.PinyinNumeric))

        // 幂等性校验
        ChineseNormalization.entries.forEach { strategy ->
            val once = normalizeChinese("ｎǐ３\u3000ｈǎｏ３，lǜ4！", strategy)
            assertEquals(once, normalizeChinese(once, strategy), strategy.id)
        }

        // 显式组合策略配置（不自动叠加未配置策略）
        val explicit = engine.score(
            ScoringSpec("exact", Json.parseToJsonElement("""{"answer":"nǚ","normalization":"pinyin_toneless+pinyin_numeric"}""") as JsonObject),
            Json.parseToJsonElement("""{"answer":"nu:3"}""") as JsonObject,
        ) as ScoreResult.Graded
        assertEquals(1.0, explicit.score)
    }

    @Test
    fun `REQ-013 纯拼音答案在per_blank_cloze_exact下自动支持无调与数字标调及全角标点`() {
        val niHaoVariants = listOf("ni hao", "ni3 hao3", "nǐ hǎo", "Ni3 Hao3", "ｎｉ３\u3000ｈａｏ３")
        for (input in niHaoVariants) {
            val perBlank = engine.score(
                ScoringSpec("per_blank", Json.parseToJsonElement("""{"answers":[["nǐ hǎo"]],"normalization":["trim"]}""") as JsonObject),
                Json.parseToJsonElement("""{"blanks":["$input"]}""") as JsonObject,
            ) as ScoreResult.Graded
            assertEquals(1.0, perBlank.score, "per_blank 应判对：$input")

            val cloze = engine.score(
                ScoringSpec("cloze", Json.parseToJsonElement("""{"answers":{"B1":["ni hao"]},"normalization":{"B1":"trim"}}""") as JsonObject),
                Json.parseToJsonElement("""{"blanks":{"B1":"$input"}}""") as JsonObject,
            ) as ScoreResult.Graded
            assertEquals(1.0, cloze.score, "cloze 应判对：$input")

            val exact = engine.score(
                ScoringSpec("exact", Json.parseToJsonElement("""{"answer":"ni3 hao3","normalization":"trim"}""") as JsonObject),
                Json.parseToJsonElement("""{"answer":"$input"}""") as JsonObject,
            ) as ScoreResult.Graded
            assertEquals(1.0, exact.score, "exact 应判对：$input")
        }

        // ü / v / u: 统一
        val nvVariants = listOf("nv3", "nǚ", "nu:3", "nu：3", "nv", "nü")
        for (input in nvVariants) {
            val graded = engine.score(
                ScoringSpec("per_blank", Json.parseToJsonElement("""{"answers":[["nǚ"]],"normalization":["trim"]}""") as JsonObject),
                Json.parseToJsonElement("""{"blanks":["$input"]}""") as JsonObject,
            ) as ScoreResult.Graded
            assertEquals(1.0, graded.score, "ü/v/u: 变体应判对：$input")
        }
        // nu3 不等于 nǚ（u 与 ü/v 严格区分）
        val nuWrong = engine.score(
            ScoringSpec("per_blank", Json.parseToJsonElement("""{"answers":[["nǚ"]],"normalization":["trim"]}""") as JsonObject),
            Json.parseToJsonElement("""{"blanks":["nu3"]}""") as JsonObject,
        ) as ScoreResult.Graded
        assertEquals(0.0, nuWrong.score)

        // 全角空格与中英文标点折叠
        val punct = engine.score(
            ScoringSpec("per_blank", Json.parseToJsonElement("""{"answers":[["你好,世界!"]],"normalization":["trim"]}""") as JsonObject),
            Json.parseToJsonElement("""{"blanks":["你好，世界！"]}""") as JsonObject,
        ) as ScoreResult.Graded
        assertEquals(1.0, punct.score)
    }

    @Test
    fun `REQ-013 汉字答案绝不触发拼音去调且英文原有精确判分不受影响`() {
        assertFalse(isPurePinyin("你好"))
        assertFalse(isPurePinyin("你好1"))
        assertFalse(isPurePinyin("Hello"))
        assertFalse(isPurePinyin("opt_c1"))
        assertFalse(isPurePinyin("A"))
        assertTrue(isPurePinyin("nǐ hǎo"))
        assertTrue(isPurePinyin("ni3 hao3"))
        assertTrue(isPurePinyin("nv3"))
        assertTrue(isPurePinyin("nu:3"))

        // 汉字错字必判错
        val hanziTypo = engine.score(
            ScoringSpec("per_blank", Json.parseToJsonElement("""{"answers":[["你好"]],"normalization":["trim"]}""") as JsonObject),
            Json.parseToJsonElement("""{"blanks":["你号"]}""") as JsonObject,
        ) as ScoreResult.Graded
        assertEquals(0.0, hanziTypo.score)

        // 汉字后跟数字绝不剥数字误判
        val hanziDigit = engine.score(
            ScoringSpec("per_blank", Json.parseToJsonElement("""{"answers":[["你好1"]],"normalization":["trim"]}""") as JsonObject),
            Json.parseToJsonElement("""{"blanks":["你好"]}""") as JsonObject,
        ) as ScoreResult.Graded
        assertEquals(0.0, hanziDigit.score)

        // 英文精确大小写（trim 不降小写）与词尾数字不受拼音策略影响
        val enCase = engine.score(
            ScoringSpec("exact", Json.parseToJsonElement("""{"answer":"Hello","normalization":"trim"}""") as JsonObject),
            Json.parseToJsonElement("""{"answer":"hello"}""") as JsonObject,
        ) as ScoreResult.Graded
        assertEquals(0.0, enCase.score)

        val enDigit = engine.score(
            ScoringSpec("exact", Json.parseToJsonElement("""{"answer":"Hello","normalization":"trim-lower"}""") as JsonObject),
            Json.parseToJsonElement("""{"answer":"hello3"}""") as JsonObject,
        ) as ScoreResult.Graded
        assertEquals(0.0, enDigit.score)
    }
}
