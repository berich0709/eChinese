package com.echinese.feature.practice.discover

import androidx.compose.runtime.Composable
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.runDesktopComposeUiTest
import com.echinese.core.data.api.DictionaryRepository
import com.echinese.core.designsystem.i18n.DesignStrings
import com.echinese.core.designsystem.i18n.Strings
import com.echinese.core.designsystem.motion.MotionLevel
import com.echinese.core.designsystem.preview.PHONE_HEIGHT_PX
import com.echinese.core.designsystem.preview.PHONE_WIDTH_PX
import com.echinese.core.designsystem.preview.PhoneFrame
import com.echinese.core.designsystem.theme.ETheme
import com.echinese.core.model.Langs
import com.echinese.core.model.LocalizedText
import com.echinese.core.model.ai.AiMessage
import com.echinese.core.model.ai.AiRole
import com.echinese.core.model.play.DictEntry
import com.echinese.core.model.play.DictWord
import com.echinese.engine.step.stem.lookup.LookupStrings
import com.echinese.engine.step.stem.lookup.LookupTags
import io.github.takahirom.roborazzi.captureRoboImage
import kotlin.test.Test

/**
 * B-8 截图 ai_chat_lookup：AI 回复气泡里的汉字长按 → 现有查词面板（拼音、释义、组词、加入生词本）。
 * 数据用内存字典，不联网；长按的「菜」在气泡里的第 7 个字符。
 */
@OptIn(ExperimentalTestApi::class)
class AiChatLookupShotTest {
    private val strings = Strings(Langs.ID, listOf(DiscoverStrings, DesignStrings, LookupStrings))

    private val dictionary = object : DictionaryRepository {
        override suspend fun lookup(char: String): DictEntry? =
            if (char == "菜") {
                DictEntry(
                    char = char,
                    pinyin = "cài",
                    meaning = LocalizedText.of(
                        Langs.ID to "sayur; hidangan",
                        Langs.EN to "vegetable; dish",
                        Langs.ZH to "蔬菜；菜肴",
                    ),
                    words = listOf(
                        DictWord(
                            hanzi = "菜单",
                            pinyin = "càidān",
                            meaning = LocalizedText.of(
                                Langs.ID to "menu",
                                Langs.EN to "menu",
                                Langs.ZH to "菜单",
                            ),
                        ),
                    ),
                    pointId = "W-菜",
                )
            } else {
                null
            }
    }

    private val state = AiChatUiState(
        loaded = true,
        messages = listOf(
            AiChatMessageUi(
                message = AiMessage(
                    id = "a-1",
                    role = AiRole.Assistant,
                    text = "欢迎光临！这是菜单。您想吃什么？",
                    atMs = 1,
                ),
            ),
        ),
        lang = Langs.ID,
        level = 1,
    )

    @Test
    fun aiChatLookup() = runDesktopComposeUiTest(PHONE_WIDTH_PX, PHONE_HEIGHT_PX) {
        var favorited: String? = null
        setContent {
            PhoneFrame {
                ETheme(strings = strings, motion = MotionLevel.Off) {
                    AiChatScreen(
                        state = state,
                        onBack = {},
                        onDraftChange = {},
                        onSend = {},
                        dictionary = dictionary,
                        onFavorite = { pointId -> favorited = pointId },
                    )
                }
            }
        }
        waitForIdle()
        onNodeWithTag(LookupTextTags.char(7)).assertExists()
        onNodeWithTag(LookupTextTags.char(7)).performTouchInput { longClick() }
        waitUntil(timeoutMillis = 5_000) {
            onAllNodesWithTag(LookupTags.Panel).fetchSemanticsNodes().isNotEmpty()
        }
        waitForIdle()
        onNodeWithTag(LookupTags.Panel).assertExists()
        onNodeWithText("cài").assertExists()
        onNodeWithText("sayur; hidangan").assertExists()
        onRoot().captureRoboImage("build/outputs/roborazzi/ai_chat_lookup.png")

        // 长按面板「加入生词本」直接写学习仓库（不经过 StepHost 事件）。
        onNodeWithTag(LookupTags.AddWord).performClick()
        waitUntil(timeoutMillis = 5_000) { favorited == "W-菜" }
    }
}
