package com.echinese.feature.profile

import androidx.compose.runtime.Composable
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.runDesktopComposeUiTest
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
import kotlinx.coroutines.runBlocking
import kotlin.test.Test

/** M-01 截图：我的 Tab 与界面语言选择面板。 */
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
                    onSkinSelected = {},
                    onSignOut = {},
                )
            }
        }
    }

    @Test
    fun meTab() = runDesktopComposeUiTest(PHONE_WIDTH_PX, PHONE_HEIGHT_PX) {
        val state = state()
        setContent { content(state) }
        waitForIdle()
        onRoot().captureRoboImage("build/outputs/roborazzi/me_tab.png")
    }

    @Test
    fun meLanguageSheet() = runDesktopComposeUiTest(PHONE_WIDTH_PX, PHONE_HEIGHT_PX) {
        val state = state()
        setContent { content(state) }
        onNodeWithText("Bahasa aplikasi").performClick()
        waitForIdle()
        onRoot().captureRoboImage("build/outputs/roborazzi/me_language_sheet.png")
    }

    private companion object {
        /** Mock 用户的目标考试日 2027-03-12 附近的固定时间。 */
        const val NOW_MS = 1_795_576_800_000L
    }
}

private object NoopNavigator : Navigator {
    override fun go(route: Route) = Unit
    override fun back() = Unit
    override fun switchTab(tab: String) = Unit
}
