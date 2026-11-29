package com.echinese.feature.practice.explore

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performMouseInput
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
import com.echinese.core.platform.fake.FakeAudioPlayer
import io.github.takahirom.roborazzi.captureRoboImage
import kotlin.test.Test
import kotlin.test.assertTrue

/**
 * RV-02 截图：
 * - explore_words：词汇主题组列表（4 组，每组已掌握 / 总数，页头 5 / 9）；
 * - explore_words_group：点开「Makan」后的词列表（辣 / 点菜）；
 * - explore_pinyin：拼音表切到声母分段（21 个声母格）；
 * - explore_hanzi：汉字按级别的字表（8 个 HSK 3 字，4 个已掌握）。
 * 数据用 [exploreRepositories] 的假仓库，不联网。
 */
@OptIn(ExperimentalTestApi::class)
class ExploreShotTest {
    private val strings = Strings(Langs.ID, listOf(ExploreStrings, DesignStrings))
    private val nav = object : Navigator {
        override fun go(route: Route) = Unit
        override fun back() = Unit
        override fun switchTab(tab: String) = Unit
    }

    @Test
    fun exploreWords() = capture("explore_words") {
        waitForText("Perkenalan diri")
        waitForText(strings.format("explore.progress", 5, 9))
        assertTrue(
            onAllNodesWithText(strings.format("explore.progress", 1, 2)).fetchSemanticsNodes().isNotEmpty(),
            "每个主题组显示已掌握 / 总数",
        )
    }

    @Test
    fun exploreWordsGroup() = capture("explore_words_group") {
        waitForText("Makan")
        onAllNodesWithText("Makan")[0].performClick()
        waitForText("辣")
        waitForText("pedas")
        assertTrue(
            onAllNodesWithText(strings.format("explore.progress", 1, 2)).fetchSemanticsNodes().isNotEmpty(),
            "词列表顶栏仍显示该组的掌握进度",
        )
    }

    @Test
    fun explorePinyin() = capture("explore_pinyin") {
        waitForText("Perkenalan diri")
        onAllNodesWithText(strings["explore.page.pinyin"])[0].performClick()
        waitForText(strings["explore.pinyin.tab.initial"])
        onAllNodesWithText(strings["explore.pinyin.tab.initial"])[0].performClick()
        waitForText("b")
        waitForText("zh")
    }

    @Test
    fun exploreHanzi() = capture("explore_hanzi") {
        waitForText("Perkenalan diri")
        onAllNodesWithText(strings["explore.page.hanzi"])[0].performClick()
        waitForText("名")
        waitForText("míng")
        waitForText(strings.format("explore.progress", 4, 8))
    }

    private fun capture(name: String, verify: ComposeUiTest.() -> Unit) = runDesktopComposeUiTest(
        PHONE_WIDTH_PX,
        PHONE_HEIGHT_PX,
    ) {
        setContent {
            PhoneFrame {
                ETheme(
                    tokens = Skins.byId("jade"),
                    strings = strings,
                    motion = MotionLevel.Off,
                ) {
                    ExploreTab(repos = exploreRepositories(), audio = FakeAudioPlayer()).Root(nav)
                }
            }
        }
        waitForIdle()
        verify()
        // 桌面测试里指针停在刚点过的位置上会留下 hover 底色，截图前先移开。
        onRoot().performMouseInput { moveTo(Offset(4f, 4f)) }
        waitForIdle()
        onRoot().captureRoboImage("build/outputs/roborazzi/$name.png")
    }

    private fun ComposeUiTest.waitForText(text: String) {
        waitUntil(timeoutMillis = 3_000) {
            onAllNodesWithText(text).fetchSemanticsNodes().isNotEmpty()
        }
    }
}
