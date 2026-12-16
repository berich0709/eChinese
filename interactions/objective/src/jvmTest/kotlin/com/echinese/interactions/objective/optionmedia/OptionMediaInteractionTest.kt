package com.echinese.interactions.objective.optionmedia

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
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onNodeWithText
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
import com.echinese.core.platform.fake.FakeAudioPlayer
import com.echinese.core.platform.fake.FakeRecorder
import com.echinese.engine.step.api.OptionRenderer
import com.echinese.engine.step.api.StepHost
import com.echinese.engine.step.api.StepMode
import com.echinese.engine.step.api.StepPhase
import com.echinese.engine.step.api.StepUiState
import com.echinese.engine.step.stem.TextOption
import com.echinese.engine.step.stem.lookup.LookupStrings
import com.echinese.interactions.objective.multichoice.MultiChoicePlugin
import com.echinese.interactions.objective.multichoice.MultiChoiceResponse
import com.echinese.interactions.objective.multichoice.MultiChoiceStrings
import com.echinese.interactions.objective.reorder.ReorderPlugin
import com.echinese.interactions.objective.reorder.ReorderResponse
import com.echinese.interactions.objective.reorder.ReorderStrings
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * CC-5：选项 / 词块的播放圆钮是独立点击区——点它只播放音频，不改变作答（不选中）。
 */
@OptIn(ExperimentalTestApi::class)
class OptionMediaInteractionTest {
    private val playLabel = LookupStrings.id.getValue("lookup.play_audio")

    private class PreviewHost(
        override val audio: FakeAudioPlayer,
        private val respond: (Any?) -> Unit = {},
    ) : StepHost {
        override val mode = StepMode.Learn
        override val explainLang: LangCode = Langs.ID
        override val motion = MotionLevel.Off
        override val pinyinDisplay = "all"
        override val recorder = FakeRecorder()

        override fun onResponse(response: Any?) = respond(response)
        override fun requestSubmit() = Unit
        override fun optionRenderer(type: String): OptionRenderer? = if (type == "text") TextOption else null
    }

    private val multiPayload = MultiChoicePlugin.decode(
        buildJsonObject {
            put("columns", 2)
            put(
                "options",
                buildJsonArray {
                    add(
                        buildJsonObject {
                            put("id", "a")
                            put("render", "text")
                            put("text", "茶")
                            put("image", buildJsonObject { put("url", "https://cdn.test/media/tea.webp") })
                            put("audio", buildJsonObject { put("url", "audio://tea") })
                            put("imageAlt", "teh")
                        },
                    )
                    add(
                        buildJsonObject {
                            put("id", "b")
                            put("render", "text")
                            put("text", "饭")
                        },
                    )
                },
            )
        },
    )

    private val reorderPayload = ReorderPlugin.decode(
        buildJsonObject {
            put(
                "tokens",
                buildJsonArray {
                    add(
                        buildJsonObject {
                            put("id", "t1")
                            put("text", "我")
                            put("audio", buildJsonObject { put("url", "audio://wo") })
                        },
                    )
                    add(buildJsonObject { put("id", "t2"); put("text", "要") })
                },
            )
        },
    )

    @Test
    fun 点选项播放区只播放_不改变作答_点文字才选中() {
        System.setProperty("skiko.data.path", "build/skiko")
        runDesktopComposeUiTest(width = PHONE_WIDTH_PX, height = PHONE_HEIGHT_PX) {
            val audio = FakeAudioPlayer()
            val response = mutableStateOf<MultiChoiceResponse?>(null)
            val calls = mutableListOf<Any?>()
            setContent {
                PhoneFrame {
                    ETheme(
                        strings = Strings("id", listOf(MultiChoiceStrings, LookupStrings)),
                        motion = MotionLevel.Off,
                    ) {
                        val t = LocalTokens.current
                        val host = remember { PreviewHost(audio) { raw -> calls += raw; response.value = raw as? MultiChoiceResponse } }
                        Box(Modifier.fillMaxSize().background(t.colors.bg)) {
                            Column(Modifier.fillMaxWidth().padding(horizontal = t.spacing.page, vertical = 64.dp)) {
                                MultiChoicePlugin.Content(
                                    multiPayload,
                                    StepUiState(response.value, StepPhase.Answering),
                                    host,
                                )
                            }
                        }
                    }
                }
            }

            onAllNodesWithContentDescription(playLabel)[0].performClick()
            assertEquals(listOf("audio://tea" to 1f), audio.played)
            assertNull(response.value)
            assertTrue(calls.isEmpty(), "点播放区不应上报作答：$calls")

            // 点右侧主体（文字）才选中。
            onNodeWithText("茶").performClick()
            assertEquals(listOf("a"), response.value?.answer)
            assertEquals(listOf("audio://tea" to 1f), audio.played)
        }
    }

    @Test
    fun 点词块播放区只播放_答案区词块点播放也不放回() {
        System.setProperty("skiko.data.path", "build/skiko")
        runDesktopComposeUiTest(width = PHONE_WIDTH_PX, height = PHONE_HEIGHT_PX) {
            val audio = FakeAudioPlayer()
            val response = mutableStateOf<ReorderResponse?>(null)
            val calls = mutableListOf<Any?>()
            setContent {
                PhoneFrame {
                    ETheme(strings = Strings("id", listOf(ReorderStrings, LookupStrings)), motion = MotionLevel.Off) {
                        val t = LocalTokens.current
                        val host = remember { PreviewHost(audio) { raw -> calls += raw; response.value = raw as? ReorderResponse } }
                        Box(Modifier.fillMaxSize().background(t.colors.bg)) {
                            Column(Modifier.fillMaxWidth().padding(horizontal = t.spacing.page, vertical = 64.dp)) {
                                ReorderPlugin.Content(
                                    reorderPayload,
                                    StepUiState(response.value, StepPhase.Answering),
                                    host,
                                )
                            }
                        }
                    }
                }
            }

            onAllNodesWithContentDescription(playLabel)[0].performClick()
            assertEquals(listOf("audio://wo" to 1f), audio.played)
            assertNull(response.value)
            assertTrue(calls.isEmpty(), "点词块播放区不应选中：$calls")

            // 点词块文字选中；答案区里再点播放区不放回。
            onNodeWithText("我").performClick()
            assertEquals(listOf("t1"), response.value?.order)
            assertEquals(1, calls.size)

            onAllNodesWithContentDescription(playLabel)[0].performClick()
            assertEquals(listOf("t1"), response.value?.order)
            assertEquals(1, calls.size, "答案区点播放区不应改变作答")
        }
    }
}
