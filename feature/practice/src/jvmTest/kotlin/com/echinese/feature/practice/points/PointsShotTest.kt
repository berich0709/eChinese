package com.echinese.feature.practice.points

import androidx.compose.runtime.Composable
import androidx.compose.ui.test.DesktopComposeUiTest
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
import com.echinese.core.model.LocalizedText
import com.echinese.core.model.syllabus.PointKind
import com.echinese.core.platform.fake.FakeClock
import io.github.takahirom.roborazzi.captureRoboImage
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlin.test.Test

/**
 * V-14 / Z-01 截图：
 * - points_words：知识库词汇列表（全部）：碗 35%、杯 63%、菜单 80%、服务员 72%、一共 20%，底部「练这些（5）」；
 * - points_weak_filter：筛「薄弱」后只剩碗、一共，底部「练这些（2）」；
 * - points_favorites：收藏页跨级别（碗、语法、HSK 2 的「你好」），不显示「HSK 3」等级标签；
 * - point_word：碗的词条详情（拼音、量词、释义、例句、搭配、构成的字、复习、所属课）；
 * - point_grammar：语法点「因为……所以……」的详情（句型、讲解、印尼语对比、常错、例句）；
 * - point_detail_char：字「口」的详情（拼音、读写等级、笔顺卡、复习）。
 * 数据用 [fullPointsRepositories] 的假仓库，不联网。
 */
@OptIn(ExperimentalTestApi::class)
class PointsShotTest {
    @Test
    fun pointsWords() = capturePoints("points_words", status = null)

    @Test
    fun pointsWeakFilter() = capturePoints("points_weak_filter", status = PointStatus.Weak)

    @Test
    fun pointsFavorites() = capturePoints(
        name = "points_favorites",
        status = null,
        kind = FAVORITE_KIND,
    ) {
        // 收藏页跨级别：低级别收藏可见，且不显示目标级别的「HSK 3」等级标签。
        onNodeWithText(lowLevelWord().hanzi).assertExists()
        onNodeWithText("HSK 3").assertDoesNotExist()
    }

    @Test
    fun pointWord() = capturePoint("point_word", pointId = "W-1")

    @Test
    fun pointGrammar() = capturePoint("point_grammar", pointId = "G-1")

    /**
     * Z-09：字的笔顺卡（田字格 + 灰色模板 + 播放）。Motion Off 下点播放立即显示全部笔画，
     * 截图里是「口」的竖 → 横折 → 横。
     */
    @Test
    fun pointDetailChar() = capturePoint("point_detail_char", pointId = "C-6") {
        onNodeWithText("Urutan goresan").assertExists()
        onNodeWithText("Putar urutan goresan").performClick()
    }

    /**
     * B-8：界面英文、讲解印尼语。英文与印尼语的释义 / 例句译文不同，截图里必须显示印尼语那份；
     * 卡片标题等界面文案仍是英文。
     */
    @Test
    fun pointDetailExplainId() = capturePoint(
        name = "point_detail_explain_id",
        pointId = "W-1",
        uiLang = Langs.EN,
        explainLang = Langs.ID,
        localize = { state ->
            state.copy(
                meaning = LocalizedText.of(
                    Langs.ID to "mangkuk",
                    Langs.EN to "bowl",
                    Langs.ZH to "碗",
                ),
                examples = state.examples.map { example ->
                    example.copy(
                        translation = LocalizedText.of(
                            Langs.ID to "Saya mau semangkuk nasi.",
                            Langs.EN to "I want a bowl of rice.",
                            Langs.ZH to "我要一碗米饭。",
                        ),
                    )
                },
            )
        },
    ) {
        onNodeWithText("Meaning").assertExists()
        onNodeWithText("mangkuk").assertExists()
        onNodeWithText("bowl").assertDoesNotExist()
        onNodeWithText("Saya mau semangkuk nasi.").assertExists()
        onNodeWithText("I want a bowl of rice.").assertDoesNotExist()
    }

    private fun pointsState(status: PointStatus?, kind: String = PointKind.WORD): PointsUiState = runBlocking {
        val model = PointsModel(fullPointsRepositories(), 3, kind)
        status?.let(model::selectStatus)
        model.state.first()
    }

    private fun capturePoints(
        name: String,
        status: PointStatus?,
        kind: String = PointKind.WORD,
        verify: DesktopComposeUiTest.() -> Unit = {},
    ) = runDesktopComposeUiTest(PHONE_WIDTH_PX, PHONE_HEIGHT_PX) {
        val state = pointsState(status, kind)
        setContent {
            PhoneFrame {
                TestTheme {
                    PointsScreen(
                        state = state,
                        onBack = {},
                        onKind = {},
                        onStatus = {},
                        onLesson = {},
                        onPoint = {},
                        onPractice = {},
                    )
                }
            }
        }
        waitForIdle()
        verify()
        onRoot().captureRoboImage("build/outputs/roborazzi/$name.png")
    }

    private fun capturePoint(
        name: String,
        pointId: String,
        uiLang: String = Langs.ID,
        explainLang: String? = null,
        localize: (PointDetailUiState) -> PointDetailUiState = { it },
        verify: DesktopComposeUiTest.() -> Unit = {},
    ) = runDesktopComposeUiTest(PHONE_WIDTH_PX, PHONE_HEIGHT_PX) {
        val base = runBlocking {
            PointDetailModel(fullPointsRepositories(), pointId, FakeClock(POINTS_NOW), POINTS_JAKARTA)
                .state
                .first()
        }
        val state = localize(base)
        setContent {
            PhoneFrame {
                ETheme(
                    tokens = Skins.byId("jade"),
                    strings = Strings(uiLang, listOf(PointsStrings, DesignStrings)),
                    motion = MotionLevel.Off,
                    explainLang = explainLang,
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
        verify()
        // 截图前再等一次：verify 里可能点了播放按钮（如 point_detail_char），需要让状态生效。
        waitForIdle()
        onRoot().captureRoboImage("build/outputs/roborazzi/$name.png")
    }

    @Composable
    private fun TestTheme(content: @Composable () -> Unit) {
        ETheme(
            tokens = Skins.byId("jade"),
            strings = Strings(Langs.ID, listOf(PointsStrings, DesignStrings)),
            motion = MotionLevel.Off,
            content = content,
        )
    }
}
