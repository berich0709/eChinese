package com.echinese.feature.learn.lesson

import androidx.compose.runtime.Composable
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.runDesktopComposeUiTest
import com.echinese.core.designsystem.components.text.EText
import com.echinese.core.designsystem.components.text.TextStyles
import com.echinese.core.designsystem.i18n.DesignStrings
import com.echinese.core.designsystem.i18n.Strings
import com.echinese.core.designsystem.motion.MotionLevel
import com.echinese.core.designsystem.preview.PHONE_HEIGHT_PX
import com.echinese.core.designsystem.preview.PHONE_WIDTH_PX
import com.echinese.core.designsystem.preview.PhoneFrame
import com.echinese.core.designsystem.theme.ETheme
import com.echinese.core.model.Langs
import com.echinese.core.model.LocalizedText
import com.echinese.core.model.account.UserSettings
import com.echinese.core.model.play.ScoringSpec
import com.echinese.core.model.play.StemBlock
import com.echinese.core.model.play.Step
import com.echinese.core.model.play.StepGroup
import com.echinese.core.platform.fake.FakeAudioPlayer
import com.echinese.engine.lesson.LessonState
import com.echinese.engine.lesson.LessonStrings
import com.echinese.engine.step.api.Resolution
import com.echinese.engine.step.api.StemRenderer
import com.echinese.engine.step.api.StepCatalog
import com.echinese.engine.step.api.StepHost
import com.echinese.engine.step.api.StepPhase
import com.echinese.engine.step.api.StepPlugin
import com.echinese.engine.step.api.StepUiState
import com.echinese.feature.learn.LearnStrings
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import kotlin.test.Test
import kotlin.test.assertTrue

/** 共享材料的测试题干块：只把内容文字画出来，验证回看时共享材料出现在题干上方。 */
private object GroupReviewStem : StemRenderer {
    override val type = "xlg_cc4_review_shared"

    @Composable
    override fun Render(block: StemBlock, host: StepHost) {
        val text = (block.data["text"] as? JsonPrimitive)?.content.orEmpty()
        EText(text, style = TextStyles.Body)
    }
}

private object GroupReviewChoice : StepPlugin<Unit, String> {
    override val type = "xlg_cc4_review_choice"
    override val answerable = true

    override fun decode(payload: JsonObject) = Unit
    override fun encodeResponse(response: String) = JsonObject(mapOf("answer" to JsonPrimitive(response)))
    override fun decodeResponse(json: JsonObject) = (json["answer"] as? JsonPrimitive)?.content.orEmpty()

    @Composable
    override fun Content(payload: Unit, state: StepUiState<String>, host: StepHost) = Unit
}

/** XLG-CC-4 ③b：完成页快照与答题纸回看题组小题时显示共享材料（在题干上方，面板一次只显示一题所以不重复）。 */
@OptIn(ExperimentalTestApi::class)
class LessonGroupReviewTest {
    private val strings = Strings(Langs.ID, listOf(LessonStrings, LearnStrings, DesignStrings))
    private val catalog = StepCatalog(listOf(GroupReviewChoice), listOf(GroupReviewStem), emptyList())
    private val sharedText = "Bersama: 今天星期六。"
    private val sharedTitle = "Materi bersama · Soal 1 / 2"

    private fun groupStep() = Step(
        id = "q_group",
        type = GroupReviewChoice.type,
        scoring = ScoringSpec("exact", JsonObject(mapOf("answer" to JsonPrimitive("a")))),
        instruction = LocalizedText.of("id" to "Pilih jawaban yang benar"),
        group = StepGroup(
            id = "gr_xlg_cc4",
            shared = listOf(StemBlock(type = GroupReviewStem.type, data = buildJsonObject { put("text", sharedText) })),
            index = 0,
            count = 2,
        ),
    )

    @Test
    fun 答题纸面板在题干上方显示题组共享材料() {
        val cell = AnswerSheetCell(number = 1, step = groupStep(), answer = null, mark = AnswerMark.Unanswered)
        runDesktopComposeUiTest(width = PHONE_WIDTH_PX, height = PHONE_HEIGHT_PX) {
            setContent {
                PhoneFrame {
                    ETheme(strings = strings, motion = MotionLevel.Off) {
                        AnswerSheetPanel(
                            cell = cell,
                            catalog = catalog,
                            audio = null,
                            onDismiss = {},
                            onGoMistakes = {},
                        )
                    }
                }
            }
            waitForIdle()
            assertTrue(
                onAllNodesWithText(sharedTitle).fetchSemanticsNodes().isNotEmpty(),
                "答题纸面板应显示共享材料标题",
            )
            assertTrue(
                onAllNodesWithText(sharedText).fetchSemanticsNodes().isNotEmpty(),
                "答题纸面板应显示共享材料内容",
            )
        }
    }

    @Test
    fun 完成页快照显示题组共享材料() {
        val step = groupStep()
        val state = LessonState(
            lessonId = "ls-xlg-cc4-review",
            index = 0,
            total = 1,
            resolution = Resolution.Playable(step, GroupReviewChoice, Unit, degraded = false),
            phase = StepPhase.Answering,
        )
        runDesktopComposeUiTest(width = PHONE_WIDTH_PX, height = PHONE_HEIGHT_PX) {
            setContent {
                PhoneFrame {
                    ETheme(strings = strings, motion = MotionLevel.Off) {
                        LessonSnapshot(
                            state = state,
                            catalog = catalog,
                            settings = UserSettings(),
                            audio = FakeAudioPlayer(),
                        )
                    }
                }
            }
            waitForIdle()
            assertTrue(
                onAllNodesWithText(sharedTitle).fetchSemanticsNodes().isNotEmpty(),
                "完成快照应显示共享材料标题",
            )
            assertTrue(
                onAllNodesWithText(sharedText).fetchSemanticsNodes().isNotEmpty(),
                "完成快照应显示共享材料内容",
            )
        }
    }
}
