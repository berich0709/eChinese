package com.echinese.feature.practice.studyroom

import androidx.compose.runtime.Composable
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.hasScrollAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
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
import com.echinese.core.platform.fake.FakeClock
import com.echinese.feature.practice.points.POINTS_JAKARTA
import com.echinese.feature.practice.points.POINTS_NOW
import com.echinese.feature.practice.points.PointDetailModel
import com.echinese.feature.practice.points.PointDetailScreen
import com.echinese.feature.practice.points.PointsStrings
import com.echinese.feature.practice.points.fullPointsRepositories
import io.github.takahirom.roborazzi.captureRoboImage
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlin.test.Test

/**
 * B-7 书房细节截图（产品设计 v1，docs/sop/19 第 05 节；竞品借鉴 sop/21 第 02 节）：
 * - studyroom_book_mistakes_bytype：错题本按题型——题型分组标题 + 待复习 / 已复习标签 + 底部「练这些 · 3」；
 * - studyroom_book_syllabus_topics：考纲词汇按主题——「Makan 0/1」「Belanja 0/2」「Lainnya 1/2」，
 *   书名头下的级别扉页「约 973 词 · 81 个语法点 + 能做什么」；
 * - hanzi_trace：字「口」的书写卡切到描红——笔顺 / 描红 / 默写三步 + 灰色模板田字格。
 * 数据用本模块的假仓库（HSK 3 考级学员）与 V-14 的字详情数据，不联网。
 */
@OptIn(ExperimentalTestApi::class)
class B7StudyRoomShotTest {
    @Test
    fun studyroomBookMistakesByType() = runDesktopComposeUiTest(PHONE_WIDTH_PX, PHONE_HEIGHT_PX) {
        val repos = studyRoomRepositories(states = studyRoomReviewedStates(), qtypes = studyRoomQtypes())
        val model = MistakesBookModel(repos)
        model.selectChapter(MistakesChapter.Qtype)
        val state = runBlocking { model.state.first { it.loaded && it.chapter == MistakesChapter.Qtype } }
        val spec = StudyRoomConfig.DEFAULT.books.first { it.id == MISTAKES_BOOK_ID }
        setContent {
            PhoneFrame {
                TestTheme {
                    MistakesBookPage(book = spec, state = state, nav = FakeNav)
                }
            }
        }
        waitForIdle()
        onNodeWithText("Per tipe soal").assertExists()
        onNodeWithText("Mendengarkan").assertExists()
        onAllNodesWithText("Perlu diulang").assertCountEquals(3)
        onAllNodesWithText("Sudah diulang").assertCountEquals(1)
        onNodeWithText("LATIHAN · 3").assertExists()
        onRoot().captureRoboImage("build/outputs/roborazzi/studyroom_book_mistakes_bytype.png")
    }

    @Test
    fun studyroomBookSyllabusTopics() = runDesktopComposeUiTest(PHONE_WIDTH_PX, PHONE_HEIGHT_PX) {
        val repos = studyRoomRepositories()
        val spec = StudyRoomConfig.DEFAULT.books.first { it.id == SYLLABUS_BOOK_ID }
        val model = SyllabusBookModel(repos, spec)
        model.selectGroup(SyllabusGroup.Topic)
        val state = runBlocking { model.state.first { it.loaded && it.group == SyllabusGroup.Topic } }
        setContent {
            PhoneFrame {
                TestTheme {
                    SyllabusBookPage(
                        book = spec,
                        state = state,
                        nav = FakeNav,
                        onChapter = {},
                        onPractice = {},
                        onGroup = {},
                    )
                }
            }
        }
        waitForIdle()
        onNodeWithText("Per topik").assertExists()
        onNodeWithText("Makan").assertExists()
        onNodeWithText("Belanja").assertExists()
        onNodeWithText("Lainnya").assertExists()
        onNodeWithText("0/1").assertExists()
        onNodeWithText("1/2").assertExists()
        onNodeWithText("Sekitar 973 kata · 81 poin tata bahasa").assertExists()
        onNodeWithText("Urusan sehari-hari: bank, dokter, transportasi.").assertExists()
        onRoot().captureRoboImage("build/outputs/roborazzi/studyroom_book_syllabus_topics.png")
    }

    @Test
    fun hanziTrace() = runDesktopComposeUiTest(PHONE_WIDTH_PX, PHONE_HEIGHT_PX) {
        val state = runBlocking {
            PointDetailModel(fullPointsRepositories(), "C-6", FakeClock(POINTS_NOW), POINTS_JAKARTA)
                .state
                .first()
        }
        setContent {
            PhoneFrame {
                ETheme(
                    tokens = Skins.default,
                    strings = Strings(Langs.ID, listOf(PointsStrings, DesignStrings)),
                    motion = MotionLevel.Off,
                ) {
                    PointDetailScreen(
                        state = state,
                        onBack = {},
                        onFavorite = {},
                        onFamiliar = {},
                        onPlay = {},
                        onPoint = {},
                        onLesson = { _, _ -> },
                    )
                }
            }
        }
        waitForIdle()
        onNode(hasScrollAction()).performScrollToNode(hasText("Tebalkan"))
        onNodeWithText("Tebalkan").performClick()
        waitForIdle()
        onNodeWithText("Tebalkan di atas garis abu-abu.").assertExists()
        onNodeWithText("Tulis").assertExists()
        onRoot().captureRoboImage("build/outputs/roborazzi/hanzi_trace.png")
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
