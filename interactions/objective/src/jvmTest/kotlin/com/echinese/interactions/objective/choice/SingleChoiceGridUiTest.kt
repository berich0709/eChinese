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
import androidx.compose.ui.test.onNodeWithText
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
import com.echinese.engine.step.api.OptionRenderer
import com.echinese.engine.step.api.StepHost
import com.echinese.engine.step.api.StepMode
import com.echinese.engine.step.api.StepPhase
import com.echinese.engine.step.api.StepUiState
import com.echinese.engine.step.stem.TextOption
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import kotlin.test.Test
import kotlin.test.assertEquals

/**
 * XLG-FX-7：短词单选走三列网格（适配器与多选共用排版函数），点选仍上报选项 id。
 */
@OptIn(ExperimentalTestApi::class)
class SingleChoiceGridUiTest {
    private class Host(private val respond: (Any?) -> Unit) : StepHost {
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

    private fun option(id: String, text: String) = buildJsonObject {
        put("id", id)
        put("render", "text")
        put("text", text)
    }

    private val payload = SingleChoice.decode(
        buildJsonObject {
            put("layout", "grid3")
            put(
                "options",
                buildJsonArray {
                    add(option("a", "河"))
                    add(option("b", "海"))
                    add(option("c", "汤"))
                    add(option("d", "酒"))
                },
            )
        },
    )

    @Composable
    private fun Preview(response: String?, onResponse: (Any?) -> Unit) {
        val t = LocalTokens.current
        val host = remember { Host(onResponse) }
        Box(Modifier.fillMaxSize().background(t.colors.bg)) {
            Column(Modifier.fillMaxWidth().padding(horizontal = t.spacing.page, vertical = 64.dp)) {
                SingleChoice.Content(payload, StepUiState(response, StepPhase.Answering), host)
            }
        }
    }

    @Test
    fun 三列网格渲染全部选项并可点选() {
        System.setProperty("skiko.data.path", "build/skiko")
        runDesktopComposeUiTest(width = PHONE_WIDTH_PX, height = PHONE_HEIGHT_PX) {
            val calls = mutableListOf<Any?>()
            setContent {
                PhoneFrame {
                    ETheme(strings = Strings("id", emptyList()), motion = MotionLevel.Off) {
                        Preview(response = null, onResponse = { calls += it })
                    }
                }
            }
            listOf("河", "海", "汤", "酒").forEach { onNodeWithText(it).assertExists() }
            onNodeWithText("海").performClick()
            assertEquals(listOf<Any?>("b"), calls.toList())
        }
    }
}
