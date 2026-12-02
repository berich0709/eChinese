package com.echinese.feature.learn.lesson

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.runDesktopComposeUiTest
import com.echinese.feature.learn.LearnStrings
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
import com.echinese.core.model.Langs
import com.echinese.core.model.LocalizedText
import com.echinese.core.model.play.ScoringSpec
import com.echinese.core.model.play.StemBlock
import com.echinese.core.model.play.Step
import com.echinese.core.model.score.ScoreResult
import com.echinese.engine.lesson.LessonAnswer
import com.echinese.engine.lesson.LessonState
import com.echinese.engine.lesson.LessonStrings
import com.echinese.engine.lesson.ui.done.LearnedPoint
import com.echinese.engine.lesson.ui.done.LessonDoneScreen
import com.echinese.engine.lesson.ui.done.LessonDoneStrings
import com.echinese.engine.step.api.Resolution
import com.echinese.engine.step.api.StemRenderer
import com.echinese.engine.step.api.StepCatalog
import com.echinese.engine.step.api.StepHost
import com.echinese.engine.step.api.StepPhase
import com.echinese.engine.step.api.StepPlugin
import com.echinese.engine.step.api.StepUiState
import com.echinese.engine.step.stem.builtInStems
import io.github.takahirom.roborazzi.captureRoboImage
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlin.test.Test
import kotlin.test.assertTrue

/** 截图用的单选插件：作答是选项 id，answerText 把 id 换成选项文字。 */
private object ShotChoice : StepPlugin<Unit, String> {
    override val type = "single_choice"
    override val answerable = true

    override fun decode(payload: JsonObject) = Unit

    override fun encodeResponse(response: String): JsonObject =
        JsonObject(mapOf("answer" to JsonPrimitive(response)))

    override fun decodeResponse(json: JsonObject): String =
        (json["answer"] as? JsonPrimitive)?.content.orEmpty()

    override fun answerText(payload: Unit, expected: JsonElement): String? =
        when ((expected as? JsonPrimitive)?.content) {
            "a" -> "菜单 càidān"
            "b" -> "点菜 diǎncài"
            "c" -> "服务员 fúwùyuán"
            else -> null
        }

    @Composable
    override fun Content(payload: Unit, state: StepUiState<String>, host: StepHost) {}
}

/** 截图用的题干块：把 data.text 画成题干。 */
private object ShotStem : StemRenderer {
    override val type = "text"

    @Composable
    override fun Render(block: StemBlock, host: StepHost) {
        val text = (block.data["text"] as? JsonPrimitive)?.content ?: return
        EText(text, style = TextStyles.Question, color = LocalTokens.current.colors.ink)
    }
}

/**
 * B-6 截图 lesson_done_sheet：完成页「学会了」下方的答题纸 + 点开第 2 题（答错）的底部面板。
 * 面板里是题干、你的答案、正确答案、听力重听位和「去错题本」。
 */
@OptIn(ExperimentalTestApi::class)
class LessonDoneSheetShotTest {
    private fun localized(text: String) = LocalizedText.of(Langs.ID to text, Langs.EN to text, Langs.ZH to text)

    private fun question(id: String, text: String, answer: String) = Step(
        id = id,
        type = "single_choice",
        instruction = localized("Pilih jawaban yang benar"),
        stem = listOf(StemBlock("text", JsonObject(mapOf("text" to JsonPrimitive(text))))),
        scoring = ScoringSpec("exact", JsonObject(mapOf("answer" to JsonPrimitive(answer)))),
    )

    /** 听力题：题干是音频块，答题纸面板里可以直接重听。 */
    private fun listeningQuestion(id: String, audio: String, answer: String) = Step(
        id = id,
        type = "single_choice",
        instruction = localized("Pilih kata yang Anda dengar"),
        stem = listOf(
            StemBlock(
                "audio",
                JsonObject(
                    mapOf(
                        "audio" to JsonObject(mapOf("url" to JsonPrimitive(audio))),
                        "slow" to JsonPrimitive(true),
                    ),
                ),
            ),
        ),
        scoring = ScoringSpec("exact", JsonObject(mapOf("answer" to JsonPrimitive(answer)))),
    )

