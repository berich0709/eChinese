package com.echinese.interactions.objective.match

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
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
import com.echinese.core.model.score.ScoreResult
import com.echinese.core.platform.fake.FakeAudioPlayer
import com.echinese.core.platform.fake.FakeRecorder
import com.echinese.engine.step.api.StepHost
import com.echinese.engine.step.api.StepMode
import com.echinese.engine.step.api.StepPhase
import com.echinese.engine.step.api.StepUiState
import com.echinese.engine.step.kit.LocalOptionStyle
import com.echinese.engine.step.kit.OptionStyle
import com.github.takahirom.roborazzi.RoborazziOptions
import com.github.takahirom.roborazzi.RoborazziTaskType
import io.github.takahirom.roborazzi.captureRoboImage
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

/**
 * CC-1 截图与点按测试：match_rows_answering（学习态作答中，含示例行与复用角标）、
 * match_rows_checked（已检查：两行对、一行错）、match_rows_exam（考试态平面卡）。
 * 只渲染插件本身；题干、进度和底部按钮由引擎负责。
 */
@OptIn(ExperimentalTestApi::class)
class MatchRowsShotTest {
    private fun item(id: String, text: String) = buildJsonObject {
        put("id", id)
        put("text", text)
    }

    private fun row(id: String, text: String, correct: String, example: Boolean = false) = buildJsonObject {
        put("id", id)
        put("text", text)
        put("correctCandidateId", correct)
        if (example) put("example", true)
    }

    private val payload = MatchPlugin.decode(
        buildJsonObject {
            put("layout", "rows")
            put("candidates", buildJsonArray {
                add(item("c1", "nǐ"))
                add(item("c2", "hǎo"))
                add(item("c3", "wǒ"))
                add(item("c4", "tā"))
            })
            put("rows", buildJsonArray {
                add(row("r1", "你", correct = "c1"))
                add(row("r2", "好", correct = "c1"))
                add(row("r3", "我", correct = "c3"))
                add(row("r4", "他", correct = "c4", example = true))
            })
        },
    )

    /** 作答中：r1 / r2 都选 c1（复用角标 ·2），示例行 r4 预填 c4，r3 待选。 */
    private val partial = MatchResponse(rows = linkedMapOf("r1" to "c1", "r2" to "c1"))

    /** 已检查：r1 / r2 对，r3 选错候选。 */
    private val wrong = MatchResponse(rows = linkedMapOf("r1" to "c1", "r2" to "c1", "r3" to "c2"))

    private val checkedResult = ScoreResult.Graded(
        2.0,
        max = 3.0,
        detail = buildJsonObject {
            put("expected", buildJsonObject {
                put("rows", buildJsonObject {
                    put("r1", "c1")
                    put("r2", "c1")
                    put("r3", "c3")
                })
            })
        },
    )

    /** 显式 Record，保证只跑 `ci.sh test`（没有 -Proborazzi.test.record）时也留下截图。 */
    private val recordOptions = RoborazziOptions(taskType = RoborazziTaskType.Record)

    private class PreviewHost(
        private val stepMode: StepMode = StepMode.Learn,
        private val respond: (Any?) -> Unit = {},
    ) : StepHost {
        override val mode get() = stepMode
        override val explainLang: LangCode = Langs.ID
        override val motion = MotionLevel.Off
        override val audio = FakeAudioPlayer()
        override val recorder = FakeRecorder()

        override fun onResponse(response: Any?) = respond(response)
        override fun requestSubmit() = Unit
    }

    @Composable
    private fun Preview(
        response: MatchResponse?,
        phase: StepPhase = StepPhase.Answering,
        result: ScoreResult? = null,
        mode: StepMode = StepMode.Learn,
        onResponse: (Any?) -> Unit = {},
    ) {
        val t = LocalTokens.current
        val host = remember { PreviewHost(mode, onResponse) }
        Box(Modifier.fillMaxSize().background(t.colors.bg)) {
            Column(Modifier.fillMaxWidth().padding(horizontal = t.spacing.page, vertical = 64.dp)) {
                MatchPlugin.Content(payload, StepUiState(response, phase, result), host)
            }
        }
    }

    private fun capture(
        name: String,
        response: MatchResponse?,
        phase: StepPhase = StepPhase.Answering,
        result: ScoreResult? = null,
        mode: StepMode = StepMode.Learn,
        examStyle: Boolean = false,
        before: ComposeUiTest.() -> Unit = {},
    ) {
        System.setProperty("skiko.data.path", "build/skiko")
        runDesktopComposeUiTest(width = PHONE_WIDTH_PX, height = PHONE_HEIGHT_PX) {
            setContent {
                PhoneFrame {
                    ETheme(strings = Strings("id", listOf(MatchStrings)), motion = MotionLevel.Off) {
                        CompositionLocalProvider(
                            LocalOptionStyle provides if (examStyle) OptionStyle.Exam else OptionStyle.Game,
                        ) {
                            Preview(response, phase, result, mode)
                        }
                    }
                }
            }
            before()
            onRoot().captureRoboImage("build/outputs/roborazzi/$name.png", recordOptions)
        }
    }

