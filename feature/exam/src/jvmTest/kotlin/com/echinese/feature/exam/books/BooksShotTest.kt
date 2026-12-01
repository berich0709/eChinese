package com.echinese.feature.exam.books

import androidx.compose.runtime.Composable
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.onAllNodesWithText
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
import com.echinese.feature.exam.prep.PrepStrings
import com.echinese.feature.exam.prep.fullPrepRepositories
import io.github.takahirom.roborazzi.captureRoboImage
import kotlinx.coroutines.runBlocking
import kotlin.test.Test

/**
 * B-3 训练书截图（产品设计 v1，docs/sop/19 第 05 节）：
 * - studyroom_book_drills：题型专项——书名头 + 听 / 读 / 写章节 + 题型行（题数 · 正确率）、最弱题型朱红标记、
 *   底部「练这些 · 10」；截图切到「写」章节，能看到最弱的「看图写汉字」。
 * - studyroom_book_papers：模考——书名头下「预计 142 / 300 ›」+ 三套试卷（上次 138 分 · 85 分钟）、
 *   做过的卷有「报告」。
 * 数据用 V-15 的假仓库（HSK 3 考级学员），不联网。
 */
@OptIn(ExperimentalTestApi::class)
class BooksShotTest {
    @Test
    fun studyroomBookDrills() = runDesktopComposeUiTest(PHONE_WIDTH_PX, PHONE_HEIGHT_PX) {
        val repos = fullPrepRepositories()
        val spec = StudyRoomConfig.DEFAULT.books.first { it.id == DRILLS_BOOK_TYPE }
        val state = runBlocking { DrillsBookModel(repos).load() }
        setContent {
            PhoneFrame {
                TestTheme {
                    DrillsBookPage(book = spec, state = state, nav = FakeNav)
                }
            }
        }
        waitForIdle()
        onAllNodesWithText("Latihan tipe soal").assertCountEquals(1)
        // 小封面只显示书名首两字（Z-1）：Tipe soal → Ti。
        onNodeWithText("Ti").assertExists()
        onNodeWithText("Mendengar").assertExists()
        onNodeWithText("Menulis").performClick()
        waitForIdle()
        onNodeWithText("10 soal · 18%").assertExists()
        onNodeWithText("Paling lemah").assertExists()
        onNodeWithText("LATIHAN · 10").assertExists()
        onRoot().captureRoboImage("build/outputs/roborazzi/studyroom_book_drills.png")
    }

    @Test
    fun studyroomBookPapers() = runDesktopComposeUiTest(PHONE_WIDTH_PX, PHONE_HEIGHT_PX) {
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
        onAllNodesWithText("Ujian simulasi").assertCountEquals(1)
        // 小封面只显示书名首两字（Z-1）：Ujian → Uj。
        onNodeWithText("Uj").assertExists()
        onNodeWithText("Perkiraan 142 / 300").assertExists()
        onNodeWithText("3 set · tertinggi 138").assertExists()
        onNodeWithText("Terakhir 138 poin · 85 menit").assertExists()
        onAllNodesWithText("Laporan").assertCountEquals(1)
        onRoot().captureRoboImage("build/outputs/roborazzi/studyroom_book_papers.png")
    }

    @Composable
    private fun TestTheme(content: @Composable () -> Unit) {
        ETheme(
            tokens = Skins.default,
            strings = Strings(Langs.ID, listOf(PrepStrings, BooksStrings, DesignStrings)),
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
