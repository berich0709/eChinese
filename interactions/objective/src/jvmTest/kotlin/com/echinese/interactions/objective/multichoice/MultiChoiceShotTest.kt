package com.echinese.interactions.objective.multichoice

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
import androidx.compose.ui.test.onRoot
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
import io.github.takahirom.roborazzi.captureRoboImage
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

/**
 * I-02 截图与点按测试：multi_idle（未选择）、multi_selected（选中两项）、
 * multi_checked（检查后应选标绿、误选标红）。只渲染插件本身，题干和底部按钮由引擎负责。
 */
@OptIn(ExperimentalTestApi::class)
class MultiChoiceShotTest {
    private fun option(id: String, text: String, pinyin: String) = buildJsonObject {
        put("id", id)
        put("render", "text")
        put("text", text)
        put("pinyin", pinyin)
    }

    /** 与 core/model/src/commonTest/resources/steps/multi_choice.json 同构：三列六个选项。 */
    private val payload = MultiChoicePlugin.decode(
        buildJsonObject {
            put("columns", 3)
            put(
                "options",
                buildJsonArray {
                    add(option("he2", "河", "hé"))
                    add(option("he1", "喝", "hē"))
                    add(option("hai", "海", "hǎi"))
                    add(option("chi", "吃", "chī"))
                    add(option("tang", "汤", "tāng"))
                    add(option("jiu", "酒", "jiǔ"))
                },
            )
        },
    )

    private val twoColumns = MultiChoicePlugin.decode(
        buildJsonObject {
            put("columns", 2)
            put(
                "options",
                buildJsonArray {
                    add(option("he2", "河", "hé"))
                    add(option("he1", "喝", "hē"))
                    add(option("hai", "海", "hǎi"))
                    add(option("chi", "吃", "chī"))
                },
            )
        },
    )

    private val checkedResult = ScoreResult.Graded(
        score = 0.0,
        detail = buildJsonObject {
            put("expected", buildJsonArray {
                listOf("he2", "hai", "tang", "jiu").forEach { add(JsonPrimitive(it)) }
            })
        },
    )

    private class PreviewHost(
        private val respond: (Any?) -> Unit = {},
    ) : StepHost {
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

    @Composable
    private fun Preview(
        state: StepUiState<MultiChoiceResponse>,
        payload: MultiChoicePayload = this.payload,
        onResponse: (Any?) -> Unit = {},
    ) {
        val t = LocalTokens.current
        val host = remember { PreviewHost(onResponse) }
        Box(Modifier.fillMaxSize().background(t.colors.bg)) {
            Column(Modifier.fillMaxWidth().padding(horizontal = t.spacing.page, vertical = 64.dp)) {
                MultiChoicePlugin.Content(payload, state, host)
            }
        }
    }

    private fun capture(name: String, state: StepUiState<MultiChoiceResponse>) {
        // 把 Skiko 的缓存放到模块 build/ 下，避免写用户目录。
        System.setProperty("skiko.data.path", "build/skiko")
        runDesktopComposeUiTest(width = PHONE_WIDTH_PX, height = PHONE_HEIGHT_PX) {
            setContent {
                PhoneFrame {
                    ETheme(strings = Strings("id", listOf(MultiChoiceStrings)), motion = MotionLevel.Off) {
                        Preview(state)
                    }
                }
            }
            onRoot().captureRoboImage("build/outputs/roborazzi/$name.png")
        }
    }

    @Test
    fun idle() = capture("multi_idle", StepUiState(null, StepPhase.Answering))

    @Test
    fun selected() = capture(
        "multi_selected",
        StepUiState(MultiChoiceResponse(listOf("he2", "he1")), StepPhase.Answering),
    )

    @Test
    fun checked() = capture(
        "multi_checked",
        StepUiState(
            response = MultiChoiceResponse(listOf("he2", "he1")),
            phase = StepPhase.Checked,
            result = checkedResult,
        ),
    )

    @Test
    fun 点选项切换选中_全部取消后上报null() {
        System.setProperty("skiko.data.path", "build/skiko")
        runDesktopComposeUiTest(width = PHONE_WIDTH_PX, height = PHONE_HEIGHT_PX) {
            val response = mutableStateOf<MultiChoiceResponse?>(null)
            val calls = mutableListOf<Any?>()
            setContent {
                PhoneFrame {
                    ETheme(strings = Strings("id", listOf(MultiChoiceStrings)), motion = MotionLevel.Off) {
                        Preview(
                            state = StepUiState(response.value, StepPhase.Answering),
                            onResponse = { raw ->
                                calls += raw
                                response.value = raw as? MultiChoiceResponse
                            },
                        )
                    }
                }
            }

            onNodeWithText("河").performClick()
            assertEquals(listOf("he2"), response.value?.answer)

            onNodeWithText("海").performClick()
            assertEquals(listOf("he2", "hai"), response.value?.answer)

            onNodeWithText("河").performClick()
            assertEquals(listOf("hai"), response.value?.answer)

            onNodeWithText("海").performClick()
            assertNull(response.value)
            assertNull(calls.last())
        }
    }

    @Test
    fun 检查后点击选项不再修改作答() {
        System.setProperty("skiko.data.path", "build/skiko")
        runDesktopComposeUiTest(width = PHONE_WIDTH_PX, height = PHONE_HEIGHT_PX) {
            val calls = mutableListOf<Any?>()
            setContent {
                PhoneFrame {
                    ETheme(strings = Strings("id", listOf(MultiChoiceStrings)), motion = MotionLevel.Off) {
                        Preview(
                            state = StepUiState(
                                response = MultiChoiceResponse(listOf("he2", "he1")),
                                phase = StepPhase.Checked,
                                result = checkedResult,
                            ),
                            onResponse = { raw -> calls += raw },
                        )
                    }
                }
            }

            onNodeWithText("河").performClick()
            onNodeWithText("吃").performClick()
            assertEquals(emptyList(), calls)
        }
    }

    @Test
    fun 两列布局可以渲染四个选项() {
        System.setProperty("skiko.data.path", "build/skiko")
        runDesktopComposeUiTest(width = PHONE_WIDTH_PX, height = PHONE_HEIGHT_PX) {
            setContent {
                PhoneFrame {
                    ETheme(strings = Strings("id", listOf(MultiChoiceStrings)), motion = MotionLevel.Off) {
                        Preview(StepUiState(null, StepPhase.Answering), payload = twoColumns)
                    }
                }
            }
            listOf("河", "喝", "海", "吃").forEach { onNodeWithText(it).assertExists() }
        }
    }
}
