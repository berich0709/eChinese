package com.echinese.feature.profile

import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performMouseInput
import androidx.compose.ui.test.runDesktopComposeUiTest
import com.echinese.core.data.api.Repositories
import com.echinese.core.data.mock.mockRepositories
import com.echinese.core.designsystem.i18n.DesignStrings
import com.echinese.core.designsystem.i18n.Strings
import com.echinese.core.designsystem.preview.PHONE_HEIGHT_PX
import com.echinese.core.designsystem.preview.PHONE_WIDTH_PX
import com.echinese.core.designsystem.preview.PhoneFrame
import com.echinese.core.designsystem.theme.ETheme
import com.echinese.core.designsystem.tokens.Skins
import com.echinese.core.model.Langs
import com.echinese.core.model.ext.Navigator
import com.echinese.core.model.route.Route
import com.echinese.core.platform.fake.FakeClock
import io.github.takahirom.roborazzi.captureRoboImage
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlin.test.Test

/** U-41 截图：我的 Tab 的设置区、语言二级菜单、拼音显示选项页。 */
@OptIn(ExperimentalTestApi::class)
class ProfileShotTest {
    private val clock = FakeClock(NOW_MS)

    private fun state(): ProfileUiState = runBlocking {
        ProfileModel(mockRepositories(clock)).state.first()
    }

    @Composable
    private fun content(state: ProfileUiState) {
        PhoneFrame {
            ETheme(
                tokens = Skins.byId("jade"),
                strings = Strings(Langs.ID, listOf(ProfileStrings, DesignStrings)),
            ) {
                ProfileScreen(
                    state = state,
                    nav = NoopNavigator,
                    onUiLangSelected = {},
                    onExplainLangSelected = {},
                    onPinyinDisplaySelected = {},
                    onSkinSelected = {},
                    onSignOut = {},
                )
            }
        }
    }

    @Test
    fun profileSettings() = runDesktopComposeUiTest(PHONE_WIDTH_PX, PHONE_HEIGHT_PX) {
        val state = state()
        setContent { content(state) }
        waitForIdle()
        onRoot().captureRoboImage("build/outputs/roborazzi/profile_settings.png")
    }

    @Test
    fun languageMenu() = runDesktopComposeUiTest(PHONE_WIDTH_PX, PHONE_HEIGHT_PX) {
        val state = state()
        setContent { content(state) }
        onNodeWithText("Bahasa").performClick()
        waitForIdle()
        // 把鼠标移出面板：桌面测试里指针停在行上会留下 hover 底色。
        onRoot().performMouseInput { moveTo(Offset(4f, 4f)) }
        waitForIdle()
        onRoot().captureRoboImage("build/outputs/roborazzi/language_menu.png")
    }

    @Test
    fun languagePinyinOptions() = runDesktopComposeUiTest(PHONE_WIDTH_PX, PHONE_HEIGHT_PX) {
        val state = state()
        setContent { content(state) }
        onNodeWithText("Bahasa").performClick()
        waitForIdle()
        onNodeWithText("Tampilan pinyin").performClick()
        waitForIdle()
        onRoot().performMouseInput { moveTo(Offset(4f, 4f)) }
        waitForIdle()
        onRoot().captureRoboImage("build/outputs/roborazzi/language_pinyin_options.png")
    }

    /** 换界面语言后面板文案立即跟着换；选拼音档位后回到菜单且当前值立即更新。 */
    @Test
    fun languageMenuFollowsSettings() = runDesktopComposeUiTest(PHONE_WIDTH_PX, PHONE_HEIGHT_PX) {
        val repos = mockRepositories(clock)
        val initial = runBlocking { ProfileModel(repos).state.first() }
        setContent { PhoneFrame { LiveProfile(repos, initial) } }
        waitForIdle()

        onNodeWithText("Bahasa").performClick()
        waitForIdle()
        onNodeWithText("Bahasa aplikasi").performClick()
        waitForIdle()
        onNodeWithText("English").performClick()
        waitUntil(timeoutMillis = 5_000) {
            onAllNodesWithText("App language").fetchSemanticsNodes().isNotEmpty()
        }
        onNodeWithText("Explanation language").assertExists()

        onNodeWithText("Pinyin display").performClick()
        waitForIdle()
        onNodeWithText("All").performClick()
        waitUntil(timeoutMillis = 5_000) {
            onAllNodesWithText("All").fetchSemanticsNodes().isNotEmpty()
        }
    }

    private companion object {
        /** Mock 用户的目标考试日 2027-03-12 附近的固定时间。 */
        const val NOW_MS = 1_795_576_800_000L
    }
}

/** 截图用真状态：界面语言来自设置流，切换后重新提供 LocalStrings，和 App 根的行为一致。 */
@Composable
private fun LiveProfile(repos: Repositories, initial: ProfileUiState) {
    val model = remember(repos) { ProfileModel(repos) }
    val state by model.state.collectAsState(initial)
    val scope = rememberCoroutineScope()
    ETheme(
        tokens = Skins.byId(state.skinId),
        strings = Strings(state.uiLang, listOf(ProfileStrings, DesignStrings)),
    ) {
        ProfileScreen(
            state = state,
            nav = NoopNavigator,
            onUiLangSelected = { lang -> scope.launch { model.selectUiLang(lang) } },
            onExplainLangSelected = { lang -> scope.launch { model.selectExplainLang(lang) } },
            onPinyinDisplaySelected = { value -> scope.launch { model.selectPinyinDisplay(value) } },
            onSkinSelected = { skinId -> scope.launch { model.selectSkin(skinId) } },
            onSignOut = {},
        )
    }
}

private object NoopNavigator : Navigator {
    override fun go(route: Route) = Unit
    override fun back() = Unit
    override fun switchTab(tab: String) = Unit
}
