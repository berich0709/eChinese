package com.echinese.interactions.objective.reorder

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
import kotlin.test.assertTrue

/**
 * I-05 截图与点按测试：reorder_initial（答案线为空）和 reorder_filled（正确答案 + 干扰词仍在候选区）。
 * 只渲染插件本身，题干和底部按钮由引擎负责（引擎页在 :engine:lesson，本模块不依赖它）。
 */
@OptIn(ExperimentalTestApi::class)
class ReorderShotTest {
    private fun token(id: String, text: String, pinyin: String) = buildJsonObject {
        put("id", id)
        put("text", text)
        put("pinyin", pinyin)
    }

    private val payload = ReorderPlugin.decode(
        buildJsonObject {
            put(
                "tokens",
                buildJsonArray {
                    add(token("t1", "面条", "miàntiáo"))
                    add(token("t2", "我", "wǒ"))
                    add(token("t3", "碗", "wǎn"))
                    add(token("t4", "茶", "chá"))
                    add(token("t5", "要", "yào"))
                    add(token("t6", "一", "yì"))
                },
            )
        },
    )

    private val correctOrder = ReorderResponse(listOf("t2", "t5", "t6", "t3", "t1"))

    private class PreviewHost(private val respond: (Any?) -> Unit = {}) : StepHost {
        override val mode = StepMode.Learn
        override val explainLang: LangCode = Langs.ID
        override val motion = MotionLevel.Off
        override val audio = FakeAudioPlayer()
        override val recorder = FakeRecorder()

        override fun onResponse(response: Any?) = respond(response)
        override fun requestSubmit() = Unit
    }

    @Composable
    private fun Preview(response: ReorderResponse?, onResponse: (Any?) -> Unit = {}) {
        val t = LocalTokens.current
        val host = remember { PreviewHost(onResponse) }
        Box(Modifier.fillMaxSize().background(t.colors.bg)) {
            Column(Modifier.fillMaxWidth().padding(horizontal = t.spacing.page, vertical = 64.dp)) {
                ReorderPlugin.Content(payload, StepUiState(response, StepPhase.Answering), host)
            }
        }
    }

    private fun capture(name: String, response: ReorderResponse?) {
        // 把 Skiko 的缓存放到模块 build/ 下，避免写用户目录。
        System.setProperty("skiko.data.path", "build/skiko")
        runDesktopComposeUiTest(width = PHONE_WIDTH_PX, height = PHONE_HEIGHT_PX) {
            setContent {
                PhoneFrame {
                    ETheme(strings = Strings("id", listOf(ReorderStrings))) {
                        Preview(response)
                    }
                }
            }
            onRoot().captureRoboImage("build/outputs/roborazzi/$name.png")
        }
    }

    @Test
    fun initial() = capture("reorder_initial", null)

    @Test
    fun filled() = capture("reorder_filled", correctOrder)

    @Test
    fun 点候选词进入答案线_再点一下放回并上报null() {
        val calls = mutableListOf<Any?>()
        val response = mutableStateOf<ReorderResponse?>(null)
        System.setProperty("skiko.data.path", "build/skiko")
        runDesktopComposeUiTest(width = PHONE_WIDTH_PX, height = PHONE_HEIGHT_PX) {
            setContent {
                PhoneFrame {
                    ETheme(strings = Strings("id", listOf(ReorderStrings))) {
                        val host = remember {
                            PreviewHost { raw ->
                                calls += raw
                                response.value = raw as? ReorderResponse
                            }
                        }
                        ReorderPlugin.Content(payload, StepUiState(response.value, StepPhase.Answering), host)
                    }
                }
            }

            onNodeWithText("我").performClick()
            assertEquals(listOf("t2"), response.value?.order)

            onNodeWithText("我").performClick()
            assertNull(response.value)
            assertTrue(calls.isNotEmpty())
            assertNull(calls.last())
        }
    }
}
