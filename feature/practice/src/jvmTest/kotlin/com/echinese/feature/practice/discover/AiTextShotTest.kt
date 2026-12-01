package com.echinese.feature.practice.discover

import androidx.compose.runtime.Composable
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.runDesktopComposeUiTest
import com.echinese.core.data.ai.MockReadingTexts
import com.echinese.core.designsystem.i18n.DesignStrings
import com.echinese.core.designsystem.i18n.Strings
import com.echinese.core.designsystem.motion.MotionLevel
import com.echinese.core.designsystem.preview.PHONE_HEIGHT_PX
import com.echinese.core.designsystem.preview.PHONE_WIDTH_PX
import com.echinese.core.designsystem.preview.PhoneFrame
import com.echinese.core.designsystem.theme.ETheme
import com.echinese.core.designsystem.tokens.Skins
import com.echinese.core.model.Langs
import com.echinese.core.model.ai.AiText
import io.github.takahirom.roborazzi.captureRoboImage
import kotlin.test.Test

/**
 * C-2 截图（产品设计 v1，docs/sop/19 第 06 节第 3 张图）：
 * - ai_text：课文页——AI / HSK / 学过的词 / 新词标签、宋体正文（新词金线）、朗读控制与读后题入口；
 * - ai_text_quiz：读后单选——进度、题干、选项、判对错反馈。
 * 数据用内置 HSK 3 课文，不联网。
 */
@OptIn(ExperimentalTestApi::class)
class AiTextShotTest {
    private val strings = Strings(Langs.ID, listOf(DiscoverStrings, DesignStrings))

    @Test
    fun aiText() = runDesktopComposeUiTest(PHONE_WIDTH_PX, PHONE_HEIGHT_PX) {
        val text = readingText()
        val state = AiTextUiState(
            loaded = true,
            text = text,
            level = 3,
            lang = Langs.ID,
            knownWords = KNOWN_WORDS,
        )
        setContent {
            PhoneFrame {
                ShotTheme {
                    AiTextScreen(
                        state = state,
                        onBack = {},
                        onSwap = {},
                        onUseFeatured = {},
                        onStartQuiz = {},
                        onTogglePinyin = {},
                        onToggleFollow = {},
                        onPlayAll = {},
                        onSentenceClick = {},
                        onSelectAnswer = {},
                        onNextQuestion = {},
                        onBackToReading = {},
                    )
                }
            }
        }
        waitForIdle()
        onNodeWithText(text.title).assertExists()
        onNodeWithText(strings.format("discover.text.known", text.knownWordCount)).assertExists()
        onNodeWithText(strings["discover.text.read_all"]).assertExists()
        onNodeWithText(strings["discover.text.start_quiz"].uppercase()).assertExists()
        onRoot().captureRoboImage("build/outputs/roborazzi/ai_text.png")
    }

    @Test
    fun aiTextQuiz() = runDesktopComposeUiTest(PHONE_WIDTH_PX, PHONE_HEIGHT_PX) {
        val text = readingText()
        val first = text.questions.first()
        val state = AiTextUiState(
            loaded = true,
            text = text,
            level = 3,
            lang = Langs.ID,
            knownWords = KNOWN_WORDS,
            stage = AiTextStage.Quiz,
            quiz = AiTextQuizState(
                index = 0,
                selected = first.answerIndex,
                revealed = true,
                correctCount = 1,
                answers = listOf(first.answerIndex),
            ),
        )
        setContent {
            PhoneFrame {
                ShotTheme {
                    AiTextScreen(
                        state = state,
                        onBack = {},
                        onSwap = {},
                        onUseFeatured = {},
                        onStartQuiz = {},
                        onTogglePinyin = {},
                        onToggleFollow = {},
                        onPlayAll = {},
                        onSentenceClick = {},
                        onSelectAnswer = {},
                        onNextQuestion = {},
                        onBackToReading = {},
                    )
                }
            }
        }
        waitForIdle()
        onNodeWithText(strings.format("discover.text.quiz.progress", 1, text.questions.size)).assertExists()
        onNodeWithText(first.prompt).assertExists()
        onNodeWithText(first.options[first.answerIndex]).assertExists()
        onNodeWithText(strings["discover.text.quiz.correct"]).assertExists()
        onRoot().captureRoboImage("build/outputs/roborazzi/ai_text_quiz.png")
    }

    /** HSK 3 课文；knownWords 全部是课文用词，标签显示真实交集数。 */
    private fun readingText(): AiText = MockReadingTexts.forLevel(3, Langs.ID, KNOWN_WORDS)

    @Composable
    private fun ShotTheme(content: @Composable () -> Unit) {
        ETheme(
            tokens = Skins.default,
            strings = strings,
            motion = MotionLevel.Off,
            content = content,
        )
    }

    private companion object {
        val KNOWN_WORDS = listOf(
            "安妮", "第一次", "去", "中国", "饭馆", "服务员", "问", "她", "要点", "什么",
            "看", "菜单", "说", "我", "一份", "炒饭", "不要", "太", "辣", "菜",
            "很快", "就", "来", "又", "好吃", "便宜", "开心", "吃",
        )
    }
}
