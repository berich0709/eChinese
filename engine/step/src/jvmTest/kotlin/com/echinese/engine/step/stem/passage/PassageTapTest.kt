package com.echinese.engine.step.stem.passage

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.click
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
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
import com.echinese.core.model.Langs
import com.echinese.core.model.content.StemBlock
import com.echinese.core.platform.fake.FakeAudioPlayer
import com.echinese.core.platform.fake.FakeRecorder
import com.echinese.engine.step.api.StepHost
import com.echinese.engine.step.api.StepMode
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** 点句子（标点/空白）朗读该句；点汉字则记录 lookup 事件、不朗读整句。 */
@OptIn(ExperimentalTestApi::class)
class PassageTapTest {
    @Test
    fun 点句子标点朗读该句音频() {
        val host = RecordingHost()
        render(host) { onNodeWithText("。").performTouchInput { click() } }
        assertEquals(listOf("media/audio/passage-1-s1.m4a" to 1f), host.audio.played)
    }

    @Test
    fun 点第二句标点朗读第二句音频() {
        val host = RecordingHost()
        render(host, PassageFixtures.SAMPLE_JSON) {
            onAllNodesWithText("。", useUnmergedTree = true)[1].performTouchInput { click() }
        }
        assertEquals(listOf("media/audio/passage-1-s2.m4a" to 1f), host.audio.played)
    }

    @Test
    fun 点拼音开关临时显示句子拼音() {
        val host = RecordingHost(pinyinDisplay = "off")
        render(host) {
            onNodeWithText("jīn", substring = true).assertDoesNotExist()
            onNodeWithText("拼音").performClick()
            onNodeWithText("jīn", substring = true).assertExists()
        }
    }

    @Test
    fun 点汉字记录lookup事件且不朗读整句() {
        val host = RecordingHost()
        render(host) { onNodeWithText("今").performTouchInput { click() } }
        assertEquals("lookup", host.events.single().first)
        assertEquals("今", host.events.single().second["char"])
        assertTrue(host.audio.played.isEmpty())
    }

    private fun render(
        host: RecordingHost,
        json: String = PassageFixtures.AUDIO_JSON,
        act: ComposeUiTest.() -> Unit,
    ) {
        System.setProperty("skiko.data.path", "build/skiko")
        val block = StemBlock(
            type = "passage",
            data = PassageFixtures.objectOf(json),
        )
        runDesktopComposeUiTest(width = PHONE_WIDTH_PX, height = PHONE_HEIGHT_PX) {
            setContent {
                PhoneFrame {
                    ETheme(strings = Strings(Langs.ID, listOf(PassageStrings))) {
                        Box(Modifier.fillMaxSize().background(LocalTokens.current.colors.bg).padding(LocalTokens.current.spacing.page)) {
                            PassageStem.Render(block, host)
                        }
                    }
                }
            }
            act()
        }
    }
}

private class RecordingHost(override val pinyinDisplay: String = "all") : StepHost {
    override val audio = FakeAudioPlayer()
    val events = mutableListOf<Pair<String, Map<String, String>>>()
    override val mode = StepMode.Learn
    override val explainLang = Langs.ID
    override val motion = MotionLevel.Off
    override val recorder = FakeRecorder()
    override fun onResponse(response: Any?) {}
    override fun requestSubmit() {}
    override fun event(kind: String, extra: Map<String, String>) {
        events += kind to extra
    }
}
