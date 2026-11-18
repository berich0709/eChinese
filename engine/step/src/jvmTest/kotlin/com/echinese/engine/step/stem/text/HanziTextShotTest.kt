package com.echinese.engine.step.stem.text

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.runDesktopComposeUiTest
import com.echinese.core.designsystem.motion.MotionLevel
import com.echinese.core.designsystem.preview.PHONE_HEIGHT_PX
import com.echinese.core.designsystem.preview.PHONE_WIDTH_PX
import com.echinese.core.designsystem.preview.PhoneFrame
import com.echinese.core.designsystem.theme.ETheme
import com.echinese.core.designsystem.tokens.LocalTokens
import com.echinese.core.model.Langs
import com.echinese.core.model.content.StemBlock
import com.echinese.core.model.content.MediaRef
import com.echinese.core.platform.api.AudioPlayer
import com.echinese.core.platform.api.AudioState
import com.echinese.core.platform.api.Recorder
import com.echinese.core.platform.api.Recording
import com.echinese.engine.step.api.StepHost
import com.echinese.engine.step.api.StepMode
import io.github.takahirom.roborazzi.captureRoboImage
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.emptyFlow
import kotlin.test.Test

/** T-01 截图：同一句子的全部拼音 / 仅生字 / 不显示三档。 */
@OptIn(ExperimentalTestApi::class)
class HanziTextShotTest {
    @Test
    fun stem_text_all() = capture("stem_text_all", "all")

    @Test
    fun stem_text_new() = capture("stem_text_new", "new_words")

    @Test
    fun stem_text_off() = capture("stem_text_off", "off")

    private fun capture(name: String, pinyinDisplay: String) {
        // 把 Skiko 的缓存放到模块 build/ 下，避免依赖用户目录（CI 沙箱可能不可写）。
        System.setProperty("skiko.data.path", "build/skiko")
        runDesktopComposeUiTest(width = PHONE_WIDTH_PX, height = PHONE_HEIGHT_PX) {
            setContent {
                PhoneFrame {
                    ETheme {
                        ShotPage(pinyinDisplay)
                    }
                }
            }
            onRoot().captureRoboImage("build/outputs/roborazzi/$name.png")
        }
    }
}

@Composable
private fun ShotPage(pinyinDisplay: String) {
    val t = LocalTokens.current
    val block = StemBlock(type = "hanzi_text", data = HanziTextFixtures.objectOf(HanziTextFixtures.SENTENCE_JSON))
    Column(
        modifier = Modifier.fillMaxSize().background(t.colors.bg)
            .padding(horizontal = t.spacing.page, vertical = t.spacing.xxl),
        verticalArrangement = Arrangement.spacedBy(t.spacing.lg),
    ) {
        HanziTextStem().Render(block, ShotHost(pinyinDisplay))
    }
}

private class ShotHost(override val pinyinDisplay: String) : StepHost {
    override val mode = StepMode.Learn
    override val explainLang = Langs.ID
    override val motion = MotionLevel.Off
    override val audio: AudioPlayer = SilentAudio
    override val recorder: Recorder = SilentRecorder
    override fun onResponse(response: Any?) {}
    override fun requestSubmit() {}
}

private object SilentAudio : AudioPlayer {
    override val state: MutableStateFlow<AudioState> = MutableStateFlow(AudioState.Idle)
    override fun play(ref: MediaRef, speed: Float) {}
    override fun pause() {}
    override fun stop() {}
}

private object SilentRecorder : Recorder {
    override val level: Flow<Float> = emptyFlow()
    override suspend fun hasPermission(): Boolean = false
    override suspend fun requestPermission(): Boolean = false
    override suspend fun start(): Boolean = false
    override suspend fun stop(): Recording? = null
}