    private fun answer(id: String, response: String, correct: Boolean) = LessonAnswer(
        stepId = id,
        response = JsonObject(mapOf("answer" to JsonPrimitive(response))),
        result = ScoreResult.Graded(
            score = if (correct) 1.0 else 0.0,
            detail = JsonObject(mapOf("expected" to JsonPrimitive("b"))),
        ),
    )

    private fun steps() = listOf(
        question("q1", "我要一份炒饭。", "b"),
        listeningQuestion("q2", "tts:您要点什么？", "b"),
        question("q3", "米饭多少钱？", "a"),
        question("q4", "请给我菜单。", "c"),
        Step(id = "card", type = "word_card"),
    )

    private fun answers() = listOf(
        answer("q1", response = "b", correct = true),
        answer("q2", response = "a", correct = false),
        LessonAnswer(stepId = "q4", response = null, result = null, skipped = true),
    )

    private fun doneState() = LessonState(
        lessonId = "L-3-05",
        index = 5,
        total = 6,
        resolution = Resolution.Unsupported(Step(id = "done", type = "word_card"), "shot"),
        phase = StepPhase.Checked,
        answered = 2,
        correct = 1,
        wrongStepIds = listOf("q2"),
        answers = answers(),
        finished = true,
        startedAtMs = 0,
        finishedAtMs = 14 * 60 * 1000L,
    )

    private fun learnedPoints(): List<LearnedPoint> =
        listOf("菜单", "点菜", "要", "来", "辣")
            .mapIndexed { index, hanzi -> LearnedPoint(id = "W-$index", hanzi = hanzi) }

    @Composable
    private fun ShotScreen(catalog: StepCatalog, cells: List<AnswerSheetCell>) {
        var open by remember { mutableStateOf<AnswerSheetCell?>(null) }
        Box(Modifier.fillMaxSize()) {
            LessonDoneScreen(
                state = doneState(),
                streakDays = 6,
                isGuest = false,
                motion = MotionLevel.Off,
                onContinue = {},
                onSignUp = {},
                learnedPoints = learnedPoints(),
                lessonOrder = 5,
                lessonTitle = "Memesan makanan",
                answerSheet = { AnswerSheetCard(cells = cells, onOpen = { open = it }) },
            )
            open?.let { cell ->
                AnswerSheetPanel(
                    cell = cell,
                    catalog = catalog,
                    audio = null,
                    onDismiss = { open = null },
                    onGoMistakes = {},
                )
            }
        }
    }

    @Test
    fun lessonDoneSheet() {
        System.setProperty("skiko.data.path", "build/skiko")
        val strings = Strings(Langs.ID, listOf(LessonStrings, LessonDoneStrings, LearnStrings, DesignStrings))
        val catalog = StepCatalog(listOf(ShotChoice), builtInStems() + listOf(ShotStem), emptyList())
        val cells = answerSheetCells(steps(), answers(), catalog)
        runDesktopComposeUiTest(width = PHONE_WIDTH_PX, height = PHONE_HEIGHT_PX) {
            setContent {
                PhoneFrame {
                    ETheme(strings = strings, motion = MotionLevel.Off) {
                        ShotScreen(catalog = catalog, cells = cells)
                    }
                }
            }
            waitForIdle()
            assertTrue(
                onAllNodesWithText(strings["learn.answer_sheet.title"]).fetchSemanticsNodes().isNotEmpty(),
                "完成页有答题纸",
            )
            onNodeWithTag(AnswerSheetTags.cell(2)).performClick()
            waitForIdle()
            assertTrue(
                onAllNodesWithText(strings["learn.answer_sheet.correct_answer"]).fetchSemanticsNodes().isNotEmpty(),
                "面板里显示正确答案",
            )
            assertTrue(
                onAllNodesWithText(strings["learn.answer_sheet.go_mistakes"].uppercase())
                    .fetchSemanticsNodes().isNotEmpty(),
                "面板底部是「去错题本」",
            )
            onRoot().captureRoboImage("build/outputs/roborazzi/lesson_done_sheet.png")
        }
    }
}
