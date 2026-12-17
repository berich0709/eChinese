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
 * XLG-FX-7 多选题按内容选排版：
 * - 本课「我是学生」的四个句子选项走列表：未选 / 选 1 项 / 判后三张截图；
 * - 短词仍走 3 列网格：一张截图；
 * - 列表与网格下 selectCount 限选、选项 feedback（CC-6）都工作。
 */
@OptIn(ExperimentalTestApi::class)
class MultiChoiceLayoutShotTest {
    private fun option(id: String, text: String, pinyin: String? = null, feedback: String? = null) = buildJsonObject {
        put("id", id)
        put("render", "text")
        put("text", text)
        if (pinyin != null) put("pinyin", pinyin)
        if (feedback != null) {
            put("feedback", buildJsonObject { put("id", feedback) })
        }
    }

    /** 本课「我是学生」的多选：四个句子，selectCount = 2。 */
    private val sentencePayload = MultiChoicePlugin.decode(
        buildJsonObject {
            put("layout", "list")
            put("selectCount", 2)
            put(
                "options",
                buildJsonArray {
                    add(option("opt_h1l4q1o10000", "我是学生。"))
                    add(option("opt_h1l4q1o20000", "他是老师。"))
                    add(option("opt_h1l4q1o30000", "我学生是。"))
                    add(option("opt_h1l4q1o40000", "是我老师。"))
                },
            )
        },
    )

