package com.echinese.interactions.objective.stroketrace

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.runDesktopComposeUiTest
import androidx.compose.ui.unit.dp
import com.echinese.core.designsystem.i18n.Strings
import com.echinese.core.designsystem.motion.MotionLevel
import com.echinese.core.designsystem.preview.PHONE_HEIGHT_PX
import com.echinese.core.designsystem.preview.PHONE_WIDTH_PX
import com.echinese.core.designsystem.preview.PhoneFrame
import com.echinese.core.designsystem.theme.ETheme
import com.echinese.core.designsystem.tokens.LocalTokens
import com.echinese.core.model.LangCode
import com.echinese.core.model.Langs
import com.echinese.core.model.algo.StrokeMatch.Point
import com.echinese.core.model.score.ScoreResult
import com.echinese.core.platform.fake.FakeAudioPlayer
import com.echinese.core.platform.fake.FakeRecorder
import com.echinese.engine.step.api.StepHost
import com.echinese.engine.step.api.StepMode
import com.echinese.engine.step.api.StepPhase
import com.echinese.engine.step.api.StepUiState
import io.github.takahirom.roborazzi.captureRoboImage
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * I-08 截图与描红交互测试：trace_empty（空白田字格）、trace_one_stroke（描完横）、
 * trace_done（三笔都完成并检查通过）。只渲染插件本身，题干和底部按钮由引擎负责。
 */
@OptIn(ExperimentalTestApi::class)
class StrokeTraceShotTest {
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

    /** 与 core/model/src/commonTest/resources/steps/stroke_trace.json 同构。 */
    private val payload = StrokeTracePlugin.decode(
        buildJsonObject {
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
                buildJsonArray {
                    add(stroke("横", "M20 40H80", listOf(20f to 40f, 50f to 40f, 80f to 40f)))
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
        },
    )

    private val oneStroke = StrokeTraceResponse(listOf(StrokeTraceTrack(payload.strokes[0].median)))
    private val allStrokes = StrokeTraceResponse(payload.strokes.map { StrokeTraceTrack(it.median) })

    private class PreviewHost(
        private val respond: (Any?) -> Unit = {},
        private val submit: () -> Unit = {},
    ) : StepHost {
        override val mode = StepMode.Learn
        override val explainLang: LangCode = Langs.ID
        override val motion = MotionLevel.Off
        override val audio = FakeAudioPlayer()
        override val recorder = FakeRecorder()

        override fun onResponse(response: Any?) = respond(response)
        override fun requestSubmit() = submit()
    }

    @Composable
    private fun Preview(
        response: StrokeTraceResponse?,
        phase: StepPhase = StepPhase.Answering,
        result: ScoreResult? = null,
    ) {
        val t = LocalTokens.current
        Box(Modifier.fillMaxSize().background(t.colors.bg)) {
            Column(Modifier.fillMaxWidth().padding(horizontal = t.spacing.page, vertical = 24.dp)) {
                StrokeTracePlugin.Content(payload, StepUiState(response, phase, result), remember { PreviewHost() })
            }
        }
    }

    private fun capture(
        name: String,
        response: StrokeTraceResponse?,
        phase: StepPhase = StepPhase.Answering,
        result: ScoreResult? = null,
    ) {
        // 把 Skiko 的缓存放到模块 build/ 下，避免写用户目录。
        System.setProperty("skiko.data.path", "build/skiko")
        runDesktopComposeUiTest(width = PHONE_WIDTH_PX, height = PHONE_HEIGHT_PX) {
            setContent {
                PhoneFrame {
                    ETheme(strings = Strings("id", listOf(StrokeTraceStrings))) {
                        Preview(response, phase, result)
                    }
                }
            }
            onRoot().captureRoboImage("build/outputs/roborazzi/$name.png")
        }
    }

    @Test
    fun empty() = capture("trace_empty", null)

    @Test
    fun oneStroke() = capture("trace_one_stroke", oneStroke)

    @Test
    fun done() = capture("trace_done", allStrokes, StepPhase.Checked, ScoreResult.Graded(1.0))

    @Test
    fun 按顺序描写三笔后提交完整作答() {
        val responses = mutableListOf<Any?>()
        var submitted = false
        val response = mutableStateOf<StrokeTraceResponse?>(null)
        System.setProperty("skiko.data.path", "build/skiko")
        runDesktopComposeUiTest(width = PHONE_WIDTH_PX, height = PHONE_HEIGHT_PX) {
            setContent {
                PhoneFrame {
                    ETheme(strings = Strings("id", listOf(StrokeTraceStrings))) {
                        val host = remember {
                            PreviewHost(
                                respond = { raw ->
                                    responses += raw
                                    response.value = raw as? StrokeTraceResponse
                                },
                                submit = { submitted = true },
                            )
                        }
                        Box(Modifier.fillMaxSize().background(LocalTokens.current.colors.bg)) {
                            Column(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 24.dp)) {
                                StrokeTracePlugin.Content(
                                    payload,
                                    StepUiState(response.value, StepPhase.Answering),
                                    host,
                                )
                            }
                        }
                    }
                }
            }

            fun draw(stroke: TraceStroke) {
                onNodeWithTag(TraceCanvasTag).performTouchInput {
                    fun at(point: Point) = Offset(point.x / 100f * width, point.y / 100f * height)
                    down(at(stroke.median.first()))
                    stroke.median.drop(1).forEach { moveTo(at(it)) }
                    up()
                }
            }

            draw(payload.strokes[0])
            // 只描一笔：插件不应上报可提交的作答（引擎据此禁用「检查」）。
            assertNull(response.value)
            assertEquals(1, responses.size)
            assertNull(responses.last())

            draw(payload.strokes[1])
            draw(payload.strokes[2])
            assertEquals(3, response.value?.strokes?.size)
            assertTrue(submitted)
        }
    }

    @Test
    fun 乱序描写不推进进度() {
        val responses = mutableListOf<Any?>()
        val response = mutableStateOf<StrokeTraceResponse?>(null)
        System.setProperty("skiko.data.path", "build/skiko")
        runDesktopComposeUiTest(width = PHONE_WIDTH_PX, height = PHONE_HEIGHT_PX) {
            setContent {
                PhoneFrame {
                    ETheme(strings = Strings("id", listOf(StrokeTraceStrings))) {
                        val host = remember {
                            PreviewHost(respond = { raw ->
                                responses += raw
                                response.value = raw as? StrokeTraceResponse
                            })
                        }
                        Box(Modifier.fillMaxSize().background(LocalTokens.current.colors.bg)) {
                            Column(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 24.dp)) {
                                StrokeTracePlugin.Content(
                                    payload,
                                    StepUiState(response.value, StepPhase.Answering),
                                    host,
                                )
                            }
                        }
                    }
                }
            }

            onNodeWithTag(TraceCanvasTag).performTouchInput {
                val stroke = payload.strokes[1]
                fun at(point: Point) = Offset(point.x / 100f * width, point.y / 100f * height)
                down(at(stroke.median.first()))
                stroke.median.drop(1).forEach { moveTo(at(it)) }
                up()
            }

            assertNull(response.value)
            assertTrue(responses.isEmpty())
        }
    }
}
