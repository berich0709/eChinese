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
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.onAllNodesWithText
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
import com.github.takahirom.roborazzi.RoborazziOptions
import com.github.takahirom.roborazzi.RoborazziTaskType
import io.github.takahirom.roborazzi.captureRoboImage
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

/**
 * CC-2 截图与点按测试：fill_bank_reuse（共享词库，同一候选填进两个空，角标「·2」）、
 * fill_example_blank（示例空扁平预填、不可操作、不计分）、fill_select_open（select 空展开自己的候选，
 * 与下方词库分开显示）。
 * 只渲染插件本身；题干、进度和底部按钮由引擎负责。
 */
@OptIn(ExperimentalTestApi::class)
class FillBlankClozeShotTest {
    private fun char(c: String) = buildJsonObject { put("c", c) }

    private fun candidate(id: String, text: String, pinyin: String? = null) = buildJsonObject {
        put("id", id)
        put("text", text)
        if (pinyin != null) put("pinyin", pinyin)
    }

    private fun blank(
        index: Int,
        id: String,
        mode: String,
        example: Boolean = false,
        prefill: String? = null,
        candidates: List<JsonObject> = emptyList(),
    ) = buildJsonObject {
        put("blank", index)
        put("id", id)
        put("mode", mode)
        if (example) {
            put("example", true)
            if (prefill != null) put("prefill", prefill)
        }
        if (candidates.isNotEmpty()) put("candidates", buildJsonArray { candidates.forEach { add(it) } })
    }

    private fun clozePayload(stemParts: List<JsonObject>, bank: List<JsonObject>): FillBlankPayload =
        FillBlankPlugin.decode(
            buildJsonObject {
                put("layout", "cloze")
                put("sentence", buildJsonArray { stemParts.forEach { add(it) } })
                put("bank", buildJsonArray { bank.forEach { add(it) } })
            },
        )

    /** 两个 bank 空共用词库；「是」已经被两处选中。 */
    private val bankPayload = clozePayload(
        stemParts = listOf(
            char("我"),
            blank(0, "bl_a", "bank"),
            char("学生"),
            char("，"),
            char("他"),
            blank(1, "bl_b", "bank"),
            char("学生"),
            char("。"),
        ),
        bank = listOf(
            candidate("opt_a", "是", "shì"),
            candidate("opt_b", "有", "yǒu"),
            candidate("opt_c", "喜欢", "xǐhuan"),
        ),
    )

    /** 示例 bank 空（预填「爱」，不计分）+ 两个计分 bank 空；第一个计分空填了「天气」。 */
    private val examplePayload = clozePayload(
        stemParts = listOf(
            char("例"),
            char("："),
            char("我"),
            blank(0, "bl_ex", "bank", example = true, prefill = "爱"),
            char("读书"),
            char("。"),
            char("今天"),
            blank(1, "bl_b", "bank"),
            char("很好"),
            char("，"),
            char("他"),
            blank(2, "bl_c", "bank"),
            char("唱歌"),
            char("。"),
        ),
        bank = listOf(
            candidate("opt_a", "爱", "ài"),
            candidate("opt_b", "天气", "tiānqì"),
            candidate("opt_c", "喜欢", "xǐhuan"),
            candidate("opt_d", "快乐", "kuàilè"),
        ),
    )

