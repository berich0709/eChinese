package com.echinese.feature.exam.books

import androidx.compose.runtime.Composable
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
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
import com.echinese.feature.exam.ExamStrings
import com.echinese.feature.exam.prep.PrepStrings
import com.echinese.feature.exam.prep.fullPrepRepositories
import io.github.takahirom.roborazzi.captureRoboImage
import kotlinx.coroutines.runBlocking
import kotlin.test.Test

/**
 * B-7 模考模式选择截图：点开一套试卷先选「练习模式 / 正式模式」。
 * 练习模式可暂停、交卷前可以看提示；正式模式计时不停、不能暂停。
 */
@OptIn(ExperimentalTestApi::class)
class PaperModeShotTest {
    @Test
    fun paperMode() = runDesktopComposeUiTest(PHONE_WIDTH_PX, PHONE_HEIGHT_PX) {
        val repos = fullPrepRepositories()
        val spec = StudyRoomConfig.DEFAULT.books.first { it.id == PAPERS_BOOK_TYPE }
        val state = runBlocking { PapersBookModel(repos).load() }
        setContent {
            PhoneFrame {
                TestTheme {
                    PapersBookPage(book = spec, state = state, nav = FakeNav)
                }
            }
        }
        waitForIdle()
        onNodeWithText("Simulasi 1").performClick()
        waitForIdle()
        onNodeWithText("Pilih mode").assertExists()
        onNodeWithText("Mode latihan").assertExists()
        onNodeWithText("Mode resmi").assertExists()
        onNodeWithText("Bisa dijeda. Sebelum mengirim, Anda bisa melihat petunjuk.").assertExists()
        onNodeWithText("Waktu berjalan terus, tidak bisa dijeda.").assertExists()
        onRoot().captureRoboImage("build/outputs/roborazzi/paper_mode.png")
    }

    @Composable
    private fun TestTheme(content: @Composable () -> Unit) {
        ETheme(
            tokens = Skins.default,
            strings = Strings(Langs.ID, listOf(PrepStrings, BooksStrings, ExamStrings, DesignStrings)),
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
