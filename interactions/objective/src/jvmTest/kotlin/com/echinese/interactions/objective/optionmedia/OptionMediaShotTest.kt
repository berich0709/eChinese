package com.echinese.interactions.objective.optionmedia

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
import com.echinese.interactions.objective.choice.SingleChoice
import com.echinese.interactions.objective.match.MatchPlugin
import com.echinese.interactions.objective.match.MatchResponse
import com.echinese.interactions.objective.match.MatchStrings
import com.echinese.interactions.objective.reorder.ReorderPlugin
import com.echinese.interactions.objective.reorder.ReorderResponse
import com.echinese.interactions.objective.reorder.ReorderStrings
import com.github.takahirom.roborazzi.RoborazziOptions
import com.github.takahirom.roborazzi.RoborazziTaskType
import io.github.takahirom.roborazzi.captureRoboImage
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import kotlin.test.Test

/**
 * CC-5 截图：图文音单选（cc5_choice_media）、带音词块排序含原位空影（cc5_reorder_audio）、
 * 带图配对候选（cc5_match_image）。只渲染插件本身；题干与底部按钮由引擎负责。
 */
@OptIn(ExperimentalTestApi::class)
class OptionMediaShotTest {
    private val recordOptions = RoborazziOptions(taskType = RoborazziTaskType.Record)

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

    private fun media(id: String, url: String) = buildJsonObject { put("url", url) }

    private val choicePayload = SingleChoice.decode(
        buildJsonObject {
            put("layout", "list")
            put(
                "options",
                buildJsonArray {
                    add(
                        buildJsonObject {
                            put("id", "a")
                            put("render", "text")
                            put("text", "米饭")
                            put("image", media("i", "https://cdn.test/media/rice.webp"))
                            put("audio", media("a", "https://cdn.test/media/rice.wav"))
                            put("imageAlt", "semangkuk nasi")
                        },
                    )
                    add(
                        buildJsonObject {
                            put("id", "b")
                            put("render", "text")
                            put("text", "茶")
                            put("image", media("i", "https://cdn.test/media/tea.webp"))
                        },
                    )
                    add(
                        buildJsonObject {
                            put("id", "c")
                            put("render", "text")
                            put("text", "面条")
                            put("audio", media("a", "https://cdn.test/media/noodle.wav"))
                        },
                    )
                },
            )
        },
    )

    private val reorderPayload = ReorderPlugin.decode(
        buildJsonObject {
            put(
                "tokens",
                buildJsonArray {
                    add(
                        buildJsonObject {
                            put("id", "t1")
                            put("text", "我")
                            put("pinyin", "wǒ")
                            put("audio", media("a", "https://cdn.test/media/wo.wav"))
                        },
                    )
                    add(buildJsonObject { put("id", "t2"); put("text", "要"); put("pinyin", "yào") })
                    add(buildJsonObject { put("id", "t3"); put("text", "一"); put("pinyin", "yì") })
                    add(buildJsonObject { put("id", "t4"); put("text", "碗"); put("pinyin", "wǎn") })
                    add(
                        buildJsonObject {
                            put("id", "t5")
                            put("text", "面条")
                            put("pinyin", "miàntiáo")
                            put("audio", media("a", "https://cdn.test/media/noodles.wav"))
                        },
                    )
                },
            )
        },
    )

    private val matchPayload = MatchPlugin.decode(
        buildJsonObject {
            put("layout", "rows")
            put(
                "candidates",
                buildJsonArray {
                    add(
                        buildJsonObject {
                            put("id", "c1")
                            put("image", media("i", "https://cdn.test/media/rice.webp"))
                            put("imageAlt", "semangkuk nasi")
                        },
                    )
                    add(
                        buildJsonObject {
                            put("id", "c2")
                            put("text", "茶")
                            put("audio", media("a", "https://cdn.test/media/tea.wav"))
                        },
                    )
                    add(
                        buildJsonObject {
                            put("id", "c3")
                            put("image", media("i", "https://cdn.test/media/noodle.webp"))
                            put("imageAlt", "semangkuk mi")
                        },
                    )
                },
            )
            put(
                "rows",
                buildJsonArray {
                    add(
                        buildJsonObject {
                            put("id", "r1")
                            put("text", "米饭")
                            put("correctCandidateId", "c1")
                        },
                    )
                    add(
                        buildJsonObject {
                            put("id", "r2")
                            put("text", "茶")
                            put("correctCandidateId", "c2")
                        },
                    )
                    add(
                        buildJsonObject {
                            put("id", "r3")
                            put("text", "示例")
                            put("example", true)
                            put("correctCandidateId", "c3")
                        },
                    )
                },
            )
        },
    )

    private fun capture(name: String, content: @Composable () -> Unit) {
        System.setProperty("skiko.data.path", "build/skiko")
        runDesktopComposeUiTest(width = PHONE_WIDTH_PX, height = PHONE_HEIGHT_PX) {
            setContent {
                PhoneFrame { content() }
            }
            onRoot().captureRoboImage("build/outputs/roborazzi/$name.png", recordOptions)
        }
    }

    @Composable
    private fun frame(strings: List<com.echinese.core.designsystem.i18n.StringTable>, body: @Composable (StepHost) -> Unit) {
        ETheme(strings = Strings("id", strings), motion = MotionLevel.Off) {
            val t = LocalTokens.current
            val host = remember { PreviewHost() }
            Box(Modifier.fillMaxSize().background(t.colors.bg)) {
                Column(Modifier.fillMaxWidth().padding(horizontal = t.spacing.page, vertical = 64.dp)) {
                    body(host)
                }
            }
        }
    }

    @Test
    fun choiceMedia() = capture("cc5_choice_media") {
        frame(listOf(ImageStrings, LookupStrings)) { host ->
            SingleChoice.Content(choicePayload, StepUiState("a", StepPhase.Answering), host)
        }
    }

    @Test
    fun reorderAudio() = capture("cc5_reorder_audio") {
        frame(listOf(ReorderStrings, ImageStrings, LookupStrings)) { host ->
            ReorderPlugin.Content(
                reorderPayload,
                StepUiState(ReorderResponse(listOf("t1", "t2")), StepPhase.Answering),
                host,
            )
        }
    }

    @Test
    fun matchImage() = capture("cc5_match_image") {
        frame(listOf(MatchStrings, ImageStrings, LookupStrings)) { host ->
            MatchPlugin.Content(
                matchPayload,
                StepUiState(
                    MatchResponse(rows = linkedMapOf("r1" to "c1", "r2" to "c2")),
                    StepPhase.Answering,
                ),
                host,
            )
        }
    }
}
