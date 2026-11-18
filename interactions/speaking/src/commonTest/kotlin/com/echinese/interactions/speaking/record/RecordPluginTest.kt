package com.echinese.interactions.speaking.record

import com.echinese.core.designsystem.i18n.problems
import com.echinese.core.model.score.ScoreResult
import com.echinese.engine.step.api.PayloadException
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** I-09 跟读：payload / 作答编解码、评分 detail 宽松解析、分数等级文案。 */
class RecordPluginTest {
    private fun payloadJson() = buildJsonObject {
        put(
            "sentence",
            buildJsonArray {
                listOf("请" to "qǐng", "给" to "gěi", "我" to "wǒ", "一" to "yì", "杯" to "bēi", "茶" to "chá")
                    .forEach { (char, pinyin) ->
                        add(buildJsonObject { put("c", char); put("pinyin", pinyin) })
                    }
                add(buildJsonObject { put("c", "。") })
            },
        )
        put(
            "translation",
            buildJsonObject {
                put("id", "Tolong beri saya secangkir teh.")
                put("en", "Please give me a cup of tea.")
                put("zh", "请给我一杯茶。")
            },
        )
        put("audio", buildJsonObject { put("url", "media/audio/s-speak-1.m4a") })
    }

    private fun detail(
        percent: Int = 85,
        chars: JsonArray? = null,
        issues: JsonArray? = null,
    ) = buildJsonObject {
        put("percent", percent)
        if (chars != null) put("chars", chars)
        if (issues != null) put("issues", issues)
    }

    @Test
    fun 示例payload可以解码出逐字句子译文和示范音频() {
        val payload = RecordPlugin.decode(payloadJson())
        assertEquals(7, payload.sentence.size)
        assertEquals("请", payload.sentence[0].text)
        assertEquals("qǐng", payload.sentence[0].pinyin)
        assertEquals(true, payload.sentence[6].isPunctuation)
        assertEquals("Tolong beri saya secangkir teh.", payload.translation?.get("id"))
        assertEquals("media/audio/s-speak-1.m4a", payload.audio?.url)
    }

    @Test
    fun 空句子按坏数据拒绝由引擎降级() {
        assertFailsWith<PayloadException> { RecordPlugin.decode(JsonObject(emptyMap())) }
        assertFailsWith<PayloadException> {
            RecordPlugin.decode(
                buildJsonObject {
                    put("sentence", buildJsonArray { add(buildJsonObject { put("pinyin", "qǐng") }) })
                },
            )
        }
    }

    @Test
    fun 作答编码为audioRef和durationMs并可以解码往返() {
        val response = RecordResponse("file:///recordings/answer.m4a", 2400)
        val encoded = RecordPlugin.encodeResponse(response)
        assertEquals("""{"audioRef":"file:///recordings/answer.m4a","durationMs":2400}""", encoded.toString())
        assertEquals(response, RecordPlugin.decodeResponse(encoded))
    }

    @Test
    fun 解码缺失或坏字段按未录音处理不崩溃() {
        assertEquals(RecordResponse("", 0), RecordPlugin.decodeResponse(JsonObject(emptyMap())))
        assertEquals(
            RecordResponse("", 0),
            RecordPlugin.decodeResponse(
                buildJsonObject {
                    put("audioRef", "")
                    put("durationMs", "not-a-number")
                },
            ),
        )
        assertEquals(
            RecordResponse("a.m4a", 0),
            RecordPlugin.decodeResponse(
                buildJsonObject {
                    put("audioRef", "a.m4a")
                    put("durationMs", -50L)
                },
            ),
        )
        assertEquals(
            RecordResponse("a.m4a", 1200),
            RecordPlugin.decodeResponse(
                buildJsonObject {
                    put("audioRef", "a.m4a")
                    put("durationMs", "1200")
                },
            ),
        )
    }

    @Test
    fun 评分detail解析出百分比逐字结果和问题类型() {
        val graded = ScoreResult.Graded(
            score = 0.85,
            detail = detail(
                percent = 85,
                chars = buildJsonArray {
                    add(buildJsonObject { put("index", 0); put("char", "请"); put("ok", true) })
                    add(buildJsonObject { put("index", 3); put("char", "一"); put("ok", false) })
                },
                issues = buildJsonArray {
                    add(buildJsonObject { put("index", 3); put("char", "一"); put("kind", "tone") })
                    add(buildJsonObject { put("index", 5); put("char", "茶"); put("kind", "final") })
                },
            ),
        )
        val score = RecordScore.from(graded)
        assertEquals(85, score.percent)
        assertEquals(RecordGrade.Good, score.grade)
        assertEquals(2, score.chars.size)
        assertEquals(2, score.issues.size)
        assertEquals(RecordIssueKind.Tone, score.issues[0].kind)
        assertEquals(RecordIssueKind.Final, score.issues[1].kind)
        assertTrue(score.problemAt(3, "一"))
        assertTrue(score.problemAt(5, "茶"))
        assertFalse(score.problemAt(0, "请"))
        assertEquals(RecordIssueKind.Tone, score.issueAt(3, "一")?.kind)
    }

    @Test
    fun 评分detail缺字段或类型不对时不崩溃() {
        val empty = RecordScore.from(ScoreResult.Graded(score = 0.82))
        assertEquals(82, empty.percent)
        assertTrue(empty.chars.isEmpty())
        assertTrue(empty.issues.isEmpty())

        val malformed = RecordScore.from(
            ScoreResult.Graded(
                score = 0.0,
                detail = buildJsonObject {
                    put("percent", "not-a-number")
                    put("chars", JsonArray(listOf(JsonObject(emptyMap()), kotlinx.serialization.json.JsonPrimitive("x"))))
                    put(
                        "issues",
                        buildJsonArray {
                            add(buildJsonObject { put("char", "茶") })
                            add(buildJsonObject { put("index", 2); put("char", "我"); put("kind", "mystery") })
                            add(kotlinx.serialization.json.JsonPrimitive("bad"))
                        },
                    )
                },
            ),
        )
        assertEquals(0, malformed.percent)
        assertTrue(malformed.chars.isEmpty())
        assertEquals(2, malformed.issues.size)
        assertEquals(RecordIssueKind.Unknown, malformed.issues[0].kind)
        assertTrue(malformed.problemAt(2, "我"))
        assertTrue(malformed.problemAt(5, "茶"))
    }

    @Test
    fun 分数等级按90和75分档() {
        assertEquals(RecordGrade.Excellent, RecordGrade.of(100))
        assertEquals(RecordGrade.Excellent, RecordGrade.of(90))
        assertEquals(RecordGrade.Good, RecordGrade.of(89))
        assertEquals(RecordGrade.Good, RecordGrade.of(75))
        assertEquals(RecordGrade.Practice, RecordGrade.of(74))
        assertEquals(RecordGrade.Practice, RecordGrade.of(0))
    }

    @Test
    fun 文案表三种语言键完整() {
        assertTrue(RecordStrings.problems().isEmpty(), RecordStrings.problems().joinToString())
    }
}