    /** select 空（默认选中、展开自己的候选「天气 / 心情」）+ 一个 bank 空与词库。 */
    private val selectPayload = clozePayload(
        stemParts = listOf(
            char("今天"),
            blank(
                0,
                "bl_sel",
                "select",
                candidates = listOf(candidate("opt_w", "天气", "tiānqì"), candidate("opt_m", "心情", "xīnqíng")),
            ),
            char("很好"),
            char("，"),
            char("我"),
            blank(1, "bl_bank", "bank"),
            char("茶"),
            char("。"),
        ),
        bank = listOf(
            candidate("opt_d", "喝", "hē"),
            candidate("opt_e", "吃", "chī"),
            candidate("opt_f", "看", "kàn"),
        ),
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
    private fun Preview(
        payload: FillBlankPayload,
        response: FillBlankResponse?,
        onResponse: (Any?) -> Unit = {},
    ) {
        val t = LocalTokens.current
        val host = remember { PreviewHost(onResponse) }
        Box(Modifier.fillMaxSize().background(t.colors.bg)) {
            Column(Modifier.fillMaxWidth().padding(horizontal = t.spacing.page, vertical = 64.dp)) {
                FillBlankPlugin.Content(payload, StepUiState(response, StepPhase.Answering), host)
            }
        }
    }

    private val recordOptions = RoborazziOptions(taskType = RoborazziTaskType.Record)

    private fun capture(
        name: String,
        payload: FillBlankPayload,
        response: FillBlankResponse?,
        before: ComposeUiTest.() -> Unit = {},
    ) {
        System.setProperty("skiko.data.path", "build/skiko")
        runDesktopComposeUiTest(width = PHONE_WIDTH_PX, height = PHONE_HEIGHT_PX) {
            setContent {
                PhoneFrame {
                    ETheme(strings = Strings("id", listOf(FillBlankStrings)), motion = MotionLevel.Off) {
                        Preview(payload, response)
                    }
                }
            }
            before()
            onRoot().captureRoboImage("build/outputs/roborazzi/$name.png", recordOptions)
        }
    }

    @Test
    fun 词库复用() = capture(
        name = "fill_bank_reuse",
        payload = bankPayload,
        response = FillBlankResponse(byId = linkedMapOf("bl_a" to "opt_a", "bl_b" to "opt_a")),
    )

    @Test
    fun 示例空() = capture(
        name = "fill_example_blank",
        payload = examplePayload,
        response = FillBlankResponse(byId = linkedMapOf("bl_b" to "opt_b")),
    )

    @Test
    fun select空展开() = capture(
        name = "fill_select_open",
        payload = selectPayload,
        response = null,
    )

    @Test
    fun 点词库候选依次填进bank空_全部填满才上报完整作答() {
        val response = mutableStateOf<FillBlankResponse?>(null)
        val calls = mutableListOf<Any?>()
        System.setProperty("skiko.data.path", "build/skiko")
        runDesktopComposeUiTest(width = PHONE_WIDTH_PX, height = PHONE_HEIGHT_PX) {
            setContent {
                PhoneFrame {
                    ETheme(strings = Strings("id", listOf(FillBlankStrings)), motion = MotionLevel.Off) {
                        val host = remember {
                            PreviewHost { raw ->
                                calls += raw
                                response.value = raw as? FillBlankResponse
                            }
                        }
                        FillBlankPlugin.Content(
                            bankPayload,
                            StepUiState(response.value, StepPhase.Answering),
                            host,
                        )
                    }
                }
            }
            // 默认选中第一个 bank 空：点词库里的「是」填进去，还没填完 → 上报 null。
            onNodeWithText("是").performClick()
            assertNull(response.value)
            assertEquals(listOf<Any?>(null), calls)
            // 填完第一个空自动跳到第二个空：点词库里的「有」把第二个空也填上。
            onAllNodesWithText("有")[0].performClick()
            assertEquals(mapOf("bl_a" to "opt_a", "bl_b" to "opt_b"), response.value?.byId)
        }
    }

    @Test
    fun 示例空不进入作答_计分空填满才上报() {
        val response = mutableStateOf<FillBlankResponse?>(null)
        System.setProperty("skiko.data.path", "build/skiko")
        runDesktopComposeUiTest(width = PHONE_WIDTH_PX, height = PHONE_HEIGHT_PX) {
            setContent {
                PhoneFrame {
                    ETheme(strings = Strings("id", listOf(FillBlankStrings)), motion = MotionLevel.Off) {
                        val host = remember {
                            PreviewHost { raw -> response.value = raw as? FillBlankResponse }
                        }
                        FillBlankPlugin.Content(
                            examplePayload,
                            StepUiState(response.value, StepPhase.Answering),
                            host,
                        )
                    }
                }
            }
            // 默认选中的是第一个计分空（示例空不参与选择）；先点「天气」。
            onAllNodesWithText("天气")[0].performClick()
            assertNull(response.value)
            // 自动跳到第二个计分空，再点「喜欢」。
            onAllNodesWithText("喜欢")[0].performClick()
            assertEquals(mapOf("bl_b" to "opt_b", "bl_c" to "opt_c"), response.value?.byId)
            assertNull(response.value?.byId?.get("bl_ex"), "示例空预填不进入作答")
        }
    }
}
