package com.echinese.shell

import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.runDesktopComposeUiTest
import com.echinese.core.designsystem.i18n.Strings
import com.echinese.core.designsystem.motion.MotionLevel
import com.echinese.core.designsystem.preview.PHONE_HEIGHT_PX
import com.echinese.core.designsystem.preview.PHONE_WIDTH_PX
import com.echinese.core.designsystem.preview.PhoneFrame
import com.echinese.core.designsystem.theme.ETheme
import com.echinese.core.platform.api.AudioPlayer
import com.echinese.core.platform.api.Recorder
import com.echinese.core.platform.api.Recording
import com.echinese.core.platform.fake.FakeAudioPlayer
import com.echinese.engine.step.api.StepHost
import com.echinese.engine.step.api.StepMode
import com.echinese.engine.step.api.StepPhase
import com.echinese.engine.step.api.StepUiState
import com.echinese.interactions.speaking.record.RecordPlugin
import com.echinese.interactions.speaking.record.RecordResponse
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import kotlin.test.Test
import kotlin.test.assertTrue

/** P2：跟读面板离开组合（换题 / 关闭课时）时，正在进行的录音必须 stop，不能把麦克风留在占用状态。 */
@OptIn(ExperimentalTestApi::class)
class RecordDisposeTest {

    @Test
    fun `P2 离开组合时停止正在进行的录音`() =
        runDesktopComposeUiTest(PHONE_WIDTH_PX, PHONE_HEIGHT_PX) {
            val recorder = CountingRecorder()
            val host = RecordingHost(recorder)
            val payload = RecordPlugin.decode(
                buildJsonObject {
                    put(
                        "sentence",
                        buildJsonArray {
                            add(buildJsonObject { put("c", "你"); put("pinyin", "nǐ") })
                            add(buildJsonObject { put("c", "好"); put("pinyin", "hǎo") })
                        },
                    )
                },
            )
            val shown = mutableStateOf(true)
            setContent {
                PhoneFrame {
                    ETheme(strings = Strings("id", Plugins.strings), motion = MotionLevel.Off) {
                        if (shown.value) {
                            RecordPlugin.Content(payload, StepUiState<RecordResponse>(null, StepPhase.Answering), host)
                        }
                    }
                }
            }
            waitForIdle()

            onNodeWithContentDescription("Mulai merekam").performClick()
            waitForIdle()
            assertTrue(recorder.recording, "测试夹具：麦克风已经开始录音")

            shown.value = false
            waitForIdle()

            assertTrue(recorder.stopCalls > 0, "离开组合时必须 stop 录音")
        }
}

private class CountingRecorder : Recorder {
    var recording = false
    var stopCalls = 0

    override val level: Flow<Float> = flowOf(0.2f)

    override suspend fun hasPermission(): Boolean = true

    override suspend fun requestPermission(): Boolean = true

    override suspend fun start(): Boolean {
        recording = true
        return true
    }

    override suspend fun stop(): Recording? {
        stopCalls += 1
        val wasRecording = recording
        recording = false
        return if (wasRecording) Recording("fake://recording.m4a", 1_000) else null
    }
}

private class RecordingHost(override val recorder: Recorder) : StepHost {
    override val mode: StepMode = StepMode.Learn
    override val explainLang: String = "id"
    override val motion: MotionLevel = MotionLevel.Off
    override val pinyinDisplay: String = "all"
    override val audio: AudioPlayer = FakeAudioPlayer()

    override fun onResponse(response: Any?) = Unit

    override fun requestSubmit() = Unit
}
