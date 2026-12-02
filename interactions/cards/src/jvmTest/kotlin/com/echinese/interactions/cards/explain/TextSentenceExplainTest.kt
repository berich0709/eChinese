package com.echinese.interactions.cards.explain

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.runDesktopComposeUiTest
import com.echinese.core.designsystem.components.ai.AiSlotSheetController
import com.echinese.core.designsystem.components.ai.AiSlotSheetHost
import com.echinese.core.designsystem.components.ai.LocalAiSlotSheet
import com.echinese.core.designsystem.components.text.EText
import com.echinese.core.designsystem.i18n.Strings
import com.echinese.core.designsystem.motion.MotionLevel
import com.echinese.core.designsystem.preview.PHONE_HEIGHT_PX
import com.echinese.core.designsystem.preview.PHONE_WIDTH_PX
import com.echinese.core.designsystem.preview.PhoneFrame
import com.echinese.core.designsystem.slot.AiSlotHost
import com.echinese.core.designsystem.slot.LocalAiSlotHost
import com.echinese.core.designsystem.theme.ETheme
import com.echinese.core.model.LangCode
import com.echinese.core.model.Langs
import com.echinese.core.platform.fake.FakeAudioPlayer
import com.echinese.core.platform.fake.FakeRecorder
import com.echinese.engine.step.api.StepHost
import com.echinese.engine.step.api.StepMode
import com.echinese.engine.step.api.StepUiState
import com.echinese.interactions.cards.dialogue.DialogueFixtures
import com.echinese.interactions.cards.dialogue.DialoguePlugin
import com.echinese.interactions.cards.dialogue.DialogueStrings
import com.echinese.interactions.cards.dialogue.DialogueTags
import com.echinese.interactions.cards.sentence.SentencePlugin
import com.echinese.interactions.cards.sentence.SentenceStrings
import com.echinese.interactions.cards.sentence.SentenceTags
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * text.sentence 接线：长按课文句子 / 对话气泡 → 底部面板里出现 `text.sentence` 插槽。
 * 插件本身不画全屏遮罩（会被题干滚动裁剪），面板由页面根部画，这里用最小的页面壳验证。
 */
@OptIn(ExperimentalTestApi::class)
class TextSentenceExplainTest {
    private object Host : StepHost {
        override val mode = StepMode.Learn
        override val explainLang: LangCode = Langs.ID
        override val motion = MotionLevel.Off
        override val pinyinDisplay = "all"
        override val audio = FakeAudioPlayer()
        override val recorder = FakeRecorder()

        override fun onResponse(response: Any?) {}
        override fun requestSubmit() {}
    }

    private class RecordingSlotHost : AiSlotHost {
        var lastSlot by mutableStateOf<String?>(null)

        @Composable
        override fun Render(slot: String, payload: JsonObject, title: String?) {
            lastSlot = slot
            EText("SLOT:$slot")
        }
    }

    private val sentencePayload = SentencePlugin.decode(
        buildJsonObject {
            put(
                "chars",
                buildJsonArray {
                    add(buildJsonObject { put("c", "服"); put("pinyin", "fú") })
                    add(buildJsonObject { put("c", "务"); put("pinyin", "wù") })
                    add(buildJsonObject { put("c", "员"); put("pinyin", "yuán") })
                    add(buildJsonObject { put("c", "。") })
                },
            )
            put(
                "translation",
                buildJsonObject {
                    put("id", "Pelayan.")
                    put("en", "Waiter.")
                    put("zh", "服务员。")
                },
            )
        },
    )

    @Test
    fun 长按句子的字打开解释这句面板() = runDesktopComposeUiTest(width = PHONE_WIDTH_PX, height = PHONE_HEIGHT_PX) {
        val controller = AiSlotSheetController()
        val slotHost = RecordingSlotHost()
        setContent {
            PhoneFrame {
                ETheme(strings = Strings(Langs.ID, listOf(SentenceStrings)), motion = MotionLevel.Off) {
                    CompositionLocalProvider(
                        LocalAiSlotSheet provides controller,
                        LocalAiSlotHost provides slotHost,
                    ) {
                        Box(Modifier.fillMaxSize()) {
                            SentencePlugin.Content(sentencePayload, StepUiState<Unit>(), Host)
                            AiSlotSheetHost(controller)
                        }
                    }
                }
            }
        }
        onNodeWithTag(SentenceTags.char(0)).performTouchInput { longClick() }
        waitForIdle()
        assertEquals("text.sentence", controller.request?.slot)
        assertTrue(controller.request?.payload?.toString()?.contains("服务员") == true)
        onNodeWithText("SLOT:text.sentence").assertExists()
    }

    @Test
    fun 长按对话气泡打开解释这句面板() = runDesktopComposeUiTest(width = PHONE_WIDTH_PX, height = PHONE_HEIGHT_PX) {
        val controller = AiSlotSheetController()
        val slotHost = RecordingSlotHost()
        setContent {
            PhoneFrame {
                ETheme(strings = Strings(Langs.ID, listOf(DialogueStrings)), motion = MotionLevel.Off) {
                    CompositionLocalProvider(
                        LocalAiSlotSheet provides controller,
                        LocalAiSlotHost provides slotHost,
                    ) {
                        Box(Modifier.fillMaxSize()) {
                            DialoguePlugin.Content(DialogueFixtures.sample, StepUiState<Unit>(), Host)
                            AiSlotSheetHost(controller)
                        }
                    }
                }
            }
        }
        // 长按气泡正中（字格区域）：验证字格的点按不会把长按吃掉。
        onNodeWithTag(DialogueTags.line(0)).performTouchInput { longClick() }
        waitForIdle()
        assertEquals("text.sentence", controller.request?.slot)
        assertTrue(controller.request?.caption?.contains("您好") == true, controller.request?.caption)
        onNodeWithText("SLOT:text.sentence").assertExists()
    }
}
