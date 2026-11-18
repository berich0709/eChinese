package com.echinese.interactions.speaking.record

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
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.onNodeWithContentDescription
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
import com.github.takahirom.roborazzi.RoborazziOptions
import com.github.takahirom.roborazzi.RoborazziTaskType
import io.github.takahirom.roborazzi.captureRoboImage
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

/** I-09 截图：record_idle / record_recording / record_scored；另测录音上报与权限拒绝。 */
@OptIn(ExperimentalTestApi::class)
class RecordShotTest {
    private val payload = RecordPlugin.decode(
        buildJsonObject {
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
        },
    )

    private val scored = ScoreResult.Graded(
        score = 0.85,
        detail = buildJsonObject {
            put("percent", 85)
            put(
                "chars",
                buildJsonArray {
                    payload.sentence.forEachIndexed { index, char ->
                        add(
                            buildJsonObject {
                                put("index", index)
                                put("char", char.text)
                                put("ok", index != 3 && index != 5)
                            },
                        )
                    }
                },
            )
            put(
                "issues",
                buildJsonArray {
                    add(buildJsonObject { put("index", 3); put("char", "一"); put("kind", "tone") })
                    add(buildJsonObject { put("index", 5); put("char", "茶"); put("kind", "final") })
                },
            )
            put("expected", "请给我一杯茶。")
        },
    )

    private class PreviewHost(
        private val respond: (Any?) -> Unit = {},
        permission: Boolean = true,
    ) : StepHost {
        override val mode = StepMode.Learn
        override val explainLang: LangCode = Langs.ID
        override val motion = MotionLevel.Off
        override val pinyinDisplay = "all"
        override val audio = FakeAudioPlayer()
        override val recorder = FakeRecorder(permission)

        override fun onResponse(response: Any?) = respond(response)
        override fun requestSubmit() = Unit
    }

    @Composable
    private fun Preview(state: StepUiState<RecordResponse>, host: StepHost = remember { PreviewHost() }) {
        val t = LocalTokens.current
        Box(Modifier.fillMaxSize().background(t.colors.bg)) {
            Column(Modifier.fillMaxWidth().padding(horizontal = t.spacing.page, vertical = 48.dp)) {
                RecordPlugin.Content(payload, state, host)
            }
        }
    }

    /** 显式 Record：只跑 `ci.sh test`（没有 -Proborazzi.test.record）时也能留下截图。 */
    private val recordOptions = RoborazziOptions(taskType = RoborazziTaskType.Record)

    private fun capture(
        name: String,
        state: StepUiState<RecordResponse>,
        before: ComposeUiTest.() -> Unit = {},
    ) {
        System.setProperty("skiko.data.path", "build/skiko")
        runDesktopComposeUiTest(width = PHONE_WIDTH_PX, height = PHONE_HEIGHT_PX) {
            setContent {
                PhoneFrame {
                    ETheme(strings = Strings("id", listOf(RecordStrings)), motion = MotionLevel.Off) {
                        Preview(state)
                    }
                }
            }
            waitForIdle()
            before()
            waitForIdle()
            onRoot().captureRoboImage("build/outputs/roborazzi/$name.png", recordOptions)
        }
    }

    @Test
    fun idle() = capture("record_idle", StepUiState(null, StepPhase.Answering))

    @Test
    fun recording() = capture("record_recording", StepUiState(null, StepPhase.Answering)) {
        onNodeWithContentDescription("Mulai merekam").performClick()
    }

    @Test
    fun scored() = capture(
        "record_scored",
        StepUiState(
            response = RecordResponse("fake://recording.m4a", 2400),
            phase = StepPhase.Checked,
            result = scored,
        ),
    )

    @Test
    fun 点一下开始再点一下停止会上报本地录音并允许重录() {
        System.setProperty("skiko.data.path", "build/skiko")
        runDesktopComposeUiTest(width = PHONE_WIDTH_PX, height = PHONE_HEIGHT_PX) {
            val current = mutableStateOf<StepUiState<RecordResponse>>(StepUiState(null, StepPhase.Answering))
            val responses = mutableListOf<Any?>()
            setContent {
                PhoneFrame {
                    ETheme(strings = Strings("id", listOf(RecordStrings)), motion = MotionLevel.Off) {
                        val host = remember {
                            PreviewHost(respond = {
                                responses += it
                                (it as? RecordResponse)?.let { recording ->
                                    current.value = current.value.copy(response = recording)
                                }
                            })
                        }
                        Preview(current.value, host)
                    }
                }
            }
            waitForIdle()

            onNodeWithContentDescription("Mulai merekam").performClick()
            waitForIdle()
            onNodeWithText("Merekam… ketuk untuk berhenti").assertExists()

            onNodeWithContentDescription("Berhenti merekam").performClick()
            waitForIdle()
            assertEquals(RecordResponse("fake://recording.m4a", 2400), responses.last())
            onNodeWithText("Ketuk untuk merekam ulang").assertExists()
        }
    }

    @Test
    fun 拒绝麦克风权限时提示并保持未作答() {
        System.setProperty("skiko.data.path", "build/skiko")
        runDesktopComposeUiTest(width = PHONE_WIDTH_PX, height = PHONE_HEIGHT_PX) {
            val responses = mutableListOf<Any?>()
            setContent {
                PhoneFrame {
                    ETheme(strings = Strings("id", listOf(RecordStrings)), motion = MotionLevel.Off) {
                        Preview(
                            state = StepUiState(null, StepPhase.Answering),
                            host = remember { PreviewHost(respond = { responses += it }, permission = false) },
                        )
                    }
                }
            }
            waitForIdle()

            onNodeWithContentDescription("Mulai merekam").performClick()
            waitForIdle()
            onNodeWithText("Izin mikrofon diperlukan untuk merekam.").assertExists()
            assertEquals(1, responses.size)
            assertNull(responses.single())
        }
    }
}
