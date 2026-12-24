package com.echinese.feature.account.onboarding

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.runDesktopComposeUiTest
import com.echinese.core.data.api.SettingsRepository
import com.echinese.core.data.settings.MemoryOnboardingStore
import com.echinese.core.designsystem.i18n.DesignStrings
import com.echinese.core.designsystem.i18n.Strings
import com.echinese.feature.account.login.AccountStrings
import com.echinese.core.designsystem.preview.PHONE_HEIGHT_PX
import com.echinese.core.designsystem.preview.PHONE_WIDTH_PX
import com.echinese.core.designsystem.preview.PhoneFrame
import com.echinese.core.designsystem.theme.ETheme
import com.echinese.core.model.LangCode
import com.echinese.core.model.Langs
import com.echinese.core.model.account.UserSettings
import com.echinese.core.model.ext.Navigator
import com.echinese.core.model.route.Route
import io.github.takahirom.roborazzi.captureRoboImage
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** O-01 欢迎页截图：印尼语 / 英语 / 中文（选中即刷新）。 */
@OptIn(ExperimentalTestApi::class)
class WelcomeShotTest {
    private fun run(name: String, lang: LangCode) = runDesktopComposeUiTest(PHONE_WIDTH_PX, PHONE_HEIGHT_PX) {
        setContent {
            PhoneFrame {
                ETheme(strings = Strings(lang, listOf(OnboardingStrings, DesignStrings))) {
                    WelcomeScreen(selectedLang = lang, onSelectLang = {}, onStart = {})
                }
            }
        }
        waitForIdle()
        onRoot().captureRoboImage("build/outputs/roborazzi/$name.png")
    }

    @Test
    fun welcome() = run("welcome", Langs.ID)

    @Test
    fun welcomeEn() = run("welcome_en", Langs.EN)

    @Test
    fun welcomeZh() = run("welcome_zh", Langs.ZH)
}

/** O-01：欢迎页选语言立即写 uiLang 并刷新；开始写 onboarding/done 后直接进 3 目的引导。 */
@OptIn(ExperimentalTestApi::class)
class WelcomeEntryTest {
    @Test
    fun 选语言立即写设置并刷新文案然后开始进学习目的引导() = runDesktopComposeUiTest(PHONE_WIDTH_PX, PHONE_HEIGHT_PX) {
        val settings = FakeSettingsRepository()
        val onboarding = MemoryOnboardingStore()
        val nav = RecordingNavigator()

        setContent {
            PhoneFrame {
                val current by settings.settings.collectAsState()
                ETheme(strings = Strings(current.uiLang, listOf(OnboardingStrings, DesignStrings))) {
                    CompositionLocalProvider(LocalOnboardingStore provides onboarding) {
                        WelcomeEntry(settings).Content(Route.WelcomeRoute, nav)
                    }
                }
            }
        }
        waitForIdle()
        assertTrue(onAllNodesWithText("MULAI BELAJAR").fetchSemanticsNodes().isNotEmpty())

        onAllNodesWithText("English")[0].performClick()
        waitUntil(timeoutMillis = 3_000) { settings.settings.value.uiLang == Langs.EN }
        waitForIdle()
        assertEquals(Langs.EN, settings.settings.value.uiLang)
        assertTrue(onAllNodesWithText("APP LANGUAGE").fetchSemanticsNodes().isNotEmpty())

        onAllNodesWithText("START LEARNING")[0].performClick()
        waitUntil(timeoutMillis = 3_000) { onboarding.done.value && nav.routes.isNotEmpty() }
        assertTrue(onboarding.done.value)
        assertEquals(Route.LoginRoute("start"), nav.routes.last())
    }

    @Test
    fun 云端模式下欢迎页开始进入注册优先页且支持免登录选人群() = runDesktopComposeUiTest(PHONE_WIDTH_PX, PHONE_HEIGHT_PX) {
        val settings = FakeSettingsRepository(UserSettings(uiLang = Langs.ZH))
        val onboarding = MemoryOnboardingStore()
        val nav = RecordingNavigator()

        setContent {
            PhoneFrame {
                val current by settings.settings.collectAsState()
                ETheme(strings = Strings(current.uiLang, listOf(OnboardingStrings, AccountStrings, DesignStrings))) {
                    CompositionLocalProvider(LocalOnboardingStore provides onboarding) {
                        WelcomeEntry(settings, cloudModeEnabled = true).Content(Route.WelcomeRoute, nav)
                    }
                }
            }
        }
        waitForIdle()
        onAllNodesWithText("开始学习")[0].performClick()
        waitUntil(timeoutMillis = 3_000) { onboarding.done.value && nav.routes.isNotEmpty() }
        assertEquals(Route.LoginRoute("register_first"), nav.routes.last())
    }
}

private class FakeSettingsRepository(initial: UserSettings = UserSettings()) : SettingsRepository {
    private val state = MutableStateFlow(initial)
    override val settings: StateFlow<UserSettings> = state

    override suspend fun update(transform: (UserSettings) -> UserSettings) {
        state.value = transform(state.value)
    }
}

private class RecordingNavigator : Navigator {
    val routes = mutableListOf<Route>()

    override fun go(route: Route) {
        routes += route
    }

    override fun back() = Unit

    override fun switchTab(tab: String) = Unit
}
