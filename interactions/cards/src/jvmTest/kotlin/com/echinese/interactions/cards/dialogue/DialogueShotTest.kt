package com.echinese.interactions.cards.dialogue

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.click
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.runDesktopComposeUiTest
import com.echinese.core.designsystem.i18n.Strings
import com.echinese.core.designsystem.motion.MotionLevel
import com.echinese.core.designsystem.preview.PHONE_HEIGHT_PX
import com.echinese.core.designsystem.preview.PHONE_WIDTH_PX
import com.echinese.core.designsystem.preview.PhoneFrame
import com.echinese.core.designsystem.theme.ETheme
import com.echinese.core.designsystem.tokens.LocalTokens
import com.echinese.core.model.LangCode
import com.echinese.core.model.Langs
import com.echinese.core.model.LocalizedText
import com.echinese.core.model.content.DictEntry
import com.echinese.core.platform.fake.FakeAudioPlayer
import com.echinese.core.platform.fake.FakeRecorder
import com.echinese.engine.step.api.StepHost
import com.echinese.engine.step.api.StepMode
import com.echinese.engine.step.api.StepUiState
import com.echinese.engine.step.stem.lookup.LocalLookupController
import com.echinese.engine.step.stem.lookup.LookupController
import io.github.takahirom.roborazzi.captureRoboImage
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * V-06 截图：dialogue_idle（初始）、dialogue_playing（点第 2 句后高亮）、
 * dialogue_no_pinyin（关掉拼音）、dialogue_lookup（点有 pointId 的字后的小气泡）。
 * 只渲染插件本身；课时的顶栏、进度和底部「继续」由引擎负责（引擎页在 :engine:lesson，本模块不依赖它）。
 */
@OptIn(ExperimentalTestApi::class)
class DialogueShotTest {
    private class PreviewHost : StepHost {
        override val audio = FakeAudioPlayer()

        override val mode = StepMode.Learn
        override val explainLang: LangCode = Langs.ID
        override val motion = MotionLevel.Off

        /** 截图要默认看到全部拼音；插件内部的拼音开关再从打开状态切换。 */
        override val pinyinDisplay = "all"
        override val recorder = FakeRecorder()

        override fun onResponse(response: Any?) {}
        override fun requestSubmit() {}

        override suspend fun lookup(char: String): DictEntry? = dictionary[char]

        private val dictionary = mapOf(
            "您" to DictEntry(
                char = "您",
                pinyin = "nín",
                meaning = LocalizedText.of(
                    Langs.ID to "Anda (sopan)",
                    Langs.EN to "you (polite)",
                    Langs.ZH to "您（敬称）",
                ),
            ),
        )
    }

    @Composable
    private fun Preview(host: StepHost, lookup: LookupController) {
        val t = LocalTokens.current
        Box(Modifier.fillMaxSize().background(t.colors.bg)) {
            Column(
                Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = t.spacing.page),
            ) {
                Spacer(Modifier.height(t.spacing.xxl))
                CompositionLocalProvider(LocalLookupController provides lookup) {
                    DialoguePlugin.Content(DialogueFixtures.sample, StepUiState<Unit>(), host)
                }
                Spacer(Modifier.height(t.spacing.xxl))
            }
        }
    }

    private fun capture(name: String, before: ComposeUiTest.(PreviewHost) -> Unit = {}) {
        // 把 Skiko 的缓存放到模块 build/ 下，避免依赖用户目录（CI 沙箱可能不可写）。
        System.setProperty("skiko.data.path", "build/skiko")
        runDesktopComposeUiTest(width = PHONE_WIDTH_PX, height = PHONE_HEIGHT_PX) {
            val host = PreviewHost()
            val lookup = LookupController(CoroutineScope(Dispatchers.Unconfined))
            setContent {
                PhoneFrame {
                    ETheme(strings = Strings("id", listOf(DialogueStrings)), motion = MotionLevel.Off) {
                        Preview(host, lookup)
                    }
                }
            }
            before(host)
            waitForIdle()
            onRoot().captureRoboImage("build/outputs/roborazzi/$name.png")
        }
    }

    @Test
    fun dialogue_idle() = capture("dialogue_idle") { host ->
        assertTrue(host.audio.played.isEmpty())
    }

    @Test
    fun dialogue_playing() = capture("dialogue_playing") { host ->
        onNodeWithTag(DialogueTags.speaker(1)).performClick()
        waitForIdle()
        assertEquals("media/audio/dialogue/s1-2.m4a", host.audio.played.last().first)
        assertEquals(1f, host.audio.played.last().second)
    }

    @Test
    fun dialogue_no_pinyin() = capture("dialogue_no_pinyin") {
        onNodeWithTag(DialogueTags.PinyinToggle).performClick()
        waitForIdle()
    }

    @Test
    fun dialogue_lookup() = capture("dialogue_lookup") {
        // 第一句第一个字「您」带 pointId，点在汉字行中部弹出小气泡。
        onNodeWithTag(DialogueTags.line(0)).performTouchInput { click(Offset(44f, 110f)) }
        waitForIdle()
        onNodeWithTag(DialogueTags.LookupBubble).assertExists()
    }
}
