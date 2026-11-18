package com.echinese.feature.practice.tools

import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.hasScrollAction
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performScrollToIndex
import androidx.compose.ui.test.runDesktopComposeUiTest
import com.echinese.core.designsystem.i18n.Strings
import com.echinese.core.designsystem.motion.MotionLevel
import com.echinese.core.designsystem.preview.PHONE_HEIGHT_PX
import com.echinese.core.designsystem.preview.PHONE_WIDTH_PX
import com.echinese.core.designsystem.preview.PhoneFrame
import com.echinese.core.designsystem.theme.ETheme
import com.echinese.core.model.Langs
import com.echinese.core.model.ext.Navigator
import com.echinese.core.model.route.Route
import com.echinese.feature.practice.PracticeScreen
import com.echinese.feature.practice.PracticeStrings
import com.echinese.feature.practice.PracticeUiState
import com.echinese.feature.practice.tools.pinyin.PinyinChartScreen
import com.echinese.feature.practice.tools.pinyin.PinyinChartUiState
import com.echinese.feature.practice.tools.pinyin.PinyinSection
import io.github.takahirom.roborazzi.captureRoboImage
import kotlin.test.Test

/**
 * X-02 截图：
 * - pinyin_chart：拼音表页的声母分段（标题、分段 Chip、21 个声母格子）；
 * - practice_tools：练习 Tab 滚到底部的「工具」分组（拼音表 / 定级测试两格）。
 * 动效关闭，格子直接显示终态。
 */
@OptIn(ExperimentalTestApi::class)
class PinyinChartShotTest {
    private val nav = object : Navigator {
        override fun go(route: Route) = Unit
        override fun back() = Unit
        override fun switchTab(tab: String) = Unit
    }

    @Test
    fun pinyinChart() = runDesktopComposeUiTest(PHONE_WIDTH_PX, PHONE_HEIGHT_PX) {
        setContent {
            PhoneFrame {
                ETheme(
                    strings = Strings(Langs.ID, listOf(ToolsStrings)),
                    motion = MotionLevel.Off,
                ) {
                    PinyinChartScreen(
                        state = PinyinChartUiState(section = PinyinSection.Initial),
                        onSection = {},
                        onPlay = {},
                        onHighlightEnd = {},
                        onBack = {},
                    )
                }
            }
        }
        waitForIdle()
        onRoot().captureRoboImage("build/outputs/roborazzi/pinyin_chart.png")
    }

    @Test
    fun practiceTools() = runDesktopComposeUiTest(PHONE_WIDTH_PX, PHONE_HEIGHT_PX) {
        setContent {
            PhoneFrame {
                ETheme(
                    strings = Strings(Langs.ID, listOf(PracticeStrings, ToolsStrings)),
                    motion = MotionLevel.Off,
                ) {
                    PracticeScreen(
                        state = PracticeUiState(dueToday = 14, wrongCount = 9, wordCount = 126),
                        nav = nav,
                    )
                }
            }
        }
        waitForIdle()
        // 工具分组是练习 Tab 的第 7 项（title / review / books / 三个专项行之后）。
        onNode(hasScrollAction()).performScrollToIndex(6)
        waitForIdle()
        onRoot().captureRoboImage("build/outputs/roborazzi/practice_tools.png")
    }
}