    /** 短词多选：显式 layout=grid，三列。 */
    private val wordsGridPayload = MultiChoicePlugin.decode(
        buildJsonObject {
            put("layout", "grid")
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

    private val listFeedbackPayload = MultiChoicePlugin.decode(
        buildJsonObject {
            put("layout", "list")
            put(
                "options",
                buildJsonArray {
                    add(option("a", "我是学生。", feedback = "主语 + 是 + 名词，语序正确。"))
                    add(option("b", "他是老师。"))
                },
            )
        },
    )

    private val gridFeedbackPayload = MultiChoicePlugin.decode(
        buildJsonObject {
            put("layout", "grid")
            put("columns", 2)
            put(
                "options",
                buildJsonArray {
                    add(option("a", "河", feedback = "三点水加可，是「河」。"))
                    add(option("b", "海"))
                    add(option("c", "汤"))
                    add(option("d", "酒"))
                },
            )
        },
    )

    private val checkedResult = ScoreResult.Graded(
        score = 0.0,
        detail = buildJsonObject {
            put("expected", buildJsonArray {
                add(JsonPrimitive("opt_h1l4q1o10000"))
                add(JsonPrimitive("opt_h1l4q1o20000"))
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
        payload: MultiChoicePayload,
        onResponse: (Any?) -> Unit = {},
    ) {
        val t = LocalTokens.current
        val host = remember(payload) { PreviewHost(onResponse) }
        Box(Modifier.fillMaxSize().background(t.colors.bg)) {
            Column(Modifier.fillMaxWidth().padding(horizontal = t.spacing.page, vertical = 64.dp)) {
                MultiChoicePlugin.Content(payload, state, host)
            }
        }
    }

    private fun capture(name: String, payload: MultiChoicePayload, state: StepUiState<MultiChoiceResponse>) {
        // 把 Skiko 的缓存放到模块 build/ 下，避免写用户目录。
        System.setProperty("skiko.data.path", "build/skiko")
        runDesktopComposeUiTest(width = PHONE_WIDTH_PX, height = PHONE_HEIGHT_PX) {
            setContent {
                PhoneFrame {
                    ETheme(strings = Strings("id", listOf(MultiChoiceStrings)), motion = MotionLevel.Off) {
                        Preview(state = state, payload = payload)
                    }
                }
            }
            onRoot().captureRoboImage("build/outputs/roborazzi/$name.png")
        }
    }

    @Test
    fun 句子多选未选() = capture(
        "multi_sentence_idle",
        sentencePayload,
        StepUiState(null, StepPhase.Answering),
    )

    @Test
    fun 句子多选选一项() = capture(
        "multi_sentence_selected",
        sentencePayload,
        StepUiState(MultiChoiceResponse(listOf("opt_h1l4q1o10000")), StepPhase.Answering),
    )

    @Test
    fun 句子多选判后() = capture(
        "multi_sentence_checked",
        sentencePayload,
        StepUiState(
            response = MultiChoiceResponse(listOf("opt_h1l4q1o10000", "opt_h1l4q1o30000")),
            phase = StepPhase.Checked,
            result = checkedResult,
        ),
    )

    @Test
    fun 短词多选网格() = capture(
        "multi_words_grid",
        wordsGridPayload,
        StepUiState(null, StepPhase.Answering),
    )

    @Test
    fun 列表布局按selectCount限选() {
        System.setProperty("skiko.data.path", "build/skiko")
        runDesktopComposeUiTest(width = PHONE_WIDTH_PX, height = PHONE_HEIGHT_PX) {
            val response = mutableStateOf<MultiChoiceResponse?>(null)
            val calls = mutableListOf<Any?>()
            setContent {
                PhoneFrame {
                    ETheme(strings = Strings("id", listOf(MultiChoiceStrings)), motion = MotionLevel.Off) {
                        Preview(
                            state = StepUiState(response.value, StepPhase.Answering),
                            payload = sentencePayload,
                            onResponse = { raw ->
                                calls += raw
                                response.value = raw as? MultiChoiceResponse
                            },
                        )
                    }
                }
            }

            // 选第 1 项：还差 1 项（引擎显示「还要选 1 项」并禁用检查）。
            onNodeWithText("我是学生。").performClick()
            assertEquals(listOf("opt_h1l4q1o10000"), (calls.last() as MultiChoiceResponse).answer)
            assertEquals(1, MultiChoicePlugin.pendingCheckCount(sentencePayload, response.value))

            // 选第 2 项：选满。
            onNodeWithText("他是老师。").performClick()
            assertEquals(
                listOf("opt_h1l4q1o10000", "opt_h1l4q1o20000"),
                (calls.last() as MultiChoiceResponse).answer,
            )
            assertEquals(0, MultiChoicePlugin.pendingCheckCount(sentencePayload, response.value))

            // 选满后点其余句子：不可再选，没有任何上报。
            onNodeWithText("我学生是。").performClick()
            assertEquals(2, calls.size)
            assertEquals(listOf("opt_h1l4q1o10000", "opt_h1l4q1o20000"), response.value?.answer)

            // 已选的仍可取消；取消后又能选新的。
            onNodeWithText("我是学生。").performClick()
            assertEquals(listOf("opt_h1l4q1o20000"), (calls.last() as MultiChoiceResponse).answer)
            onNodeWithText("是我老师。").performClick()
            assertEquals(
                listOf("opt_h1l4q1o20000", "opt_h1l4q1o40000"),
                (calls.last() as MultiChoiceResponse).answer,
            )
        }
    }

    @Test
    fun 列表布局检查后显示选中选项feedback() {
        System.setProperty("skiko.data.path", "build/skiko")
        runDesktopComposeUiTest(width = PHONE_WIDTH_PX, height = PHONE_HEIGHT_PX) {
            setContent {
                PhoneFrame {
                    ETheme(strings = Strings("id", listOf(MultiChoiceStrings)), motion = MotionLevel.Off) {
                        Preview(
                            state = StepUiState(
                                response = MultiChoiceResponse(listOf("a")),
                                phase = StepPhase.Checked,
                                result = ScoreResult.Graded(
                                    1.0,
                                    detail = buildJsonObject {
                                        put("expected", buildJsonArray { add(JsonPrimitive("a")) })
                                    },
                                ),
                            ),
                            payload = listFeedbackPayload,
                        )
                    }
                }
            }
            onNodeWithText("主语 + 是 + 名词，语序正确。").assertExists()
        }
    }

    @Test
    fun 网格布局检查后显示选中选项feedback() {
        System.setProperty("skiko.data.path", "build/skiko")
        runDesktopComposeUiTest(width = PHONE_WIDTH_PX, height = PHONE_HEIGHT_PX) {
            setContent {
                PhoneFrame {
                    ETheme(strings = Strings("id", listOf(MultiChoiceStrings)), motion = MotionLevel.Off) {
                        Preview(
                            state = StepUiState(
                                response = MultiChoiceResponse(listOf("a")),
                                phase = StepPhase.Checked,
                                result = ScoreResult.Graded(
                                    1.0,
                                    detail = buildJsonObject {
                                        put("expected", buildJsonArray { add(JsonPrimitive("a")) })
                                    },
                                ),
                            ),
                            payload = gridFeedbackPayload,
                        )
                    }
                }
            }
            onNodeWithText("三点水加可，是「河」。").assertExists()
        }
    }

    @Test
    fun 句子多选取消最后一项后上报null() {
        System.setProperty("skiko.data.path", "build/skiko")
        runDesktopComposeUiTest(width = PHONE_WIDTH_PX, height = PHONE_HEIGHT_PX) {
            val response = mutableStateOf<MultiChoiceResponse?>(null)
            val calls = mutableListOf<Any?>()
            setContent {
                PhoneFrame {
                    ETheme(strings = Strings("id", listOf(MultiChoiceStrings)), motion = MotionLevel.Off) {
                        Preview(
                            state = StepUiState(response.value, StepPhase.Answering),
                            payload = sentencePayload,
                            onResponse = { raw ->
                                calls += raw
                                response.value = raw as? MultiChoiceResponse
                            },
                        )
                    }
                }
            }
            onNodeWithText("我是学生。").performClick()
            assertEquals(listOf("opt_h1l4q1o10000"), response.value?.answer)
            onNodeWithText("我是学生。").performClick()
            assertNull(response.value)
            assertNull(calls.last())
        }
    }
}
