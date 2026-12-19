package com.echinese.interactions.objective

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.runDesktopComposeUiTest
import androidx.compose.ui.unit.dp
import com.echinese.core.designsystem.i18n.StringTable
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
import com.echinese.engine.step.stem.image.ImageStrings
import com.echinese.engine.step.stem.lookup.LookupStrings
import com.echinese.engine.step.stem.text.HanziTextContent
import com.echinese.engine.step.stem.text.HanziTextData
import com.echinese.engine.step.stem.text.PinyinMode
import com.echinese.interactions.objective.fillblank.FillBlankPlugin
import com.echinese.interactions.objective.fillblank.FillBlankResponse
import com.echinese.interactions.objective.fillblank.FillBlankStrings
import com.echinese.interactions.objective.match.MatchPlugin
import com.echinese.interactions.objective.match.MatchResponse
import com.echinese.interactions.objective.match.MatchStrings
import com.echinese.interactions.objective.reorder.ReorderPlugin
import com.echinese.interactions.objective.reorder.ReorderResponse
import com.echinese.interactions.objective.reorder.ReorderStrings
import com.github.takahirom.roborazzi.RoborazziOptions
import com.github.takahirom.roborazzi.RoborazziTaskType
import io.github.takahirom.roborazzi.captureRoboImage
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import kotlin.test.Test

/**
 * XLG-CS-4 截图（对齐后端 C 端规范第 1、4 节）：
 * - cs4_match_answering / cs4_match_checked：两列配对 + 同色编号徽章 + 示例行「例」；
 * - cs4_fill_answering / cs4_fill_checked：句内底线式空位 + 最宽候选宽度 + 示例空「例」；
 * - cs4_fill_wrap_avoid_punctuation：长句换行时标点跟着前一个字，不落行首；
 * - cs4_order_answering / cs4_order_checked：上方答案框 + 下方词块池，判后逐槽标对错；
 * - cs4_pinyin_sentence：逐字拼音 0.55em、全小写、muted。
 * 只渲染插件 / 题干本身；题干、进度和底部按钮由引擎负责。
 */
@OptIn(ExperimentalTestApi::class)
class XLGCS4ShotTest {
    private class Host : StepHost {
        override val mode = StepMode.Learn
        override val explainLang: LangCode = Langs.ID
        override val motion = MotionLevel.Off
        override val pinyinDisplay = "all"
        override val audio = FakeAudioPlayer()
        override val recorder = FakeRecorder()

        override fun onResponse(response: Any?) = Unit
        override fun requestSubmit() = Unit
    }

    private val recordOptions = RoborazziOptions(taskType = RoborazziTaskType.Record)

    private fun capture(
        name: String,
        strings: List<StringTable>,
        before: ComposeUiTest.() -> Unit = {},
        content: @Composable () -> Unit,
    ) {
        System.setProperty("skiko.data.path", "build/skiko")
        runDesktopComposeUiTest(width = PHONE_WIDTH_PX, height = PHONE_HEIGHT_PX) {
            setContent {
                PhoneFrame {
                    ETheme(strings = Strings("id", strings), motion = MotionLevel.Off) {
                        val t = LocalTokens.current
                        Box(Modifier.fillMaxSize().background(t.colors.bg)) {
                            Column(
                                Modifier.fillMaxWidth()
                                    .padding(horizontal = t.spacing.page, vertical = 64.dp),
                            ) {
                                content()
                            }
                        }
                    }
                }
            }
            before()
            onRoot().captureRoboImage("build/outputs/roborazzi/$name.png", recordOptions)
        }
    }

    // ---------------------------------------------------------------- 配对

    private fun item(id: String, text: String, pinyin: String? = null) = buildJsonObject {
        put("id", id)
        put("text", text)
        if (pinyin != null) put("pinyin", pinyin)
    }

    private fun row(id: String, text: String, pinyin: String, correct: String, example: Boolean = false) =
        buildJsonObject {
            put("id", id)
            put("text", text)
            put("pinyin", pinyin)
            put("correctCandidateId", correct)
            if (example) put("example", true)
        }

