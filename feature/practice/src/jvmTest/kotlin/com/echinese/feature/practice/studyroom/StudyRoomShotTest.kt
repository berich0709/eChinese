package com.echinese.feature.practice.studyroom

import androidx.compose.runtime.Composable
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.runDesktopComposeUiTest
import com.echinese.core.designsystem.i18n.DesignStrings
import com.echinese.core.designsystem.i18n.Strings
import com.echinese.core.designsystem.motion.MotionLevel
import com.echinese.core.designsystem.preview.PHONE_HEIGHT_PX
import com.echinese.core.designsystem.preview.PHONE_WIDTH_PX
import com.echinese.core.designsystem.preview.PhoneFrame
import com.echinese.core.designsystem.theme.ETheme
import com.echinese.core.designsystem.tokens.Skins
import com.echinese.core.model.Langs
import com.echinese.core.model.ext.Navigator
import com.echinese.core.model.route.Route
import com.echinese.core.model.studyroom.StudyRoomConfig
import com.echinese.core.platform.api.Clock
import io.github.takahirom.roborazzi.captureRoboImage
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlin.test.Test

/**
 * B-1 截图（产品设计 v1，docs/sop/19 第 05 节）：
 * - studyroom_home：书房首页——书桌「复习 3 题」+ 积累层三本书（错题本 3 道待重做 / 生词本 8 词 2 到期 / 收藏 3 条）；
 * - studyroom_book_words：生词本——HSK 3 章节 + 全部 / 没学 / 薄弱 / 已掌握 + 五行的课与四点掌握度；
 * - studyroom_book_mistakes：错题本——3 道待重做的错题，第 3 课学过 / 第 5 课会学。
 * 数据用 [studyRoomRepositories] 的假仓库（HSK 3 考级学员），不联网。
 */
@OptIn(ExperimentalTestApi::class)
class StudyRoomShotTest {
    @Test
    fun studyroomHome() = runDesktopComposeUiTest(PHONE_WIDTH_PX, PHONE_HEIGHT_PX) {
        val repos = studyRoomRepositories()
        val state = runBlocking {
            StudyRoomModel(repos, FakeReviewItems(), studyRoomBooks(repos)).state.first { it.loaded }
        }
        setContent {
            PhoneFrame {
                TestTheme {
                    StudyRoomScreen(state = state, onBook = {}, onDesk = {}, onToggleShelf = {})
                }
            }
        }
        waitForIdle()
        onNodeWithText("Pustaka").assertExists()
        onNodeWithText("Ulasan 3 soal").assertExists()
        onNodeWithText("Buku salah").assertExists()
        onNodeWithText("Buku kosakata").assertExists()
        onNodeWithText("Favorit").assertExists()
        onRoot().captureRoboImage("build/outputs/roborazzi/studyroom_home.png")
    }

    @Test
    fun studyroomBookWords() = runDesktopComposeUiTest(PHONE_WIDTH_PX, PHONE_HEIGHT_PX) {
        val repos = studyRoomRepositories()
        val clock = Clock { STUDYROOM_NOW }
        val state = runBlocking { WordsBookModel(repos, clock).state.first() }
        val spec = StudyRoomConfig.DEFAULT.books.first { it.id == WORDS_BOOK_ID }
        setContent {
            PhoneFrame {
                TestTheme {
                    WordsBookPage(book = spec, state = state, nav = FakeNav, onLevel = {}, onFilter = {})
                }
            }
        }
        waitForIdle()
        onAllNodesWithText("Buku kosakata").assertCountEquals(2)
        onNodeWithText("HSK 3").assertExists()
        onNodeWithText("Belum dipelajari").assertExists()
        onNodeWithText("Pelajaran 1 sudah dipelajari").assertExists()
        onNodeWithText("LATIHAN · 5").assertExists()
        onRoot().captureRoboImage("build/outputs/roborazzi/studyroom_book_words.png")
    }

    @Test
    fun studyroomBookMistakes() = runDesktopComposeUiTest(PHONE_WIDTH_PX, PHONE_HEIGHT_PX) {
        val repos = studyRoomRepositories()
        val state = runBlocking { MistakesBookModel(repos).state.first() }
        val spec = StudyRoomConfig.DEFAULT.books.first { it.id == MISTAKES_BOOK_ID }
        setContent {
            PhoneFrame {
                TestTheme {
                    MistakesBookPage(book = spec, state = state, nav = FakeNav)
                }
            }
        }
        waitForIdle()
        onAllNodesWithText("Buku salah").assertCountEquals(2)
        onNodeWithText("3 soal salah · 3 perlu diulang").assertExists()
        onNodeWithText("Pelajaran 3 sudah dipelajari").assertExists()
        onNodeWithText("Akan dipelajari di pelajaran 5").assertExists()
        onRoot().captureRoboImage("build/outputs/roborazzi/studyroom_book_mistakes.png")
    }

    @Composable
    private fun TestTheme(content: @Composable () -> Unit) {
        ETheme(
            tokens = Skins.default,
            strings = Strings(Langs.ID, listOf(StudyRoomStrings, DesignStrings)),
            motion = MotionLevel.Off,
            content = content,
        )
    }

    /** 截图只画页面，导航不落地。 */
    private object FakeNav : Navigator {
        override fun go(route: Route) = Unit
        override fun back() = Unit
        override fun switchTab(tab: String) = Unit
    }
}
