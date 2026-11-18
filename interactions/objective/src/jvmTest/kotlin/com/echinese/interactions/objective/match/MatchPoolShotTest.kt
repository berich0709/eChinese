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
import androidx.compose.ui.test.onAllNodesWithContentDescription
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
import com.echinese.engine.step.api.StepHost
import com.echinese.engine.step.api.StepMode
import com.echinese.engine.step.api.StepPhase
import com.echinese.engine.step.api.StepUiState
import com.github.takahirom.roborazzi.RoborazziOptions
import com.github.takahirom.roborazzi.RoborazziTaskType
import io.github.takahirom.roborazzi.captureRoboImage
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import kotlin.test.Test
import kotlin.test.assertEquals

/**
 * I-06 截图与点按测试：pool_partial（两道已填、第三道选中）和 pool_checked（全部填完并判分）。
 * 只渲染插件本身；题干、进度和底部按钮由引擎负责（引擎页在 :engine:lesson，本模块不依赖它）。
 */
@OptIn(ExperimentalTestApi::class)
class MatchPoolShotTest {
    private fun item(id: String, text: String) = buildJsonObject {
        put("id", id)
        put("text", text)
    }

    private val payload = MatchPlugin.decode(
        buildJsonObject {
            put("layout", "pool")
            put(
                "questions",
                buildJsonArray {
                    add(item("q1", "你想喝什么？"))
                    add(item("q2", "这儿的菜怎么样？"))
                    add(item("q3", "一共多少钱？"))
                },
            )
            put(
                "options",
                buildJsonArray {
                    add(item("A", "很好吃，就是有点儿贵。"))
                    add(item("B", "我坐出租车来的。"))
                    add(item("C", "给我一杯热茶吧。"))
                    add(item("D", "明天下午三点。"))
                    add(item("E", "五十八块。"))
                },
            )
        },
    )

    private val partial = MatchResponse(blanks = listOf("C", "A", null))
    private val correct = MatchResponse(blanks = listOf("C", "A", "E"))

    /** 显式 Record，保证只跑 `ci.sh test`（没有 -Proborazzi.test.record）时也留下截图，后续 shot 能汇总。 */
    private val recordOptions = RoborazziOptions(taskType = RoborazziTaskType.Record)

    private val result = ScoreResult.Graded(
        1.0,
        detail = buildJsonObject {
            put(
                "expected",
                buildJsonArray {
                    add(buildJsonArray { add(JsonPrimitive("C")) })
                    add(buildJsonArray { add(JsonPrimitive("A")) })
                    add(buildJsonArray { add(JsonPrimitive("E")) })
                },
            )
        },
    )

    private class PreviewHost(
        private val respond: (Any?) -> Unit = {},
    ) : StepHost {
        override val mode = StepMode.Learn
        override val explainLang: LangCode = Langs.ID
        override val motion = MotionLevel.Off
        override val audio = FakeAudioPlayer()
        override val recorder = FakeRecorder()

        override fun onResponse(response: Any?) = respond(response)
        override fun requestSubmit() = Unit
    }

    @Composable
    private fun Preview(
        response: MatchResponse?,
        phase: StepPhase = StepPhase.Answering,
        result: ScoreResult? = null,
        onResponse: (Any?) -> Unit = {},
    ) {
        val t = LocalTokens.current
        val host = remember { PreviewHost(onResponse) }
        Box(Modifier.fillMaxSize().background(t.colors.bg)) {
            Column(Modifier.fillMaxWidth().padding(horizontal = t.spacing.page, vertical = 64.dp)) {
                MatchPlugin.Content(payload, StepUiState(response, phase, result), host)
            }
        }
    }

    private fun capture(
        name: String,
        response: MatchResponse?,
        phase: StepPhase = StepPhase.Answering,
        result: ScoreResult? = null,
        before: ComposeUiTest.() -> Unit = {},
    ) {
        // 把 Skiko 的缓存放到模块 build/ 下，避免写用户目录。
        System.setProperty("skiko.data.path", "build/skiko")
        runDesktopComposeUiTest(width = PHONE_WIDTH_PX, height = PHONE_HEIGHT_PX) {
            setContent {
                PhoneFrame {
                    ETheme(strings = Strings("id", listOf(MatchStrings)), motion = MotionLevel.Off) {
                        Preview(response, phase, result)
                    }
                }
            }
            before()
            onRoot().captureRoboImage("build/outputs/roborazzi/$name.png", recordOptions)
        }
    }

    @Test
    fun partial() = capture("pool_partial", partial) {
        // 前两道已填，点第三道让它高亮；已用的 C / A 应该变淡。
        onNodeWithText("一共多少钱？").performClick()
    }

    @Test
    fun checked() = capture("pool_checked", correct, StepPhase.Checked, result)

    @Test
    fun 点回答后自动跳到下一道空问句_重复使用回答会从原问句移走() {
        System.setProperty("skiko.data.path", "build/skiko")
        runDesktopComposeUiTest(width = PHONE_WIDTH_PX, height = PHONE_HEIGHT_PX) {
            val response = mutableStateOf<MatchResponse?>(null)
            setContent {
                PhoneFrame {
                    ETheme(strings = Strings("id", listOf(MatchStrings)), motion = MotionLevel.Off) {
                        Preview(response.value) { raw -> response.value = raw as? MatchResponse }
                    }
                }
            }

            // 默认选中第一道：点回答填入 q1，填完自动选中下一道 q2。
            onNodeWithText("给我一杯热茶吧。").performClick()
            assertEquals(listOf("C", null, null), response.value?.blanks)
            onNodeWithText("很好吃，就是有点儿贵。").performClick()
            assertEquals(listOf("C", "A", null), response.value?.blanks)

            // 自动选中 q3：填入 E；再点 q1 并点 E，E 从 q3 移到 q1。
            onNodeWithText("五十八块。").performClick()
            assertEquals(listOf("C", "A", "E"), response.value?.blanks)
            onNodeWithText("你想喝什么？").performClick()
            onNodeWithText("五十八块。").performClick()
            assertEquals(listOf("E", "A", null), response.value?.blanks)

            // 点 q1 槽里的字母 E 清空（槽自带的无障碍点击说明，避免点到下面的回答卡）。
            onAllNodesWithContentDescription(MatchStrings.id.getValue("match.pool.clear_answer"))[0].performClick()
            assertEquals(listOf(null, "A", null), response.value?.blanks)
        }
    }
}