    @Test
    fun answering() = capture("match_rows_answering", partial) {
        // 选中第三行（我），展示「点行再点候选填入」的选中态。
        onNodeWithText("我").performClick()
    }

    @Test
    fun checked() = capture("match_rows_checked", wrong, StepPhase.Checked, checkedResult)

    @Test
    fun exam() = capture(
        name = "match_rows_exam",
        response = partial,
        mode = StepMode.Exam,
        examStyle = true,
    ) {
        onNodeWithText("我").performClick()
    }

    @Test
    fun 示例行不可操作_点候选不会改变作答() {
        System.setProperty("skiko.data.path", "build/skiko")
        runDesktopComposeUiTest(width = PHONE_WIDTH_PX, height = PHONE_HEIGHT_PX) {
            val response = mutableStateOf<MatchResponse?>(null)
            setContent {
                PhoneFrame {
                    ETheme(strings = Strings("id", listOf(MatchStrings)), motion = MotionLevel.Off) {
                        Preview(response.value) { raw -> response.value = raw as? MatchResponse }
                    }
                }
            }
            // 示例行（他）点不动；没选中任何行时点候选也不产生作答。
            onNodeWithText("他").performClick()
            onNodeWithText("nǐ").performClick()
            assertNull(response.value)
        }
    }

    @Test
    fun 点行再点候选填入_候选可复用_点已配行解绑() {
        System.setProperty("skiko.data.path", "build/skiko")
        runDesktopComposeUiTest(width = PHONE_WIDTH_PX, height = PHONE_HEIGHT_PX) {
            val response = mutableStateOf<MatchResponse?>(null)
            setContent {
                PhoneFrame {
                    ETheme(strings = Strings("id", listOf(MatchStrings)), motion = MotionLevel.Off) {
                        Preview(response.value) { raw -> response.value = raw as? MatchResponse }
                    }
                }
            }

            // 第一行选 c1。
            onNodeWithText("你").performClick()
            onNodeWithText("nǐ").performClick()
            assertEquals(mapOf("r1" to "c1"), response.value?.rows)

            // 第二行也选 c1：候选可复用，不把 r1 的候选移走。
            onNodeWithText("好").performClick()
            onAllNodesWithText("nǐ")[0].performClick()
            assertEquals(mapOf("r1" to "c1", "r2" to "c1"), response.value?.rows)

            // 点已配对的行解绑第一行。
            onNodeWithText("你").performClick()
            assertEquals(mapOf("r2" to "c1"), response.value?.rows)

            // 解绑最后一行后作答为空，上报 null（引擎据此禁用「检查」）。
            onNodeWithText("好").performClick()
            assertNull(response.value)
        }
    }

    @Test
    fun 没有待配对行时点已用候选解除所有用它配的行() {
        System.setProperty("skiko.data.path", "build/skiko")
        runDesktopComposeUiTest(width = PHONE_WIDTH_PX, height = PHONE_HEIGHT_PX) {
            val response = mutableStateOf<MatchResponse?>(null)
            setContent {
                PhoneFrame {
                    ETheme(strings = Strings("id", listOf(MatchStrings)), motion = MotionLevel.Off) {
                        Preview(response.value) { raw -> response.value = raw as? MatchResponse }
                    }
                }
            }

            onNodeWithText("你").performClick()
            onNodeWithText("nǐ").performClick()
            onNodeWithText("好").performClick()
            onNodeWithText("nǐ").performClick()
            assertEquals(mapOf("r1" to "c1", "r2" to "c1"), response.value?.rows)

            // 再点已用的候选 nǐ：两行都解除。
            onNodeWithText("nǐ").performClick()
            assertNull(response.value)
        }
    }

    @Test
    fun 已检查后不可再作答() {
        System.setProperty("skiko.data.path", "build/skiko")
        runDesktopComposeUiTest(width = PHONE_WIDTH_PX, height = PHONE_HEIGHT_PX) {
            var changes = 0
            setContent {
                PhoneFrame {
                    ETheme(strings = Strings("id", listOf(MatchStrings)), motion = MotionLevel.Off) {
                        Preview(wrong, StepPhase.Checked, checkedResult) { changes++ }
                    }
                }
            }
            onNodeWithText("我").performClick()
            onAllNodesWithText("hǎo")[0].performClick()
            assertEquals(0, changes)
        }
    }
}
