package com.echinese.feature.learn.home

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.hasScrollAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeUp
import androidx.compose.ui.test.runDesktopComposeUiTest
import com.echinese.core.data.api.ConfigRepository
import com.echinese.core.designsystem.i18n.DesignStrings
import com.echinese.core.designsystem.i18n.Strings
import com.echinese.core.designsystem.preview.PHONE_HEIGHT_PX
import com.echinese.core.designsystem.preview.PHONE_WIDTH_PX
import com.echinese.core.designsystem.preview.PhoneFrame
import com.echinese.core.designsystem.theme.ETheme
import com.echinese.core.designsystem.tokens.LocalTokens
import com.echinese.core.model.Langs
import com.echinese.core.model.config.AppConfig
import com.echinese.core.model.config.HomeModuleConfig
import com.echinese.core.model.config.SupportContact
import com.echinese.core.model.ext.Navigator
import com.echinese.core.model.route.Route
import com.echinese.core.platform.api.NoopLinks
import com.echinese.core.platform.fake.FakeClock
import com.echinese.feature.learn.study.FakeReviewItemSource
import com.echinese.feature.learn.study.StudyStrings
import com.echinese.feature.learn.study.StudyTab
import com.echinese.feature.learn.study.studyRepositories
import io.github.takahirom.roborazzi.captureRoboImage
import kotlinx.coroutines.flow.MutableStateFlow
import kotlin.test.Test

/**
 * Y-05 截图 home_ask_teacher：学习首页滚到末尾，显示「问老师」小卡（老师头像占位 + WhatsApp / LINE）。
 * 复用 V-10 的首页假数据（HSK 3、今天 12 分钟、第 4 课进行中），只替换 AppConfig 的 support 与首页模块。
 */
@OptIn(ExperimentalTestApi::class)
class AskTeacherShotTest {
    private object SilentNavigator : Navigator {
        override fun go(route: Route) = Unit
        override fun back() = Unit
        override fun switchTab(tab: String) = Unit
    }

    @Test
    fun homeAskTeacher() {
        System.setProperty("skiko.data.path", "build/skiko")
        val strings = Strings(Langs.ID, listOf(StudyStrings, AskTeacherStrings, DesignStrings))
        val repos = studyRepositories()
        val config = TestConfig(
            AppConfig(
                homeModules = listOf(HomeModuleConfig(ASK_TEACHER)),
                support = SupportContact(whatsapp = "+62 812-3456-7890", line = "@echinese"),
            ),
        )
        runDesktopComposeUiTest(PHONE_WIDTH_PX, PHONE_HEIGHT_PX) {
            setContent {
                PhoneFrame {
                    ETheme(strings = strings) {
                        Box(Modifier.fillMaxSize().background(LocalTokens.current.colors.bg)) {
                            val module = remember {
                                AskTeacherModule(config, NoopLinks, repos.account, repos.study)
                            }
                            val tab = remember {
                                StudyTab(repos, FakeClock(), FakeReviewItemSource(), listOf(module), config)
                            }
                            tab.Root(SilentNavigator)
                        }
                    }
                }
            }
            waitUntil(timeoutMillis = 10_000) {
                onAllNodesWithText(TODAY_TITLE).fetchSemanticsNodes().isNotEmpty()
            }
            onNode(hasScrollAction()).performScrollToNode(hasText(strings["learn.ask.title"]))
            // 再滑到列表底部，保证整张卡（含两个按钮）都在画面里，而不是只露出标题。
            onNode(hasScrollAction()).performTouchInput { swipeUp() }
            waitForIdle()
            waitUntil(timeoutMillis = 5_000) {
                onAllNodesWithText(strings["learn.ask.title"]).fetchSemanticsNodes().isNotEmpty()
            }
            onRoot().captureRoboImage("build/outputs/roborazzi/home_ask_teacher.png")
        }
    }

    private class TestConfig(config: AppConfig) : ConfigRepository {
        override val config = MutableStateFlow(config)
    }

    private companion object {
        const val ASK_TEACHER = "ask_teacher"

        /** V-10 首页今天卡的印尼语文案（StudyStrings.learn.study.today.title 填 12 分钟）。 */
        const val TODAY_TITLE = "Hari ini · 12 menit"
    }
}

