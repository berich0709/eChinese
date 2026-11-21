package com.echinese.interactions.objective.componentpick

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
import com.echinese.engine.step.api.StepHost
import com.echinese.engine.step.api.StepMode
import com.echinese.engine.step.api.StepPhase
import com.echinese.engine.step.api.StepUiState
import io.github.takahirom.roborazzi.captureRoboImage
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

/**
 * U-24 截图与点按测试：component_pick_idle（未选）、component_pick_checked（检查后应选标绿、误选标红）。
 * 只渲染插件本身，题干引导语和底部「检查」按钮由引擎负责。
 */
@OptIn(ExperimentalTestApi::class)
class ComponentPickShotTest {
    private fun option(id: String, char: String, pinyin: String) = buildJsonObject {
        put("id", id)
        put("char", char)
        put("pinyin", pinyin)
    }

    /** 与 core/model/src/commonTest/resources/steps/component_pick.json 同构：八个字、四列两行。 */
    private val payload = ComponentPickPlugin.decode(
        buildJsonObject {
            put("component", "日")
            put("componentPinyin", "rì")
            put(
                "componentMeaning",
                buildJsonObject {
                    put("id", "matahari · hari")
                    put("en", "sun · day")
                    put("zh", "太阳 · 日")
                },
            )
            put(
                "options",
                buildJsonArray {
                    add(option("ming", "明", "míng"))
                    add(option("hao", "好", "hǎo"))
                    add(option("zao", "早", "zǎo"))
                    add(option("lin", "林", "lín"))
                    add(option("shi", "时", "shí"))
                    add(option("ta", "他", "tā"))
                    add(option("wan", "晚", "wǎn"))
                    add(option("men", "们", "men"))
                },
            )
        },
    )

    private val checkedResult = ScoreResult.Graded(
        score = 0.0,
        detail = buildJsonObject {
            put(
                "expected",
                buildJsonArray {
                    listOf("ming", "zao", "shi", "wan").forEach { add(JsonPrimitive(it)) }
                },
            )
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
    }

    @Composable
    private fun Preview(
        state: StepUiState<ComponentPickResponse>,
        onResponse: (Any?) -> Unit = {},
    ) {
        val t = LocalTokens.current
        val host = remember { PreviewHost(onResponse) }
        Box(Modifier.fillMaxSize().background(t.colors.bg)) {
            Column(Modifier.fillMaxWidth().padding(horizontal = t.spacing.page, vertical = 24.dp)) {
                ComponentPickPlugin.Content(payload, state, host)
            }
        }
    }

    private fun capture(name: String, state: StepUiState<ComponentPickResponse>) {
        // 把 Skiko 的缓存放到模块 build/ 下，避免写用户目录。
        System.setProperty("skiko.data.path", "build/skiko")
        runDesktopComposeUiTest(width = PHONE_WIDTH_PX, height = PHONE_HEIGHT_PX) {
            setContent {
                PhoneFrame {
                    ETheme(strings = Strings("id", listOf(ComponentPickStrings)), motion = MotionLevel.Off) {
                        Preview(state)
                    }
                }
            }
            onRoot().captureRoboImage("build/outputs/roborazzi/$name.png")
        }
    }

    @Test
    fun idle() = capture("component_pick_idle", StepUiState(null, StepPhase.Answering))

    @Test
    fun checked() = capture(
        "component_pick_checked",
        StepUiState(
            response = ComponentPickResponse(listOf("ming", "hao")),
            phase = StepPhase.Checked,
            result = checkedResult,
        ),
    )

    @Test
    fun 点字格切换选中_全部取消后上报null() {
        System.setProperty("skiko.data.path", "build/skiko")
        runDesktopComposeUiTest(width = PHONE_WIDTH_PX, height = PHONE_HEIGHT_PX) {
            val response = mutableStateOf<ComponentPickResponse?>(null)
            val calls = mutableListOf<Any?>()
            setContent {
                PhoneFrame {
                    ETheme(strings = Strings("id", listOf(ComponentPickStrings)), motion = MotionLevel.Off) {
                        Preview(
                            state = StepUiState(response.value, StepPhase.Answering),
                            onResponse = { raw ->
                                calls += raw
                                response.value = raw as? ComponentPickResponse
                            },
                        )
                    }
                }
            }

            onNodeWithText("明").performClick()
            assertEquals(listOf("ming"), response.value?.answer)

            onNodeWithText("早").performClick()
            assertEquals(listOf("ming", "zao"), response.value?.answer)

            onNodeWithText("明").performClick()
            assertEquals(listOf("zao"), response.value?.answer)

            onNodeWithText("早").performClick()
            assertNull(response.value)
            assertNull(calls.last())
        }
    }

    @Test
    fun 检查后点击字格不再修改作答() {
        System.setProperty("skiko.data.path", "build/skiko")
        runDesktopComposeUiTest(width = PHONE_WIDTH_PX, height = PHONE_HEIGHT_PX) {
            val calls = mutableListOf<Any?>()
            setContent {
                PhoneFrame {
                    ETheme(strings = Strings("id", listOf(ComponentPickStrings)), motion = MotionLevel.Off) {
                        Preview(
                            state = StepUiState(
                                response = ComponentPickResponse(listOf("ming", "hao")),
                                phase = StepPhase.Checked,
                                result = checkedResult,
                            ),
                            onResponse = { raw -> calls += raw },
                        )
                    }
                }
            }

            onNodeWithText("明").performClick()
            onNodeWithText("好").performClick()
            assertEquals(emptyList(), calls)
        }
    }
}
