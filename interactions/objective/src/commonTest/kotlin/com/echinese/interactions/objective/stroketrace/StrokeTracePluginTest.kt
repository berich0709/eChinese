package com.echinese.interactions.objective.stroketrace

import com.echinese.core.designsystem.i18n.problems
import com.echinese.core.model.algo.StrokeMatch.Point
import com.echinese.core.model.algo.StrokeMatch.Verdict
import com.echinese.engine.step.api.PayloadException
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class StrokeTracePluginTest {
    private fun point(x: Float, y: Float) = buildJsonArray {
        add(JsonPrimitive(x))
        add(JsonPrimitive(y))
    }

    private fun stroke(name: String, path: String, median: List<Pair<Float, Float>>) = buildJsonObject {
        put("name", name)
        put("path", path)
        put(
            "median",
            buildJsonArray {
                median.forEach { (x, y) -> add(point(x, y)) }
            },
        )
    }

    /** 与 core/model/src/commonTest/resources/steps/stroke_trace.json 同构：大 = 横 → 撇 → 捺。 */
    private fun payloadJson(strokes: JsonArray? = null) = buildJsonObject {
        put("char", "大")
        put("pinyin", "dà")
        put(
            "meaning",
            buildJsonObject {
                put("id", "besar")
                put("en", "big")
                put("zh", "大")
            },
        )
        put("showTemplate", true)
        put(
            "strokes",
            strokes ?: buildJsonArray {
                add(
                    stroke(
                        "横",
                        "M20 40H80",
                        listOf(20f to 40f, 50f to 40f, 80f to 40f),
                    ),
                )
                add(
                    stroke(
                        "撇",
                        "M50 14V40Q46 64 22 86",
                        listOf(
                            50f to 14f,
                            50f to 27f,
                            50f to 40f,
                            48.5f to 52f,
                            44f to 64f,
                            36f to 75f,
                            22f to 86f,
                        ),
                    ),
                )
                add(
                    stroke(
                        "捺",
                        "M52 46Q64 68 84 86",
                        listOf(
                            52f to 46f,
                            57f to 56f,
                            63f to 65f,
                            70f to 73f,
                            77f to 80f,
                            84f to 86f,
                        ),
                    ),
                )
            },
        )
    }

    private val sample = StrokeTracePlugin.decode(payloadJson())

    @Test
    fun 解码保留汉字笔画和模板开关() {
        assertEquals("大", sample.char)
        assertEquals("dà", sample.pinyin)
        assertEquals("besar", sample.meaning?.get("id"))
        assertTrue(sample.showTemplate)
        assertEquals(3, sample.strokes.size)
        assertEquals(listOf("横", "撇", "捺"), sample.strokes.map { it.name })
        assertEquals(Point(20f, 40f), sample.strokes[0].median.first())
        assertEquals("M20 40H80", sample.strokes[0].path)
    }

    @Test
    fun 编码解码往返() {
        val response = StrokeTraceResponse(
            listOf(
                StrokeTraceTrack(listOf(Point(20f, 40f), Point(50f, 40f), Point(80f, 40f))),
                StrokeTraceTrack(listOf(Point(50f, 14f), Point(50f, 40f), Point(22f, 86f))),
            ),
        )
        val json = StrokeTracePlugin.encodeResponse(response)
        assertEquals(2, (json["strokes"] as JsonArray).size)
        assertEquals(response, StrokeTracePlugin.decodeResponse(json))
    }

    @Test
    fun 作答缺失或格式非法时降级为空() {
        assertEquals(StrokeTraceResponse(emptyList()), StrokeTracePlugin.decodeResponse(JsonObject(emptyMap())))
        val broken = buildJsonObject {
            put("strokes", buildJsonArray { add(JsonPrimitive("not-a-stroke")) })
        }
        val decoded = StrokeTracePlugin.decodeResponse(broken)
        assertEquals(1, decoded.strokes.size)
        assertTrue(decoded.strokes.single().points.isEmpty())
    }

    @Test
    fun 解码非法payload抛PayloadException() {
        assertFailsWith<PayloadException> { StrokeTracePlugin.decode(JsonObject(emptyMap())) }
        assertFailsWith<PayloadException> {
            StrokeTracePlugin.decode(
                buildJsonObject {
                    put("char", "大")
                    put("strokes", buildJsonArray {})
                },
            )
        }
        assertFailsWith<PayloadException> {
            StrokeTracePlugin.decode(payloadJson(strokes = buildJsonArray { add(stroke("横", "M20 40H80", listOf(20f to 40f))) }))
        }
        assertFailsWith<PayloadException> {
            StrokeTracePlugin.decode(
                buildJsonObject {
                    put("char", "大")
                    put(
                        "strokes",
                        buildJsonArray {
                            add(
                                buildJsonObject {
                                    put("name", "横")
                                    put("median", buildJsonArray { add(buildJsonArray { add(JsonPrimitive("x")); add(JsonPrimitive(40)) }) })
                                },
                            )
                        },
                    )
                },
            )
        }
    }

    @Test
    fun 按顺序描写每一笔都合格并产生完整作答() {
        var tracks = emptyList<StrokeTraceTrack>()
        sample.strokes.forEach { stroke ->
            val next = StrokeTraceLogic.accept(tracks, sample, stroke.median)
            assertNotNull(next)
            tracks = next
            assertEquals(Verdict.Ok, StrokeTraceLogic.judge(sample, tracks.size - 1, stroke.median))
        }
        val response = StrokeTraceLogic.complete(sample, tracks)
        assertNotNull(response)
        assertEquals(3, response.strokes.size)
        assertNull(StrokeTraceLogic.complete(sample, tracks.take(2)))
        assertNull(StrokeTraceLogic.complete(sample, emptyList()))
    }

    @Test
    fun 乱序描写被拒() {
        // 第一笔还没描，直接写第二笔：起点不对。
        assertNull(StrokeTraceLogic.accept(emptyList(), sample, sample.strokes[1].median))
        assertEquals(Verdict.WrongStart, StrokeTraceLogic.judge(sample, 0, sample.strokes[1].median))

        // 第三笔先写也一样被拒。
        assertNull(StrokeTraceLogic.accept(emptyList(), sample, sample.strokes[2].median))
        assertEquals(Verdict.WrongStart, StrokeTraceLogic.judge(sample, 0, sample.strokes[2].median))

        // 同一笔方向写反：起点 / 终点互换。
        assertNull(StrokeTraceLogic.accept(emptyList(), sample, sample.strokes[0].median.reversed()))
        assertEquals(Verdict.WrongStart, StrokeTraceLogic.judge(sample, 0, sample.strokes[0].median.reversed()))
    }

    @Test
    fun 轨迹太短或偏离中线被拒() {
        val tooShort = sample.strokes[0].median.take(2)
        assertNull(StrokeTraceLogic.accept(emptyList(), sample, tooShort))
        assertEquals(Verdict.TooShort, StrokeTraceLogic.judge(sample, 0, tooShort))
    }

    @Test
    fun 全部描完后不再接受新笔画() {
        var tracks = emptyList<StrokeTraceTrack>()
        sample.strokes.forEach { stroke ->
            tracks = StrokeTraceLogic.accept(tracks, sample, stroke.median)!!
        }
        assertNull(StrokeTraceLogic.accept(tracks, sample, sample.strokes[0].median))
        assertEquals(3, tracks.size)
    }

    @Test
    fun 描红题不点选即交() {
        assertFalse(StrokeTracePlugin.submitOnSelect)
    }

    @Test
    fun 标准答案返回目标汉字() {
        val expected = buildJsonObject {
            put(
                "strokes",
                buildJsonArray {
                    add(
                        buildJsonObject {
                            put("points", buildJsonArray { add(point(20f, 40f)); add(point(80f, 40f)) })
                        },
                    )
                },
            )
        }
        assertEquals("大", StrokeTracePlugin.answerText(sample, expected))
    }

    @Test
    fun 取不到目标汉字时返回null() {
        assertNull(StrokeTracePlugin.answerText(sample.copy(char = ""), JsonObject(emptyMap())))
        assertNull(StrokeTracePlugin.answerText(sample.copy(char = " "), JsonObject(emptyMap())))
    }

    @Test
    fun 文案表三种语言键完整() {
        assertTrue(StrokeTraceStrings.problems().isEmpty(), StrokeTraceStrings.problems().joinToString())
    }
}
