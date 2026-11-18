package com.echinese.interactions.objective.match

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
import androidx.compose.ui.test.ComposeUiTest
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
 * I-04 截图与点按测试：match_idle（全部未配对）和 match_partial（两对已变淡，一个单元选中）。
 * 只渲染插件本身；题干、进度和底部按钮由引擎负责（引擎页在 :engine:lesson，本模块不依赖它）。
 */
@OptIn(ExperimentalTestApi::class)
class MatchShotTest {
    private fun item(id: String, text: String, pinyin: String? = null, key: String? = null) = buildJsonObject {
        put("id", id)
        put("text", text)
        if (pinyin != null) put("pinyin", pinyin)
        if (key != null) put("key", key)
    }

    private val payload = MatchPlugin.decode(
        buildJsonObject {
            put("layout", "pairs")
            put(
                "left",
                buildJsonArray {
                    add(item("l1", "茶", "chá", key = "l1"))
                    add(item("l2", "米饭", "mǐfàn", key = "l2"))
                    add(item("l3", "菜单", "càidān", key = "l3"))
                    add(item("l4", "服务员", "fúwùyuán", key = "l4"))
                },
            )
            put(
                "right",
                buildJsonArray {
                    add(item("r1", "nasi", key = "l2"))
                    add(item("r2", "pelayan", key = "l4"))
                    add(item("r3", "teh", key = "l1"))
                    add(item("r4", "menu", key = "l3"))
                },
            )
        },
    )

    private val partial = MatchResponse(listOf(MatchPair("l1", "r3"), MatchPair("l2", "r1")))

    private class PreviewHost(
        private val stepMode: StepMode = StepMode.Learn,
        private val respond: (Any?) -> Unit = {},
        private val submit: () -> Unit = {},
    ) : StepHost {
        override val mode get() = stepMode
        override val explainLang: LangCode = Langs.ID
        override val motion = MotionLevel.Off
        override val audio = FakeAudioPlayer()
        override val recorder = FakeRecorder()

        override fun onResponse(response: Any?) = respond(response)
        override fun requestSubmit() = submit()
    }

    @Composable
    private fun Preview(
        response: MatchResponse?,
        onResponse: (Any?) -> Unit = {},
        mode: StepMode = StepMode.Learn,
        onSubmit: () -> Unit = {},
    ) {
        val t = LocalTokens.current
        val host = remember { PreviewHost(mode, onResponse, onSubmit) }
        Box(Modifier.fillMaxSize().background(t.colors.bg)) {
            Column(Modifier.fillMaxWidth().padding(horizontal = t.spacing.page, vertical = 64.dp)) {
                MatchPlugin.Content(payload, StepUiState(response, StepPhase.Answering), host)
            }
        }
    }

    private fun capture(name: String, response: MatchResponse?, before: ComposeUiTest.() -> Unit = {}) {
        // 把 Skiko 的缓存放到模块 build/ 下，避免写用户目录。
        System.setProperty("skiko.data.path", "build/skiko")
        runDesktopComposeUiTest(width = PHONE_WIDTH_PX, height = PHONE_HEIGHT_PX) {
            setContent {
                PhoneFrame {
                    ETheme(strings = Strings("id", listOf(MatchStrings)), motion = MotionLevel.Off) {
                        Preview(response)
                    }
                }
            }
            before()
            onRoot().captureRoboImage("build/outputs/roborazzi/$name.png")
        }
    }

    private fun capturePartial() {
        System.setProperty("skiko.data.path", "build/skiko")
        runDesktopComposeUiTest(width = PHONE_WIDTH_PX, height = PHONE_HEIGHT_PX) {
            val response = mutableStateOf<MatchResponse?>(partial)
            setContent {
                PhoneFrame {
                    ETheme(strings = Strings("id", listOf(MatchStrings)), motion = MotionLevel.Off) {
                        Preview(response.value, onResponse = { raw -> response.value = raw as? MatchResponse })
                    }
                }
            }
            onNodeWithText("菜单").performClick()
            onRoot().captureRoboImage("build/outputs/roborazzi/match_partial.png")
        }
    }

    @Test
    fun idle() = capture("match_idle", null)

    @Test
    fun partial() = capturePartial()

    @Test
    fun 四对全部配完后自动上报并提交() {
        System.setProperty("skiko.data.path", "build/skiko")
        runDesktopComposeUiTest(width = PHONE_WIDTH_PX, height = PHONE_HEIGHT_PX) {
            val response = mutableStateOf<MatchResponse?>(null)
            var submits = 0
            setContent {
                PhoneFrame {
                    ETheme(strings = Strings("id", listOf(MatchStrings)), motion = MotionLevel.Off) {
                        Preview(response.value, { raw -> response.value = raw as? MatchResponse }) { submits++ }
                    }
                }
            }

            listOf("茶" to "teh", "米饭" to "nasi", "菜单" to "menu", "服务员" to "pelayan").forEach { (left, right) ->
                onNodeWithText(left).performClick()
                onNodeWithText(right).performClick()
            }

            assertEquals(4, response.value?.pairs?.size)
            assertEquals(1, submits)
        }
    }

    @Test
    fun key不同时即时抖动且不成对_可以重试() {
        System.setProperty("skiko.data.path", "build/skiko")
        runDesktopComposeUiTest(width = PHONE_WIDTH_PX, height = PHONE_HEIGHT_PX) {
            val response = mutableStateOf<MatchResponse?>(null)
            var submits = 0
            setContent {
                PhoneFrame {
                    ETheme(strings = Strings("id", listOf(MatchStrings)), motion = MotionLevel.Off) {
                        Preview(response.value, { raw -> response.value = raw as? MatchResponse }) { submits++ }
                    }
                }
            }

            onNodeWithText("茶").performClick()
            onNodeWithText("nasi").performClick()
            assertNull(response.value)
            assertEquals(0, submits)

            onNodeWithText("茶").performClick()
            onNodeWithText("teh").performClick()
            assertEquals(listOf(MatchPair("l1", "r3")), response.value?.pairs)
        }
    }

    @Test
    fun 考试模式不做即时判断_错配也会被记录() {
        System.setProperty("skiko.data.path", "build/skiko")
        runDesktopComposeUiTest(width = PHONE_WIDTH_PX, height = PHONE_HEIGHT_PX) {
            val response = mutableStateOf<MatchResponse?>(null)
            setContent {
                PhoneFrame {
                    ETheme(strings = Strings("id", listOf(MatchStrings)), motion = MotionLevel.Off) {
                        Preview(response.value, { raw -> response.value = raw as? MatchResponse }, mode = StepMode.Exam)
                    }
                }
            }

            onNodeWithText("茶").performClick()
            onNodeWithText("nasi").performClick()
            assertEquals(listOf(MatchPair("l1", "r1")), response.value?.pairs)
        }
    }

    @Test
    fun 重复点同一个单元只取消选择不上报() {
        System.setProperty("skiko.data.path", "build/skiko")
        runDesktopComposeUiTest(width = PHONE_WIDTH_PX, height = PHONE_HEIGHT_PX) {
            val response = mutableStateOf<MatchResponse?>(null)
            var submits = 0
            setContent {
                PhoneFrame {
                    ETheme(strings = Strings("id", listOf(MatchStrings)), motion = MotionLevel.Off) {
                        Preview(response.value, { raw -> response.value = raw as? MatchResponse }) { submits++ }
                    }
                }
            }

            onNodeWithText("茶").performClick()
            onNodeWithText("茶").performClick()

            assertNull(response.value)
            assertEquals(0, submits)
        }
    }
}
