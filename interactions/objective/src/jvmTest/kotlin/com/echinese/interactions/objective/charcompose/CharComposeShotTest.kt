package com.echinese.interactions.objective.charcompose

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
import androidx.compose.ui.test.ExperimentalTestApi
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
import io.github.takahirom.roborazzi.captureRoboImage
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * I-07 截图与点按测试：compose_empty（空字框）、compose_filled（两个槽位已填）、
 * compose_done（检查通过后显示完整汉字）。只渲染插件本身，题干和底部按钮由引擎负责。
 */
@OptIn(ExperimentalTestApi::class)
class CharComposeShotTest {
    private fun part(id: String, text: String) = buildJsonObject {
        put("id", id)
        put("text", text)
    }

    private val payload = CharComposePlugin.decode(
        buildJsonObject {
            put("structure", "left_right")
            put("result", "喝")
            put(
                "target",
                buildJsonObject {
                    put("pinyin", "hē")
                    put(
                        "meaning",
                        buildJsonObject {
                            put("id", "minum")
                            put("en", "drink")
                            put("zh", "喝")
                        },
                    )
                },
            )
            put(
                "parts",
                buildJsonArray {
                    add(part("p1", "氵"))
                    add(part("p2", "曷"))
                    add(part("p3", "口"))
                    add(part("p4", "可"))
                    add(part("p5", "亻"))
                },
            )
        },
    )

    private val correct = CharComposeResponse(listOf("p3", "p2"))

    private class PreviewHost(private val respond: (Any?) -> Unit = {}) : StepHost {
        override val mode = StepMode.Learn
        override val explainLang: LangCode = Langs.ID
        override val motion = MotionLevel.Off
        override val audio = FakeAudioPlayer()
        override val recorder = FakeRecorder()

        override fun onResponse(response: Any?) = respond(response)
        override fun requestSubmit() = Unit
    }

    @Composable
    private fun Preview(
        response: CharComposeResponse?,
        phase: StepPhase = StepPhase.Answering,
        result: ScoreResult? = null,
        onResponse: (Any?) -> Unit = {},
    ) {
        val t = LocalTokens.current
        val host = remember { PreviewHost(onResponse) }
        Box(Modifier.fillMaxSize().background(t.colors.bg)) {
            Column(Modifier.fillMaxWidth().padding(horizontal = t.spacing.page, vertical = 24.dp)) {
                CharComposePlugin.Content(payload, StepUiState(response, phase, result), host)
            }
        }
    }

    private fun capture(name: String, response: CharComposeResponse?, phase: StepPhase = StepPhase.Answering, result: ScoreResult? = null) {
        // 把 Skiko 的缓存放到模块 build/ 下，避免写用户目录。
        System.setProperty("skiko.data.path", "build/skiko")
        runDesktopComposeUiTest(width = PHONE_WIDTH_PX, height = PHONE_HEIGHT_PX) {
            setContent {
                PhoneFrame {
                    ETheme(strings = Strings("id", listOf(CharComposeStrings))) {
                        Preview(response, phase, result)
                    }
                }
            }
            onRoot().captureRoboImage("build/outputs/roborazzi/$name.png")
        }
    }

    @Test
    fun empty() = capture("compose_empty", null)

    @Test
    fun filled() = capture("compose_filled", correct)

    @Test
    fun done() = capture("compose_done", correct, StepPhase.Checked, ScoreResult.Graded(1.0))

    @Test
    fun 点部件填入第一个空槽_点槽位取回_清空后上报null() {
        val calls = mutableListOf<Any?>()
        val response = mutableStateOf<CharComposeResponse?>(null)
        System.setProperty("skiko.data.path", "build/skiko")
        runDesktopComposeUiTest(width = PHONE_WIDTH_PX, height = PHONE_HEIGHT_PX) {
            setContent {
                PhoneFrame {
                    ETheme(strings = Strings("id", listOf(CharComposeStrings))) {
                        val host = remember {
                            PreviewHost { raw ->
                                calls += raw
                                response.value = raw as? CharComposeResponse
                            }
                        }
                        CharComposePlugin.Content(payload, StepUiState(response.value, StepPhase.Answering), host)
                    }
                }
            }

            onNodeWithText("口").performClick()
            // 只填一个槽位：本地仍记住这个部件，但上报 null 让引擎禁用「检查」。
            assertNull(response.value)
            assertEquals(1, calls.size)
            assertNull(calls.last())

            onNodeWithText("曷").performClick()
            assertEquals(listOf("p3", "p2"), response.value?.order)

            // 再点槽位取出：槽位重新出现空位，作答回到未填满并上报 null。
            onNodeWithText("口").performClick()
            assertNull(response.value)
            assertNull(calls.last())

            onNodeWithText("曷").performClick()
            assertNull(response.value)
            assertTrue(calls.isNotEmpty())
            assertNull(calls.last())
        }
    }
}
