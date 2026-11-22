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
import com.echinese.core.model.EJson
import com.echinese.core.model.Langs
import com.echinese.core.model.content.StemBlock
import com.echinese.core.platform.api.AudioPlayer
import com.echinese.core.platform.api.Recorder
import com.echinese.core.platform.fake.FakeAudioPlayer
import com.echinese.core.platform.fake.FakeRecorder
import com.echinese.engine.step.api.StepHost
import com.echinese.engine.step.api.StepMode
import io.github.takahirom.roborazzi.captureRoboImage
import kotlinx.serialization.json.jsonObject
import kotlin.test.Test

/** Q-04 截图：说话气泡（原型 #L01 S13）与普通段落 + 朗读按钮。 */
@OptIn(ExperimentalTestApi::class)
class PromptTextShotTest {
    @Test
    fun stem_text_bubble() = capture("stem_text_bubble", BUBBLE_JSON)

    @Test
    fun stem_text_audio() = capture("stem_text_audio", AUDIO_JSON)

    private fun capture(name: String, json: String) {
        // 把 Skiko 的缓存放到模块 build/ 下，避免依赖用户目录（CI 沙箱可能不可写）。
        System.setProperty("skiko.data.path", "build/skiko")
        runDesktopComposeUiTest(width = PHONE_WIDTH_PX, height = PHONE_HEIGHT_PX) {
            setContent {
                PhoneFrame {
                    ETheme(motion = MotionLevel.Off) {
                        PromptShotPage(promptBlock(json), PromptTextShotHost())
                    }
                }
            }
            onRoot().captureRoboImage("build/outputs/roborazzi/$name.png")
        }
    }
}

/** 截图 / 交互测试共用的页面：学习页底色 + 题干块。 */
@Composable
internal fun PromptShotPage(block: StemBlock, host: StepHost) {
    val t = LocalTokens.current
    Column(
        modifier = Modifier.fillMaxSize().background(t.colors.bg)
            .padding(horizontal = t.spacing.page, vertical = t.spacing.xxl),
        verticalArrangement = Arrangement.spacedBy(t.spacing.lg),
    ) {
        PromptTextStem.Render(block, host)
    }
}

internal class PromptTextShotHost(
    override val explainLang: String = Langs.ID,
    override val audio: AudioPlayer = FakeAudioPlayer(),
) : StepHost {
    override val mode = StepMode.Learn
    override val motion = MotionLevel.Off
    override val recorder: Recorder = FakeRecorder()
    override fun onResponse(response: Any?) {}
    override fun requestSubmit() {}
}

internal fun promptBlock(json: String) = StemBlock(
    type = "text",
    data = EJson.parseToJsonElement(json).jsonObject,
)

/** 内容示例：core:data/mock/demo/paper_full.json 的排序题题干（带朗读、气泡）。 */
internal const val BUBBLE_JSON =
    """{"text":{"id":"Saya mau semangkuk mi.","en":"I want a bowl of noodles.","zh":"我要一碗面条。"},"audio":{"url":"tts:我要一碗面条"},"bubble":true}"""

/** 翻译题示例句（quick-hsk3 的排序 / 翻译题）：不带 bubble，走普通段落，左侧朗读可点；音频为演示 fixture。 */
internal const val AUDIO_JSON =
    """{"text":{"id":"Saya naik MRT ke sekolah.","en":"I take the subway to school."},"audio":{"url":"tts:我坐地铁去学校。"}}"""

internal const val MISSING_TEXT_JSON = """{"bubble":true}"""

internal const val ZH_ONLY_JSON = """{"text":{"zh":"我要一碗面条。"},"bubble":true}"""