    private val matchPayload = MatchPlugin.decode(
        buildJsonObject {
            put("layout", "rows")
            put("candidates", buildJsonArray {
                add(item("c1", "teh"))
                add(item("c2", "nasi"))
                add(item("c3", "menu"))
                add(item("c4", "pelayan"))
            })
            put("rows", buildJsonArray {
                add(row("r1", "茶", "chá", "c1"))
                add(row("r2", "米饭", "mǐfàn", "c2"))
                add(row("r3", "菜单", "càidān", "c3"))
                add(row("r4", "服务员", "fúwùyuán", "c4", example = true))
            })
        },
    )

    private val matchCheckedResult = ScoreResult.Graded(
        score = 2.0,
        max = 3.0,
        detail = buildJsonObject {
            put("expected", buildJsonObject {
                put("rows", buildJsonObject {
                    put("r1", "c1")
                    put("r2", "c2")
                    put("r3", "c3")
                })
            })
        },
    )

    @Test
    fun 配对作答中() = capture(
        name = "cs4_match_answering",
        strings = listOf(MatchStrings, ImageStrings, LookupStrings),
    ) {
        val host = remember { Host() }
        MatchPlugin.Content(
            matchPayload,
            StepUiState(
                response = MatchResponse(rows = linkedMapOf("r1" to "c1", "r2" to "c2")),
                phase = StepPhase.Answering,
            ),
            host,
        )
    }

    @Test
    fun 配对判后() = capture(
        name = "cs4_match_checked",
        strings = listOf(MatchStrings, ImageStrings, LookupStrings),
    ) {
        val host = remember { Host() }
        MatchPlugin.Content(
            matchPayload,
            StepUiState(
                response = MatchResponse(rows = linkedMapOf("r1" to "c1", "r2" to "c2", "r3" to "c1")),
                phase = StepPhase.Checked,
                result = matchCheckedResult,
            ),
            host,
        )
    }

    // ---------------------------------------------------------------- 填空

    private fun char(c: String, pinyin: String? = null) = buildJsonObject {
        put("c", c)
        if (pinyin != null) put("pinyin", pinyin)
    }

    private fun candidate(id: String, text: String, pinyin: String) = buildJsonObject {
        put("id", id)
        put("text", text)
        put("pinyin", pinyin)
    }

    private fun blank(index: Int, id: String, example: Boolean = false, prefill: String? = null) =
        buildJsonObject {
            put("blank", index)
            put("id", id)
            put("mode", "bank")
            if (example) {
                put("example", true)
                if (prefill != null) put("prefill", prefill)
            }
        }

    private fun clozePayload(stemParts: List<JsonObject>, bank: List<JsonObject>) = FillBlankPlugin.decode(
        buildJsonObject {
            put("layout", "cloze")
            put("sentence", buildJsonArray { stemParts.forEach { add(it) } })
            put("bank", buildJsonArray { bank.forEach { add(it) } })
        },
    )

    private val fillPayload = clozePayload(
        stemParts = listOf(
            char("我", "wǒ"),
            blank(0, "bl_ex", example = true, prefill = "喜欢"),
            char("中", "zhōng"),
            char("国", "guó"),
            char("，"),
            char("他", "tā"),
            blank(1, "bl_b"),
            char("茶", "chá"),
            char("，"),
            char("我", "wǒ"),
            blank(2, "bl_c"),
            char("饭", "fàn"),
            char("，"),
            char("他", "tā"),
            blank(3, "bl_d"),
            char("书", "shū"),
            char("。"),
        ),
        bank = listOf(
            candidate("opt_like", "喜欢", "xǐhuan"),
            candidate("opt_drink", "喝", "hē"),
            candidate("opt_eat", "吃", "chī"),
            candidate("opt_see", "看", "kàn"),
        ),
    )

    private val fillCheckedResult = ScoreResult.Graded(
        score = 2.0,
        max = 3.0,
        detail = buildJsonObject {
            put("expected", buildJsonObject {
                put("blanks", buildJsonObject {
                    put("bl_b", "opt_drink")
                    put("bl_c", "opt_eat")
                    put("bl_d", "opt_see")
                })
            })
            put("results", buildJsonObject {
                put("blanks", buildJsonObject {
                    put("bl_b", false)
                    put("bl_c", true)
                    put("bl_d", true)
                })
            })
        },
    )

    @Test
    fun 填空作答中() = capture(
        name = "cs4_fill_answering",
        strings = listOf(FillBlankStrings, ImageStrings, LookupStrings),
    ) {
        val host = remember { Host() }
        FillBlankPlugin.Content(
            fillPayload,
            StepUiState(
                response = FillBlankResponse(byId = linkedMapOf("bl_b" to "opt_drink")),
                phase = StepPhase.Answering,
            ),
            host,
        )
    }

