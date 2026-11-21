package com.echinese.interactions.cards.explaincard

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.click
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.runDesktopComposeUiTest
import com.echinese.core.designsystem.motion.MotionLevel
import com.echinese.core.designsystem.preview.PHONE_HEIGHT_PX
import com.echinese.core.designsystem.preview.PHONE_WIDTH_PX
import com.echinese.core.designsystem.preview.PhoneFrame
import com.echinese.core.designsystem.theme.ETheme
import com.echinese.core.designsystem.tokens.LocalTokens
import com.echinese.core.model.LangCode
import com.echinese.core.model.Langs
import com.echinese.core.platform.fake.FakeAudioPlayer
import com.echinese.core.platform.fake.FakeRecorder
import com.echinese.engine.step.api.StepHost
import com.echinese.engine.step.api.StepMode
import com.echinese.engine.step.api.StepUiState
import io.github.takahirom.roborazzi.captureRoboImage
import kotlin.test.Test
import kotlin.test.assertEquals

/**
 * V-07 截图：explain_card_grammar。白卡片里依次是标题、等级标签、大号句型、规则段落、
 * 印尼语对比卡、常错黄卡和三个带 🔊 的例句。
 * 只渲染插件本身；环节标签、进度和底部按钮由引擎负责（引擎页在 :engine:lesson，本模块不依赖它）。
 */
@OptIn(ExperimentalTestApi::class)
class ExplainCardGrammarShotTest {
    private class PreviewHost : StepHost {
        override val mode = StepMode.Learn
        override val explainLang: LangCode = Langs.ID
        override val motion = MotionLevel.Off

        /** 截图要看到例句上的拼音，所以三档设置用 all。 */
        override val pinyinDisplay = "all"
        override val audio = FakeAudioPlayer()
        override val recorder = FakeRecorder()

        override fun onResponse(response: Any?) {}
        override fun requestSubmit() {}
    }

    private val payload = ExplainCardPlugin.decode(ExplainCardGrammarFixtures.sampleJson)

    @Composable
    private fun Preview(host: StepHost) {
        val t = LocalTokens.current
        Box(Modifier.fillMaxSize().background(t.colors.bg)) {
            Column(
                Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = t.spacing.page, vertical = t.spacing.xxl),
            ) {
                ExplainCardPlugin.Content(payload, StepUiState<Unit>(), host)
            }
        }
    }

    private fun launch(test: ComposeUiTest.(PreviewHost) -> Unit) {
        // 把 Skiko 的缓存放到模块 build/ 下，避免依赖用户目录（CI 沙箱可能不可写）。
        System.setProperty("skiko.data.path", "build/skiko")
        val host = PreviewHost()
        runDesktopComposeUiTest(width = PHONE_WIDTH_PX, height = PHONE_HEIGHT_PX) {
            setContent {
                PhoneFrame {
                    ETheme(motion = MotionLevel.Off) {
                        Preview(host)
                    }
                }
            }
            test(host)
            waitForIdle()
        }
    }

    private fun capture(name: String) = launch {
        onRoot().captureRoboImage("build/outputs/roborazzi/$name.png")
    }

    @Test
    fun explain_card_grammar() = capture("explain_card_grammar")

    /** 例句块整块可点：点块内边距（不在字上）时播放该例句的 audio。 */
    @Test
    fun 点击例句播放音频() = launch { host ->
        // 第 5 个块是第一个例句（前五个是 badge / pattern / p / contrast / pitfall）。
        onNodeWithTag(ExplainCardTags.example(5)).performTouchInput { click(Offset(2f, height / 2f)) }
        waitForIdle()
        assertEquals("tts:一杯茶", host.audio.played.single().first)
        assertEquals(1f, host.audio.played.single().second)
    }
}
