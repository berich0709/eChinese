package com.echinese.engine.lesson

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.runDesktopComposeUiTest
import androidx.compose.ui.unit.dp
import com.echinese.core.data.api.DictionaryRepository
import com.echinese.core.data.mock.MockLearningRepository
import com.echinese.core.designsystem.components.text.EText
import com.echinese.core.designsystem.components.text.TextStyles
import com.echinese.core.designsystem.i18n.DesignStrings
import com.echinese.core.designsystem.i18n.Strings
import com.echinese.core.designsystem.motion.MotionLevel
import com.echinese.core.designsystem.preview.PHONE_HEIGHT_PX
import com.echinese.core.designsystem.preview.PHONE_WIDTH_PX
import com.echinese.core.designsystem.preview.PhoneFrame
import com.echinese.core.designsystem.theme.ETheme
import com.echinese.core.designsystem.tokens.LocalTokens
import com.echinese.core.model.LocalizedText
import com.echinese.core.model.content.DictEntry
import com.echinese.core.model.content.Lesson
import com.echinese.core.model.content.ScoringSpec
import com.echinese.core.model.content.Step
import com.echinese.core.platform.fake.FakeAudioPlayer
import com.echinese.core.platform.fake.FakeClock
import com.echinese.core.platform.fake.FakeRecorder
import com.echinese.engine.lesson.ui.LessonScreen
import com.echinese.engine.scoring.api.ScoringEngine
import com.echinese.engine.scoring.rules.builtInRules
import com.echinese.engine.step.api.OptionVisual
import com.echinese.engine.step.api.StepCatalog
import com.echinese.engine.step.api.StepHost
import com.echinese.engine.step.api.StepPhase
import com.echinese.engine.step.api.StepPlugin
import com.echinese.engine.step.api.StepUiState
import com.echinese.engine.step.kit.OptionCard
import io.github.takahirom.roborazzi.captureRoboImage
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import kotlin.test.Test

/** 截图用的假单选插件：只渲染选项，判分与反馈由引擎负责。 */
private object ExitShotChoice : StepPlugin<Unit, String> {
    override val type = "exit_shot_choice"
    override val answerable = true

    override fun decode(payload: JsonObject) = Unit
    override fun encodeResponse(response: String) = JsonObject(mapOf("answer" to JsonPrimitive(response)))
    override fun decodeResponse(json: JsonObject) = (json["answer"] as JsonPrimitive).content

    @Composable
    override fun Content(payload: Unit, state: StepUiState<String>, host: StepHost) {
        val t = LocalTokens.current
        val options = listOf("米饭", "菜单", "服务员", "茶")
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            options.chunked(2).forEach { row ->
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    row.forEach { text ->
                        OptionCard(
                            visual = if (text == state.response) OptionVisual.Selected else OptionVisual.Normal,
                            modifier = Modifier.weight(1f),
                            onClick = { if (state.phase == StepPhase.Answering) host.onResponse(text) },
                        ) {
                            Box(
                                Modifier.fillMaxWidth().padding(vertical = 18.dp),
                                contentAlignment = Alignment.Center,
                            ) {
                                EText(text, style = TextStyles.HanziM, color = t.colors.ink)
                            }
                        }
                    }
                    if (row.size == 1) Spacer(Modifier.weight(1f))
                }
            }
        }
    }
}

private object ExitShotDictionary : DictionaryRepository {
    override suspend fun lookup(char: String): DictEntry? = null
}

/** E-06 截图：lesson_exit_sheet —— 点课时页关闭按钮弹出的退出确认面板。 */
@OptIn(ExperimentalTestApi::class)
class LessonExitShotTest {
    private val catalog = StepCatalog(listOf(ExitShotChoice), emptyList(), emptyList())

    private fun session() = LessonSession(
        lesson = Lesson(
            id = "ls-e06-shot",
            steps = listOf(
                Step(
                    id = "1",
                    type = ExitShotChoice.type,
                    scoring = ScoringSpec("exact", buildJsonObject { put("answer", "菜单") }),
                    kind = "reading",
                    instruction = LocalizedText.of("id" to "Pilih kata yang cocok"),
                ),
            ),
        ),
        catalog = catalog,
        scoring = ScoringEngine(builtInRules()),
        learning = MockLearningRepository(),
        clock = FakeClock(),
        scope = CoroutineScope(Dispatchers.Unconfined),
    )

    private fun host(session: LessonSession) = LessonHost(
        session = session,
        catalog = catalog,
        dictionary = ExitShotDictionary,
        explainLang = "id",
        motion = MotionLevel.Off,
        audio = FakeAudioPlayer(),
        recorder = FakeRecorder(),
        pinyinDisplay = "all",
    )

    @Test
    fun lessonExitSheet() {
        System.setProperty("skiko.data.path", "build/skiko")
        val session = session()
        val host = host(session)
        runDesktopComposeUiTest(width = PHONE_WIDTH_PX, height = PHONE_HEIGHT_PX) {
            setContent {
                PhoneFrame {
                    ETheme(
                        strings = Strings("id", listOf(LessonStrings, DesignStrings)),
                        motion = MotionLevel.Off,
                    ) {
                        LessonScreen(session, catalog, host, onClose = {}, onFinished = {})
                    }
                }
            }
            waitForIdle()
            onNodeWithContentDescription("Tutup").performClick()
            waitForIdle()
            onRoot().captureRoboImage("build/outputs/roborazzi/lesson_exit_sheet.png")
        }
    }
}
