package com.echinese.interactions.objective.truefalse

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
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import kotlin.test.Test
import kotlin.test.assertEquals

/**
 * I-01 截图与点按测试：true_false_idle（未选）、true_false_selected（选中「对」）；
 * 另加 true_false_checked 验证学习模式检查后按 expected 标对错。只渲染插件本身，题干和按钮由引擎负责。
 */
@OptIn(ExperimentalTestApi::class)
class TrueFalseShotTest {
    private val checkedResult = ScoreResult.Graded(
        score = 0.0,
        detail = buildJsonObject { put("expected", true) },
    )

    private class PreviewHost(
        private val respond: (Any?) -> Unit = {},
    ) : StepHost {
        override val mode = StepMode.Learn
        override val explainLang: LangCode = Langs.ID
        override val motion = MotionLevel.Off
        override val pinyinDisplay = "all"
        override val audio = FakeAudioPlayer()
        override val recorder = FakeRecorder()

        override fun onResponse(response: Any?) = respond(response)
        override fun requestSubmit() = Unit
    }

    @Composable
    private fun Preview(
        state: StepUiState<Boolean>,
        onResponse: (Any?) -> Unit = {},
    ) {
        val t = LocalTokens.current
        val host = remember { PreviewHost(onResponse) }
        Box(Modifier.fillMaxSize().background(t.colors.bg)) {
            Column(Modifier.fillMaxWidth().padding(horizontal = t.spacing.page, vertical = 64.dp)) {
                TrueFalsePlugin.Content(TrueFalsePayload(), state, host)
            }
        }
    }

    private fun capture(name: String, state: StepUiState<Boolean>) {
        // 把 Skiko 的缓存放到模块 build/ 下，避免写用户目录。
        System.setProperty("skiko.data.path", "build/skiko")
        runDesktopComposeUiTest(width = PHONE_WIDTH_PX, height = PHONE_HEIGHT_PX) {
            setContent {
                PhoneFrame {
                    ETheme(strings = Strings("id", listOf(TrueFalseStrings)), motion = MotionLevel.Off) {
                        Preview(state)
                    }
                }
            }
            onRoot().captureRoboImage("build/outputs/roborazzi/$name.png")
        }
    }

    @Test
    fun idle() = capture("true_false_idle", StepUiState(null, StepPhase.Answering))

    @Test
    fun selected() = capture("true_false_selected", StepUiState(true, StepPhase.Answering))

    @Test
    fun checked() = capture(
        "true_false_checked",
        StepUiState(response = false, phase = StepPhase.Checked, result = checkedResult),
    )

    @Test
    fun 点对上报true_点错上报false() {
        System.setProperty("skiko.data.path", "build/skiko")
        runDesktopComposeUiTest(width = PHONE_WIDTH_PX, height = PHONE_HEIGHT_PX) {
            val response = mutableStateOf<Boolean?>(null)
            val calls = mutableListOf<Any?>()
            setContent {
                PhoneFrame {
                    ETheme(strings = Strings("id", listOf(TrueFalseStrings)), motion = MotionLevel.Off) {
                        Preview(
                            state = StepUiState(response.value, StepPhase.Answering),
                            onResponse = { raw ->
                                calls += raw
                                response.value = raw as? Boolean
                            },
                        )
                    }
                }
            }

            onNodeWithText("Benar").performClick()
            assertEquals(true, response.value)
            assertEquals(listOf<Any?>(true), calls)

            onNodeWithText("Salah").performClick()
            assertEquals(false, response.value)
            assertEquals(listOf<Any?>(true, false), calls)
        }
    }
}