    @Test
    fun 填空判后() = capture(
        name = "cs4_fill_checked",
        strings = listOf(FillBlankStrings, ImageStrings, LookupStrings),
    ) {
        val host = remember { Host() }
        FillBlankPlugin.Content(
            fillPayload,
            StepUiState(
                response = FillBlankResponse(
                    byId = linkedMapOf(
                        "bl_b" to "opt_like",
                        "bl_c" to "opt_eat",
                        "bl_d" to "opt_see",
                    ),
                ),
                phase = StepPhase.Checked,
                result = fillCheckedResult,
            ),
            host,
        )
    }

    @Test
    fun 填空避头换行() = capture(
        name = "cs4_fill_wrap_avoid_punctuation",
        strings = listOf(FillBlankStrings, ImageStrings, LookupStrings),
    ) {
        val host = remember { Host() }
        FillBlankPlugin.Content(
            fillPayload,
            StepUiState(
                response = FillBlankResponse(byId = emptyMap()),
                phase = StepPhase.Answering,
            ),
            host,
        )
    }

    // ---------------------------------------------------------------- 排序

    private fun token(id: String, text: String, pinyin: String) = buildJsonObject {
        put("id", id)
        put("text", text)
        put("pinyin", pinyin)
    }

    private val reorderPayload = ReorderPlugin.decode(
        buildJsonObject {
            put("tokens", buildJsonArray {
                add(token("t1", "我", "wǒ"))
                add(token("t2", "要", "yào"))
                add(token("t3", "一", "yì"))
                add(token("t4", "碗", "wǎn"))
                add(token("t5", "面条", "miàntiáo"))
                add(token("t6", "茶", "chá"))
            })
        },
    )

    private val reorderCheckedResult = ScoreResult.Graded(
        score = 0.8,
        max = 1.0,
        detail = buildJsonObject {
            put("expected", buildJsonArray {
                add(JsonPrimitive("t1"))
                add(JsonPrimitive("t2"))
                add(JsonPrimitive("t3"))
                add(JsonPrimitive("t4"))
                add(JsonPrimitive("t5"))
            })
        },
    )

    @Test
    fun 排序作答中() = capture(
        name = "cs4_order_answering",
        strings = listOf(ReorderStrings, ImageStrings, LookupStrings),
    ) {
        val host = remember { Host() }
        ReorderPlugin.Content(
            reorderPayload,
            StepUiState(
                response = ReorderResponse(listOf("t1", "t2", "t3", "t4")),
                phase = StepPhase.Answering,
            ),
            host,
        )
    }

    @Test
    fun 排序判后() = capture(
        name = "cs4_order_checked",
        strings = listOf(ReorderStrings, ImageStrings, LookupStrings),
    ) {
        val host = remember { Host() }
        ReorderPlugin.Content(
            reorderPayload,
            StepUiState(
                response = ReorderResponse(listOf("t1", "t2", "t3", "t4", "t6")),
                phase = StepPhase.Checked,
                result = reorderCheckedResult,
            ),
            host,
        )
    }

    // ---------------------------------------------------------------- 拼音

    private val pinyinData = HanziTextData.from(
        buildJsonObject {
            put("chars", buildJsonArray {
                add(buildJsonObject { put("c", "我"); put("pinyin", "Wǒ") })
                add(buildJsonObject { put("c", "叫"); put("pinyin", "Jiào") })
                add(buildJsonObject { put("c", "小"); put("pinyin", "Xiǎo") })
                add(buildJsonObject { put("c", "明"); put("pinyin", "Míng") })
                add(buildJsonObject { put("c", "。") })
            })
            put("translation", buildJsonObject {
                put("id", "Nama saya Xiao Ming.")
                put("en", "My name is Xiao Ming.")
                put("zh", "我叫小明。")
            })
        },
    )!!

    @Test
    fun 拼音句子() = capture(
        name = "cs4_pinyin_sentence",
        strings = listOf(ImageStrings, LookupStrings),
    ) {
        HanziTextContent(
            data = pinyinData,
            pinyinMode = PinyinMode.All,
            explainLang = Langs.ID,
        )
    }
}
