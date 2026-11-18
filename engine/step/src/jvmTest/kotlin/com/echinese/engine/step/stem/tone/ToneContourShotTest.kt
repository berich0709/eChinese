package com.echinese.engine.step.stem.tone

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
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
import com.echinese.core.model.content.MediaRef
import com.echinese.core.platform.api.AudioPlayer
import com.echinese.core.platform.api.AudioState
import com.echinese.core.platform.api.Recorder
import com.echinese.core.platform.api.Recording
import com.echinese.engine.step.api.OptionVisual
import com.echinese.engine.step.api.StepHost
import com.echinese.engine.step.api.StepMode
import com.echinese.engine.step.kit.OptionCard
import io.github.takahirom.roborazzi.captureRoboImage
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import kotlin.test.Test

/** T-04 截图：1–4 声 + 轻声的调型曲线。 */
@OptIn(ExperimentalTestApi::class)
class ToneContourShotTest {
    @Test
    fun toneContours() {
        // 把 Skiko 的缓存放到模块 build/ 下，避免依赖用户目录（CI 沙箱可能不可写）。
        System.setProperty("skiko.data.path", "build/skiko")
        runDesktopComposeUiTest(width = PHONE_WIDTH_PX, height = PHONE_HEIGHT_PX) {
            setContent {
                PhoneFrame {
                    ETheme {
                        ToneGallery()
                    }
                }
            }
            onRoot().captureRoboImage("build/outputs/roborazzi/tone_contours.png")
        }
    }
}

@Composable
private fun ToneGallery() {
    val t = LocalTokens.current
    Column(
        modifier = Modifier.fillMaxSize().background(t.colors.bg).padding(horizontal = t.spacing.page),
        verticalArrangement = Arrangement.spacedBy(t.spacing.md, Alignment.CenterVertically),
    ) {
        ToneSamples.chunked(2).forEach { row ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(t.spacing.md),
            ) {
                row.forEach { option ->
                    OptionCard(OptionVisual.Normal, Modifier.weight(1f), onClick = {}) {
                        Box(
                            modifier = Modifier.fillMaxWidth().padding(vertical = t.spacing.lg, horizontal = t.spacing.sm),
                            contentAlignment = Alignment.Center,
                        ) {
                            ToneContourOption.Render(option, OptionVisual.Normal, ShotHost)
                        }
                    }
                }
                if (row.size == 1) Spacer(Modifier.weight(1f))
            }
        }
    }
}

/** 与示例 JSON 相同的字段：只有声调编号和标签，调型由渲染器生成。 */
private val ToneSamples: List<JsonObject> = listOf(
    toneOption("chā", 1),
    toneOption("chá", 2),
    toneOption("chǎ", 3),
    toneOption("chà", 4),
    toneOption("cha", 5),
)

private fun toneOption(label: String, tone: Int): JsonObject = buildJsonObject {
    put("render", "tone")
    put("tone", tone)
    put("label", label)
}

private object ShotHost : StepHost {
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
