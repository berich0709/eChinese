package com.echinese.interactions.objective.fillblank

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
import com.echinese.engine.step.api.StepHost
import com.echinese.engine.step.api.StepMode
import com.echinese.engine.step.api.StepPhase
import com.echinese.engine.step.api.StepUiState
import io.github.takahirom.roborazzi.captureRoboImage
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

/**
 * I-03 截图与点按测试：fill_empty（一个空、候选区四个词）和 fill_filled（填入「杯」）。
 * 只渲染插件本身，题干引导语和底部按钮由引擎负责。
 */
@OptIn(ExperimentalTestApi::class)
class FillBlankShotTest {
    private fun char(c: String, pinyin: String? = null) = buildJsonObject {
        put("c", c)
        if (pinyin != null) put("pinyin", pinyin)
    }

    private fun blank(index: Int) = buildJsonObject { put("blank", index) }

    private fun candidate(id: String, text: String, pinyin: String) = buildJsonObject {
        put("id", id)
        put("text", text)
        put("pinyin", pinyin)
    }

    /** 与 core/model/src/commonTest/resources/steps/fill_blank.json 同构。 */
    private val payload = FillBlankPlugin.decode(
        buildJsonObject {
            put(
                "sentence",
                buildJsonArray {
                    add(char("我", "wǒ"))
                    add(char("想", "xiǎng"))
                    add(char("喝", "hē"))
                    add(char("一", "yì"))
                    add(blank(0))
                    add(char("茶", "chá"))
                    add(char("。"))
                },
            )
            put(
                "translation",
                buildJsonObject { put("id", "Saya mau minum secangkir teh.") },
            )
            put(
                "candidates",
                buildJsonArray {
                    add(candidate("ge", "个", "gè"))
                    add(candidate("bei", "杯", "bēi"))
                    add(candidate("ben", "本", "běn"))
                    add(candidate("wan", "碗", "wǎn"))
                },
            )
        },
    )

    private val filled = FillBlankResponse(listOf("bei"))

    /** 两个空、三个候选词，用于验证未填满时上报 null。 */
    private val multiPayload = FillBlankPlugin.decode(
        buildJsonObject {
            put(
                "sentence",
                buildJsonArray {
                    add(char("我", "wǒ"))
                    add(char("喝", "hē"))
                    add(char("一", "yì"))
                    add(blank(0))
                    add(char("茶", "chá"))
                    add(char("他", "tā"))
                    add(char("喝", "hē"))
                    add(char("一", "yì"))
                    add(blank(1))
                    add(char("水", "shuǐ"))
                },
            )
            put(
                "candidates",
                buildJsonArray {
                    add(candidate("bei", "杯", "bēi"))
                    add(candidate("wan", "碗", "wǎn"))
                    add(candidate("ge", "个", "gè"))
                },
            )
        },
    )

    private class PreviewHost(private val respond: (Any?) -> Unit = {}) : StepHost {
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
    private fun Preview(response: FillBlankResponse?, onResponse: (Any?) -> Unit = {}) {
        val t = LocalTokens.current
        val host = remember { PreviewHost(onResponse) }
        Box(Modifier.fillMaxSize().background(t.colors.bg)) {
            Column(Modifier.fillMaxWidth().padding(horizontal = t.spacing.page, vertical = 64.dp)) {
                FillBlankPlugin.Content(payload, StepUiState(response, StepPhase.Answering), host)
            }
        }
    }

    private fun capture(name: String, response: FillBlankResponse?) {
        // 把 Skiko 的缓存放到模块 build/ 下，避免写用户目录。
        System.setProperty("skiko.data.path", "build/skiko")
        runDesktopComposeUiTest(width = PHONE_WIDTH_PX, height = PHONE_HEIGHT_PX) {
            setContent {
                PhoneFrame {
                    ETheme(strings = Strings("id", listOf(FillBlankStrings))) {
                        Preview(response)
                    }
                }
            }
            onRoot().captureRoboImage("build/outputs/roborazzi/$name.png")
        }
    }

    @Test
    fun empty() = capture("fill_empty", null)

    @Test
    fun filled() = capture("fill_filled", filled)

    @Test
    fun 点候选词填入空格_再点空格里的词取回并上报null() {
        val calls = mutableListOf<Any?>()
        val response = mutableStateOf<FillBlankResponse?>(null)
        System.setProperty("skiko.data.path", "build/skiko")
        runDesktopComposeUiTest(width = PHONE_WIDTH_PX, height = PHONE_HEIGHT_PX) {
            setContent {
                PhoneFrame {
                    ETheme(strings = Strings("id", listOf(FillBlankStrings))) {
                        val host = remember {
                            PreviewHost { raw ->
                                calls += raw
                                response.value = raw as? FillBlankResponse
                            }
                        }
                        FillBlankPlugin.Content(payload, StepUiState(response.value, StepPhase.Answering), host)
                    }
                }
            }

            onNodeWithText("杯").performClick()
            assertEquals(listOf("bei"), response.value?.blanks)
            assertEquals(listOf("bei"), (calls.first() as? FillBlankResponse)?.blanks)

            onNodeWithText("杯").performClick()
            assertNull(response.value)
            assertNull(calls.last())
        }
    }

    @Test
    fun 两空只填一个时上报null_全部填完才上报完整作答() {
        val calls = mutableListOf<Any?>()
        val response = mutableStateOf<FillBlankResponse?>(null)
        System.setProperty("skiko.data.path", "build/skiko")
        runDesktopComposeUiTest(width = PHONE_WIDTH_PX, height = PHONE_HEIGHT_PX) {
            setContent {
                PhoneFrame {
                    ETheme(strings = Strings("id", listOf(FillBlankStrings))) {
                        val host = remember {
                            PreviewHost { raw ->
                                calls += raw
                                response.value = raw as? FillBlankResponse
                            }
                        }
                        FillBlankPlugin.Content(multiPayload, StepUiState(response.value, StepPhase.Answering), host)
                    }
                }
            }

            // 只填第一个空：引擎收到 null，插件本地仍保留已填的「杯」。
            onNodeWithText("杯").performClick()
            assertEquals(listOf<Any?>(null), calls)
            assertNull(response.value)

            // 再填第二个空：收到完整作答。
            onNodeWithText("碗").performClick()
            assertEquals(2, calls.size)
            assertEquals(listOf("bei", "wan"), (calls.last() as? FillBlankResponse)?.blanks)
            assertEquals(listOf("bei", "wan"), response.value?.blanks)
        }
    }
}
