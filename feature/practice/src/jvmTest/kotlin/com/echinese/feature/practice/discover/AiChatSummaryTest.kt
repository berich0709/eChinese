package com.echinese.feature.practice.discover

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.runDesktopComposeUiTest
import com.echinese.core.designsystem.i18n.Strings
import com.echinese.core.designsystem.motion.MotionLevel
import com.echinese.core.designsystem.preview.PHONE_HEIGHT_PX
import com.echinese.core.designsystem.preview.PHONE_WIDTH_PX
import com.echinese.core.designsystem.preview.PhoneFrame
import com.echinese.core.designsystem.slot.AiSlotHost
import com.echinese.core.designsystem.slot.LocalAiSlotHost
import com.echinese.core.designsystem.theme.ETheme
import com.echinese.core.model.Langs
import com.echinese.core.model.ai.AiSlots
import kotlinx.serialization.json.JsonObject
import kotlin.test.Test
import kotlin.test.assertEquals

/**
 * 情景对话结束小结（sop/19 第 08 节 session.complete）：
 * 目标全部完成时自动出现，或用户点「结束」时出现；两者都只是给宿主一个插槽，AI 的开关由宿主决定。
 */
@OptIn(ExperimentalTestApi::class)
class AiChatSummaryTest {
    private val strings = Strings(Langs.ID, listOf(DiscoverStrings))

    private class RecordingSlotHost : AiSlotHost {
        var lastSlot by mutableStateOf<String?>(null)

        @Composable
        override fun Render(slot: String, payload: JsonObject, title: String?) {
            lastSlot = slot
        }
    }

    private fun state(completed: Set<Int>) = AiChatUiState(
        loaded = true,
        scenario = discoverScenario(),
        completedGoals = completed,
        lang = Langs.ID,
    )

    @Test
    fun 目标全部完成时出现结束小结插槽() = runDesktopComposeUiTest(width = PHONE_WIDTH_PX, height = PHONE_HEIGHT_PX) {
        val host = RecordingSlotHost()
        setContent {
            PhoneFrame {
                ETheme(strings = strings, motion = MotionLevel.Off) {
                    CompositionLocalProvider(LocalAiSlotHost provides host) {
                        AiChatScreen(state = state(setOf(1, 2, 3)), onBack = {}, onDraftChange = {}, onSend = {})
                    }
                }
            }
        }
        waitForIdle()
        assertEquals(AiSlots.SESSION_COMPLETE, host.lastSlot)
    }

    @Test
    fun 点结束后出现结束小结插槽() = runDesktopComposeUiTest(width = PHONE_WIDTH_PX, height = PHONE_HEIGHT_PX) {
        val host = RecordingSlotHost()
        setContent {
            PhoneFrame {
                ETheme(strings = strings, motion = MotionLevel.Off) {
                    CompositionLocalProvider(LocalAiSlotHost provides host) {
                        AiChatScreen(state = state(emptySet()), onBack = {}, onDraftChange = {}, onSend = {})
                    }
                }
            }
        }
        waitForIdle()
        assertEquals(null, host.lastSlot)
        onNodeWithText(strings["discover.chat.end"]).performClick()
        waitForIdle()
        assertEquals(AiSlots.SESSION_COMPLETE, host.lastSlot)
    }
}
