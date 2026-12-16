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
import com.echinese.core.platform.fake.FakeAudioPlayer
import com.echinese.core.platform.fake.FakeRecorder
import com.echinese.engine.step.api.OptionRenderer
import com.echinese.engine.step.api.StepHost
import com.echinese.engine.step.api.StepMode
import com.echinese.engine.step.api.StepPhase
import com.echinese.engine.step.api.StepUiState
import com.echinese.engine.step.stem.TextOption
import io.github.takahirom.roborazzi.captureRoboImage
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import kotlin.test.Test
import kotlin.test.assertEquals

/**
 * XLG-CC-6 多选限选：选满 selectCount 后其余选项不可再选（可取消已选），未选满也上报部分作答；
 * 截图 cc6_plugin_multi_limit 是还差 1 项时的插件界面（检查按钮由引擎画）。
 */
@OptIn(ExperimentalTestApi::class)
class MultiChoiceLimitUiTest {
    private fun option(id: String, text: String, pinyin: String) = buildJsonObject {
        put("id", id)
        put("render", "text")
        put("text", text)
        put("pinyin", pinyin)
    }

    private val payload = MultiChoicePlugin.decode(
        buildJsonObject {
            put("columns", 2)
            put("selectCount", 2)
            put(
                "options",
                buildJsonArray {
                    add(option("he2", "河", "hé"))
                    add(option("hai", "海", "hǎi"))
                    add(option("tang", "汤", "tāng"))
                    add(option("jiu", "酒", "jiǔ"))
                },
            )
        },
    )

    private class Host(private val respond: (Any?) -> Unit = {}) : StepHost {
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
    private fun Preview(response: MultiChoiceResponse?, onResponse: (Any?) -> Unit) {
        val t = LocalTokens.current
        val host = remember { Host(onResponse) }
        Box(Modifier.fillMaxSize().background(t.colors.bg)) {
            Column(Modifier.fillMaxWidth().padding(horizontal = t.spacing.page, vertical = 64.dp)) {
                MultiChoicePlugin.Content(payload, StepUiState(response, StepPhase.Answering), host)
            }
        }
    }

    @Test
    fun 选满后第三个选项不可点_取消后可再选() {
        System.setProperty("skiko.data.path", "build/skiko")
        runDesktopComposeUiTest(width = PHONE_WIDTH_PX, height = PHONE_HEIGHT_PX) {
            val response = mutableStateOf<MultiChoiceResponse?>(null)
            val calls = mutableListOf<Any?>()
            setContent {
                PhoneFrame {
                    ETheme(strings = Strings("id", listOf(MultiChoiceStrings)), motion = MotionLevel.Off) {
                        Preview(response.value) { raw ->
                            calls += raw
                            response.value = raw as? MultiChoiceResponse
                        }
                    }
                }
            }

            // 选第 1 项：还差 1 项，也上报部分作答（引擎用 pendingCheckCount 禁用「检查」）。
            onNodeWithText("河").performClick()
            assertEquals(listOf("he2"), (calls.last() as MultiChoiceResponse).answer)
            assertEquals(1, MultiChoicePlugin.pendingCheckCount(payload, response.value))

            // 选第 2 项：选满，上报完整作答。
            onNodeWithText("海").performClick()
            assertEquals(listOf("he2", "hai"), (calls.last() as MultiChoiceResponse).answer)
            assertEquals(2, calls.size)
            assertEquals(0, MultiChoicePlugin.pendingCheckCount(payload, response.value))

            // 选满后点其余选项：不可再选，没有任何上报。
            onNodeWithText("汤").performClick()
            onNodeWithText("酒").performClick()
            assertEquals(2, calls.size)
            assertEquals(listOf("he2", "hai"), response.value?.answer)

            // 已选的仍可取消；取消后回到未选满，上报部分作答，然后能再选新的。
            onNodeWithText("河").performClick()
            assertEquals(listOf("hai"), (calls.last() as MultiChoiceResponse).answer)
            onNodeWithText("汤").performClick()
            assertEquals(listOf("hai", "tang"), (calls.last() as MultiChoiceResponse).answer)
        }
    }

    @Test
    fun 还差1项时只选中1项() {
        System.setProperty("skiko.data.path", "build/skiko")
        runDesktopComposeUiTest(width = PHONE_WIDTH_PX, height = PHONE_HEIGHT_PX) {
            val response = mutableStateOf<MultiChoiceResponse?>(null)
            setContent {
                PhoneFrame {
                    ETheme(strings = Strings("id", listOf(MultiChoiceStrings)), motion = MotionLevel.Off) {
                        Preview(response.value) { raw -> response.value = raw as? MultiChoiceResponse }
                    }
                }
            }
            onNodeWithText("河").performClick()
            waitForIdle()
            onRoot().captureRoboImage("build/outputs/roborazzi/cc6_plugin_multi_limit.png")
        }
    }

    @Test
    fun 选满后其余选项灰掉() {
        System.setProperty("skiko.data.path", "build/skiko")
        runDesktopComposeUiTest(width = PHONE_WIDTH_PX, height = PHONE_HEIGHT_PX) {
            val response = mutableStateOf<MultiChoiceResponse?>(null)
            setContent {
                PhoneFrame {
                    ETheme(strings = Strings("id", listOf(MultiChoiceStrings)), motion = MotionLevel.Off) {
                        Preview(response.value) { raw -> response.value = raw as? MultiChoiceResponse }
                    }
                }
            }
            onNodeWithText("河").performClick()
            onNodeWithText("海").performClick()
            waitForIdle()
            assertEquals(listOf("he2", "hai"), response.value?.answer)
            onRoot().captureRoboImage("build/outputs/roborazzi/cc6_plugin_multi_full.png")
        }
    }
}
