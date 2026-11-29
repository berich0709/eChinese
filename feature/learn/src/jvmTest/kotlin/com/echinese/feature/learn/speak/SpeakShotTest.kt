package com.echinese.feature.learn.speak

import androidx.compose.runtime.Composable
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
import com.echinese.core.model.course.PlayIds
import com.echinese.core.model.course.SectionKind
import com.echinese.core.model.ext.Navigator
import com.echinese.core.model.route.Route
import com.echinese.core.platform.fake.FakeClock
import io.github.takahirom.roborazzi.captureRoboImage
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * RV-03 截图与交互：
 * - speak_home：AI 陪练卡（自由对话 / 情景对话）+ 按话题分组的情景对话（HSK 3 三个话题）；
 * - 自由对话一期只弹「即将上线」；
 * - 点情景对话进课时播放器，播放 id 是这一课的 dialogue 环节。
 */
@OptIn(ExperimentalTestApi::class)
class SpeakShotTest {
    private val strings = Strings(Langs.ID, listOf(SpeakStrings, DesignStrings))

    private object SilentNavigator : Navigator {
        override fun go(route: Route) = Unit
        override fun back() = Unit
        override fun switchTab(tab: String) = Unit
    }

    @Test
    fun speakHome() = runDesktopComposeUiTest(PHONE_WIDTH_PX, PHONE_HEIGHT_PX) {
        setContent { SpeakPage(SilentNavigator) }
        waitForText(strings["speak.ai.title"])
        waitForText("Perkenalan diri")
        waitForText("Halo")
        waitForText(strings["speak.row.shadow"])
        assertTrue(
            onAllNodesWithText(strings.format("speak.topic.minutes", 12)).fetchSemanticsNodes().isNotEmpty(),
            "话题组显示对话总时长",
        )
        // 桌面测试里指针停在按钮上会留下 hover 底色，截图前先移开。
        onRoot().performMouseInput { moveTo(Offset(4f, 4f)) }
        waitForIdle()
        onRoot().captureRoboImage("build/outputs/roborazzi/speak_home.png")
    }

    @Test
    fun freeTalkShowsComingSoon() = runDesktopComposeUiTest(PHONE_WIDTH_PX, PHONE_HEIGHT_PX) {
        setContent { SpeakPage(SilentNavigator) }
        waitForText(strings["speak.ai.free"])

        onAllNodesWithText(strings["speak.ai.free"])[0].performClick()

        waitForText(strings["speak.ai.soon"])
    }

    @Test
    fun dialogueOpensLessonAtDialogueSection() = runDesktopComposeUiTest(PHONE_WIDTH_PX, PHONE_HEIGHT_PX) {
        val routes = mutableListOf<Route>()
        val navigator = object : Navigator {
            override fun go(route: Route) {
                routes += route
            }

            override fun back() = Unit
            override fun switchTab(tab: String) = Unit
        }
        setContent { SpeakPage(navigator) }
        waitForText("Halo")

        onAllNodesWithText("Halo")[0].performClick()

        assertEquals(
            Route.LessonRoute("hsk3", PlayIds.NODE, PlayIds.lesson("L-3-01", SectionKind.DIALOGUE)),
            routes.lastOrNull(),
        )
    }

    @Composable
    private fun SpeakPage(navigator: Navigator) {
        PhoneFrame {
            ETheme(
                tokens = Skins.byId("jade"),
                strings = strings,
                motion = MotionLevel.Off,
            ) {
                SpeakTab(repos = speakRepositories(), clock = FakeClock()).Root(navigator)
            }
        }
    }

    private fun ComposeUiTest.waitForText(text: String) {
        waitUntil(timeoutMillis = 3_000) {
            onAllNodesWithText(text).fetchSemanticsNodes().isNotEmpty()
        }
    }
}
