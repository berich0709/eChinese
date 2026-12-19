package com.echinese.interactions.objective.choice

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onRoot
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
import io.github.takahirom.roborazzi.captureRoboImage
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import kotlin.test.Test
import kotlin.test.assertTrue

/**
 * XLG-CC-6 截图：检查后选中选项下方显示它的 feedback（cc6_plugin_option_feedback）。
 * 只渲染单选插件本身；引擎的反馈浮层不在这里。
 */
@OptIn(ExperimentalTestApi::class)
class CC6FeedbackShotTest {
    private class PreviewHost : StepHost {
        override val mode = StepMode.Learn
        override val explainLang: LangCode = Langs.ID
        override val motion = MotionLevel.Off
        override val pinyinDisplay = "all"
        override val audio = FakeAudioPlayer()
        override val recorder = FakeRecorder()

        override fun onResponse(response: Any?) = Unit
        override fun requestSubmit() = Unit
        override fun optionRenderer(type: String): OptionRenderer? = if (type == "text") TextOption else null
    }

    private val payload = SingleChoice.decode(
        buildJsonObject {
            put("layout", "list")
            put(
                "options",
                buildJsonArray {
                    add(
                        buildJsonObject {
                            put("id", "a")
                            put("render", "text")
                            put("text", "老师好！")
                            put("pinyin", "lǎoshī hǎo")
                            put("feedback", buildJsonObject { put("id", "「老师好」adalah sapaan sopan yang paling langsung.") })
                        },
                    )
                    add(
                        buildJsonObject {
                            put("id", "b")
                            put("render", "text")
                            put("text", "你们好！")
                            put("pinyin", "nǐmen hǎo")
                        },
                    )
                    add(
                        buildJsonObject {
                            put("id", "c")
                            put("render", "text")
                            put("text", "再见！")
                            put("pinyin", "zàijiàn")
                            put("feedback", buildJsonObject { put("id", "「再见」diucapkan saat berpamitan.") })
                        },
                    )
                },
            )
        },
    )

    private val checked = ScoreResult.Graded(
        score = 0.0,
        detail = buildJsonObject { put("expected", "a") },
    )

    @Composable
    private fun Preview(state: StepUiState<String>) {
        val t = LocalTokens.current
        val host = remember { PreviewHost() }
        Box(Modifier.fillMaxSize().background(t.colors.bg)) {
            Column(Modifier.fillMaxWidth().padding(horizontal = t.spacing.page, vertical = 64.dp)) {
                SingleChoice.Content(payload, state, host)
            }
        }
    }

    @Test
    fun 检查后选中的选项下方显示feedback() {
        System.setProperty("skiko.data.path", "build/skiko")
        runDesktopComposeUiTest(width = PHONE_WIDTH_PX, height = PHONE_HEIGHT_PX) {
            setContent {
                PhoneFrame {
                    ETheme(strings = Strings("id", listOf(MultiChoiceStrings)), motion = MotionLevel.Off) {
                        Preview(StepUiState("c", StepPhase.Checked, checked))
                    }
                }
            }
            waitForIdle()
            // 选中的「再见」显示 feedback；没被选中的正确项「老师好」不显示 feedback。
            assertTrue(onAllNodesWithText("「再见」diucapkan saat berpamitan.").fetchSemanticsNodes().isNotEmpty())
            assertTrue(
                onAllNodesWithText("「老师好」adalah sapaan sopan yang paling langsung.")
                    .fetchSemanticsNodes().isEmpty(),
            )
            onRoot().captureRoboImage("build/outputs/roborazzi/cc6_plugin_option_feedback.png")
        }
    }

    @Test
    fun 作答中不显示feedback() {
        System.setProperty("skiko.data.path", "build/skiko")
        runDesktopComposeUiTest(width = PHONE_WIDTH_PX, height = PHONE_HEIGHT_PX) {
            setContent {
                PhoneFrame {
                    ETheme(strings = Strings("id", listOf(MultiChoiceStrings)), motion = MotionLevel.Off) {
                        Preview(StepUiState("c", StepPhase.Answering))
                    }
                }
            }
            waitForIdle()
            assertTrue(onAllNodesWithText("「再见」diucapkan saat berpamitan.").fetchSemanticsNodes().isEmpty())
        }
    }
}
