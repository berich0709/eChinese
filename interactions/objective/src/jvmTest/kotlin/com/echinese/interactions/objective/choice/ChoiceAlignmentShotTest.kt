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
import com.echinese.engine.step.stem.image.ImageStrings
import com.echinese.engine.step.stem.lookup.LookupStrings
import com.echinese.interactions.objective.multichoice.MultiChoicePlugin
import com.echinese.interactions.objective.multichoice.MultiChoiceResponse
import com.echinese.interactions.objective.multichoice.MultiChoiceStrings
import io.github.takahirom.roborazzi.captureRoboImage
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import kotlin.test.Test

/**
 * XLG-CS-3 截图（对齐网页 choice.tsx）：
 * - cs3_single_choice_text：单选文字选项 A/B/C/D，判后显示「你的答案 / 正确答案」；
 * - cs3_single_choice_media：单选图片 + 音频选项（音频钮独立不冒泡，选中态在字母徽章上）；
 * - cs3_multi_choice_checked：多选判后（字母徽章代替勾选框，错选标「你的答案」、正确项标「正确答案」）。
 */
@OptIn(ExperimentalTestApi::class)
class ChoiceAlignmentShotTest {
    private class Host(
        override val mode: StepMode = StepMode.Learn,
    ) : StepHost {
        override val explainLang: LangCode = Langs.ID
        override val motion = MotionLevel.Off
        override val pinyinDisplay = "all"
        override val audio = FakeAudioPlayer()
        override val recorder = FakeRecorder()

        override fun onResponse(response: Any?) = Unit
        override fun requestSubmit() = Unit
        override fun optionRenderer(type: String): OptionRenderer? = if (type == "text") TextOption else null
    }

    private fun textOption(id: String, text: String, pinyin: String) = buildJsonObject {
        put("id", id)
        put("render", "text")
        put("text", text)
        put("pinyin", pinyin)
    }

    private fun media(url: String) = buildJsonObject { put("url", url) }

    private val singleTextPayload = SingleChoice.decode(
        buildJsonObject {
            put(
                "options",
                buildJsonArray {
                    add(textOption("a", "老师好！", "lǎoshī hǎo"))
                    add(textOption("b", "你们好！", "nǐmen hǎo"))
                    add(textOption("c", "再见！", "zàijiàn"))
                    add(textOption("d", "你好！", "nǐ hǎo"))
                },
            )
        },
    )

    private val singleMediaPayload = SingleChoice.decode(
        buildJsonObject {
            put(
                "options",
                buildJsonArray {
                    add(
                        buildJsonObject {
                            put("id", "a")
                            put("render", "text")
                            put("text", "米饭")
                            put("pinyin", "mǐfàn")
                            put("image", media("https://cdn.test/media/rice.webp"))
                            put("audio", media("audio://rice"))
                            put("imageAlt", "semangkuk nasi")
                        },
                    )
                    add(
                        buildJsonObject {
                            put("id", "b")
                            put("render", "text")
                            put("text", "茶")
                            put("pinyin", "chá")
                            put("image", media("https://cdn.test/media/tea.webp"))
                            put("imageAlt", "secangkir teh")
                        },
                    )
                    add(
                        buildJsonObject {
                            put("id", "c")
                            put("render", "text")
                            put("text", "面条")
                            put("pinyin", "miàntiáo")
                            put("image", media("https://cdn.test/media/noodle.webp"))
                            put("audio", media("audio://noodle"))
                            put("imageAlt", "semangkuk mi")
                        },
                    )
                },
            )
        },
    )

    private val multiPayload = MultiChoicePlugin.decode(
        buildJsonObject {
            put("selectCount", 2)
            put(
                "options",
                buildJsonArray {
                    add(buildJsonObject { put("id", "a"); put("render", "text"); put("text", "我是学生。") })
                    add(buildJsonObject { put("id", "b"); put("render", "text"); put("text", "他是老师。") })
                    add(buildJsonObject { put("id", "c"); put("render", "text"); put("text", "我学生是。") })
                    add(buildJsonObject { put("id", "d"); put("render", "text"); put("text", "是我老师。") })
                },
            )
        },
    )

    private fun capture(name: String, content: @Composable () -> Unit) {
        System.setProperty("skiko.data.path", "build/skiko")
        val strings = Strings("id", listOf(MultiChoiceStrings, LookupStrings, ImageStrings))
        runDesktopComposeUiTest(width = PHONE_WIDTH_PX, height = PHONE_HEIGHT_PX) {
            setContent {
                PhoneFrame {
                    ETheme(strings = strings, motion = MotionLevel.Off) {
                        val t = LocalTokens.current
                        Box(Modifier.fillMaxSize().background(t.colors.bg)) {
                            Column(Modifier.fillMaxWidth().padding(horizontal = t.spacing.page, vertical = 64.dp)) {
                                content()
                            }
                        }
                    }
                }
            }
            onRoot().captureRoboImage("build/outputs/roborazzi/$name.png")
        }
    }

    @Test
    fun 单选文字判后() = capture("cs3_single_choice_text") {
        val host = remember { Host() }
        SingleChoice.Content(
            singleTextPayload,
            StepUiState(
                response = "c",
                phase = StepPhase.Checked,
                result = ScoreResult.Graded(
                    score = 0.0,
                    detail = buildJsonObject { put("expected", JsonPrimitive("a")) },
                ),
            ),
            host,
        )
    }

    @Test
    fun 单选图片与音频() = capture("cs3_single_choice_media") {
        val host = remember { Host() }
        SingleChoice.Content(
            singleMediaPayload,
            StepUiState(response = "a", phase = StepPhase.Answering),
            host,
        )
    }

    @Test
    fun 多选判后() = capture("cs3_multi_choice_checked") {
        val host = remember { Host() }
        MultiChoicePlugin.Content(
            multiPayload,
            StepUiState(
                response = MultiChoiceResponse(listOf("a", "c")),
                phase = StepPhase.Checked,
                result = ScoreResult.Graded(
                    score = 0.0,
                    detail = buildJsonObject {
                        put(
                            "expected",
                            buildJsonArray {
                                add(JsonPrimitive("a"))
                                add(JsonPrimitive("b"))
                            },
                        )
                    },
                ),
            ),
            host,
        )
    }
}
