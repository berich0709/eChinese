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
import com.echinese.core.platform.fake.FakeAudioPlayer
import io.github.takahirom.roborazzi.captureRoboImage
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlin.test.Test

/**
 * B-2 资料书截图（产品设计 v1，docs/sop/19 第 05 节）：
 * - studyroom_book_syllabus：HSK 3 考纲——词汇章节 + 五行「第 n 课学过 / 会学」+ 四点掌握度 + 底部「练这些 · 5」；
 * - studyroom_book_dictionary：词典搜「cai」——顶部搜索框 + 跨级别结果（菜 / 菜单 / 点菜 / 汉字菜）；
 * - studyroom_book_pinyin：拼音表——书名头 + 声调 / 声母 / 韵母分段 + 四个声调格子，没有「练这些」。
 * 数据用 [studyRoomRepositories] 的假仓库（HSK 3 考级学员），不联网。
 */
@OptIn(ExperimentalTestApi::class)
class ReferenceBooksShotTest {
    @Test
    fun studyroomBookSyllabus() = runDesktopComposeUiTest(PHONE_WIDTH_PX, PHONE_HEIGHT_PX) {
        val repos = studyRoomRepositories()
        val spec = StudyRoomConfig.DEFAULT.books.first { it.id == SYLLABUS_BOOK_ID }
        val state = runBlocking { SyllabusBookModel(repos, spec).state.first { it.loaded } }
        setContent {
            PhoneFrame {
                TestTheme {
                    SyllabusBookPage(book = spec, state = state, nav = FakeNav, onChapter = {}, onPractice = {})
                }
            }
        }
        waitForIdle()
        onAllNodesWithText("Silabus HSK").assertCountEquals(1)
        onNodeWithText("Kosakata").assertExists()
        onNodeWithText("Poin 7 · dikuasai 1 · lemah 6").assertExists()
        onNodeWithText("cài · sayur").assertExists()
        onNodeWithText("Pelajaran 1 sudah dipelajari").assertExists()
        onNodeWithText("LATIHAN · 5").assertExists()
        onRoot().captureRoboImage("build/outputs/roborazzi/studyroom_book_syllabus.png")
    }

    @Test
    fun studyroomBookDictionary() = runDesktopComposeUiTest(PHONE_WIDTH_PX, PHONE_HEIGHT_PX) {
        val repos = studyRoomRepositories()
        val spec = StudyRoomConfig.DEFAULT.books.first { it.id == DICTIONARY_BOOK_ID }
        val model = DictionaryBookModel(repos)
        model.selectQuery("cai")
        val state = runBlocking { model.state.first { it.loaded } }
        setContent {
            PhoneFrame {
                TestTheme {
                    DictionaryBookPage(
                        book = spec,
                        state = state,
                        nav = FakeNav,
                        onQuery = {},
                        onLevel = {},
                        onPractice = {},
                    )
                }
            }
        }
        waitForIdle()
        onAllNodesWithText("Kamus").assertCountEquals(1)
        onNodeWithText("Kamus silabus · 9 kata").assertExists()
        onAllNodesWithText("菜").assertCountEquals(2)
        onNodeWithText("菜单").assertExists()
        onNodeWithText("点菜").assertExists()
        onNodeWithText("LATIHAN · 4").assertExists()
        onRoot().captureRoboImage("build/outputs/roborazzi/studyroom_book_dictionary.png")
    }

    @Test
    fun studyroomBookPinyin() = runDesktopComposeUiTest(PHONE_WIDTH_PX, PHONE_HEIGHT_PX) {
        val spec = StudyRoomConfig.DEFAULT.books.first { it.id == PINYIN_BOOK_ID }
        setContent {
            PhoneFrame {
                TestTheme {
                    PinyinBookPage(book = spec, audio = FakeAudioPlayer(), onBack = {})
                }
            }
        }
        waitForIdle()
        onAllNodesWithText("Tabel pinyin").assertCountEquals(1)
        onNodeWithText("Nada").assertExists()
        onNodeWithText("Inisial").assertExists()
        onNodeWithText("Final").assertExists()
        onNodeWithText("mā").assertExists()
        onAllNodesWithText("LATIHAN", substring = true).assertCountEquals(0)
        onRoot().captureRoboImage("build/outputs/roborazzi/studyroom_book_pinyin.png")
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
