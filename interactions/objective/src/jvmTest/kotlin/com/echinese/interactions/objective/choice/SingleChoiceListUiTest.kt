package com.echinese.interactions.objective.choice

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
import com.echinese.core.model.score.ScoreResult
import com.echinese.core.platform.fake.FakeAudioPlayer
import com.echinese.core.platform.fake.FakeRecorder
import com.echinese.engine.step.api.OptionRenderer
import com.echinese.engine.step.api.StepHost
import com.echinese.engine.step.api.StepMode
import com.echinese.engine.step.api.StepPhase
import com.echinese.engine.step.api.StepUiState
import com.echinese.engine.step.stem.TextOption
import com.echinese.interactions.objective.multichoice.MultiChoiceStrings
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import kotlin.test.Test
import kotlin.test.assertEquals

/**
 * XLG-CS-3 单选列表：字母徽章 A/B/C、旧 grid 载荷按列表画；提交后显示「你的答案 / 正确答案」标签。
 */
@OptIn(ExperimentalTestApi::class)
class SingleChoiceListUiTest {
    private class Host(private val respond: (Any?) -> Unit) : StepHost {
        override val mode = StepMode.Learn
        override val explainLang: LangCode = Langs.ID
        override val motion = MotionLevel.Off
        override val pinyinDisplay = "all"
        override val audio = FakeAudioPlayer()
        override val recorder = FakeRecorder()

        override fun onResponse(response: Any?) = respond(response)
        override fun requestSubmit() = Unit
        override fun optionRenderer(type: String): OptionRenderer? = if (type == "text") TextOption else null
    }

    private fun option(id: String, text: String) = buildJsonObject {
        put("id", id)
        put("render", "text")
        put("text", text)
    }

    private val payload = SingleChoice.decode(
        buildJsonObject {
            // 旧课程包 / 本地演示内容里的 grid3：插件忽略 layout，按列表画。
            put("layout", "grid3")
            put(
                "options",
                buildJsonArray {
                    add(option("a", "河"))
                    add(option("b", "海"))
                    add(option("c", "汤"))
                    add(option("d", "酒"))
                },
            )
        },
    )

    @Composable
    private fun Preview(state: StepUiState<String>, onResponse: (Any?) -> Unit) {
        val t = LocalTokens.current
        val host = remember { Host(onResponse) }
        Box(Modifier.fillMaxSize().background(t.colors.bg)) {
            Column(Modifier.fillMaxWidth().padding(horizontal = t.spacing.page, vertical = 64.dp)) {
                SingleChoice.Content(payload, state, host)
            }
        }
    }

    @Test
    fun 旧grid载荷按列表渲染字母并可点选() {
        System.setProperty("skiko.data.path", "build/skiko")
        runDesktopComposeUiTest(width = PHONE_WIDTH_PX, height = PHONE_HEIGHT_PX) {
            val response = mutableStateOf<String?>(null)
            val calls = mutableListOf<Any?>()
            setContent {
                PhoneFrame {
                    ETheme(strings = Strings("id", listOf(MultiChoiceStrings)), motion = MotionLevel.Off) {
                        Preview(StepUiState(response.value, StepPhase.Answering)) { raw ->
                            calls += raw
                            response.value = raw as? String
                        }
                    }
                }
            }
            listOf("A", "B", "C", "D").forEach { onNodeWithText(it).assertExists() }
            listOf("河", "海", "汤", "酒").forEach { onNodeWithText(it).assertExists() }
            onNodeWithText("海").performClick()
            assertEquals(listOf<Any?>("b"), calls.toList())
        }
    }

    @Test
    fun 提交后显示你的答案与正确答案标签() {
        System.setProperty("skiko.data.path", "build/skiko")
        runDesktopComposeUiTest(width = PHONE_WIDTH_PX, height = PHONE_HEIGHT_PX) {
            setContent {
                PhoneFrame {
                    ETheme(strings = Strings("id", listOf(MultiChoiceStrings)), motion = MotionLevel.Off) {
                        Preview(
                            StepUiState(
                                response = "a",
                                phase = StepPhase.Checked,
                                result = ScoreResult.Graded(
                                    score = 0.0,
                                    detail = buildJsonObject { put("expected", JsonPrimitive("b")) },
                                ),
                            ),
                        ) {}
                    }
                }
            }
            onNodeWithText("Jawabanmu").assertExists()
            onNodeWithText("Jawaban benar").assertExists()
        }
    }
}
