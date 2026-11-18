package com.echinese.shell.nav

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.runDesktopComposeUiTest
import androidx.compose.ui.unit.dp
import com.echinese.core.designsystem.components.text.EText
import com.echinese.core.designsystem.components.text.TextStyles
import com.echinese.core.designsystem.i18n.StringTable
import com.echinese.core.designsystem.i18n.Strings
import com.echinese.core.designsystem.i18n.str
import com.echinese.core.designsystem.icons.EIcons
import com.echinese.core.designsystem.preview.PHONE_HEIGHT_PX
import com.echinese.core.designsystem.preview.PHONE_WIDTH_PX
import com.echinese.core.designsystem.preview.PhoneFrame
import com.echinese.core.designsystem.slot.ScreenEntry
import com.echinese.core.designsystem.slot.TabEntry
import com.echinese.core.designsystem.theme.ETheme
import com.echinese.core.designsystem.tokens.LocalTokens
import com.echinese.core.model.account.Session
import com.echinese.core.model.ext.Navigator
import com.echinese.core.model.route.Route
import io.github.takahirom.roborazzi.captureRoboImage
import kotlin.reflect.KClass
import kotlin.test.Test

/** 截图测试自己的假文案；真实注册由各板块的 StringTable 提供。 */
private object TestStrings : StringTable {
    override val prefix = "nav."
    override val id = mapOf(
        "nav.test.tab.learn" to "Belajar",
        "nav.test.tab.practice" to "Latihan",
        "nav.test.tab.exam" to "Ujian",
        "nav.test.tab.class" to "Kelas",
        "nav.test.tab.me" to "Saya",
        "nav.test.screen" to "Halaman uji",
    )
    override val en = id
    override val zh = id
}

@OptIn(ExperimentalTestApi::class)
class NavHostShotTest {
    @Test
    fun tabbar() = runDesktopComposeUiTest(PHONE_WIDTH_PX, PHONE_HEIGHT_PX) {
        setContentWithNav(tabs = fakeTabs(), state = NavState())
        onNodeWithText("Latihan").assertExists()
        onRoot().captureRoboImage("build/outputs/roborazzi/nav_tabbar.png")
    }

    @Test
    fun unknownRoute() = runDesktopComposeUiTest(PHONE_WIDTH_PX, PHONE_HEIGHT_PX) {
        val state = NavState().apply { go(Route.DownloadsRoute) }
        setContentWithNav(tabs = fakeTabs(), state = state)
        onNodeWithText("Belum didukung").assertExists()
        // 未知 Route 按全屏页处理：底部 Tab 栏不显示，仍有系统返回键可退。
        onNodeWithText("Latihan").assertDoesNotExist()
        onRoot().captureRoboImage("build/outputs/roborazzi/nav_unknown_route.png")
    }

    @Test
    fun fullScreenScreenHidesTabBar() = runDesktopComposeUiTest(PHONE_WIDTH_PX, PHONE_HEIGHT_PX) {
        val state = NavState().apply { go(Route.CourseRoute("course-1")) }
        val screens = listOf(FakeScreen(Route.CourseRoute::class, fullScreen = true))
        setContentWithNav(tabs = fakeTabs(), screens = screens, state = state)
        onNodeWithText("Halaman uji").assertExists()
        onNodeWithText("Latihan").assertDoesNotExist()
    }

    @Test
    fun regularScreenKeepsTabBar() = runDesktopComposeUiTest(PHONE_WIDTH_PX, PHONE_HEIGHT_PX) {
        val state = NavState().apply { go(Route.CourseRoute("course-1")) }
        val screens = listOf(FakeScreen(Route.CourseRoute::class, fullScreen = false))
        setContentWithNav(tabs = fakeTabs(), screens = screens, state = state)
        onNodeWithText("Latihan").assertExists()
    }

    @Test
    fun onlyVisibleTabsAreShown() = runDesktopComposeUiTest(PHONE_WIDTH_PX, PHONE_HEIGHT_PX) {
        val tabs = fakeTabs().map { tab ->
            if (tab.type != "class") {
                tab
            } else {
                FakeTab("class", "nav.test.tab.class", EIcons.Class) { session -> session?.orgIds?.isNotEmpty() == true }
            }
        }
        setContentWithNav(tabs = tabs, state = NavState(), session = Session("user-1"))
        onNodeWithText("Kelas").assertDoesNotExist()
        onNodeWithText("Saya").assertExists()
    }
}

@OptIn(ExperimentalTestApi::class)
private fun ComposeUiTest.setContentWithNav(
    tabs: List<TabEntry>,
    screens: List<ScreenEntry> = emptyList(),
    state: NavState,
    session: Session? = null,
) {
    setContent {
        PhoneFrame {
            ETheme(strings = Strings("id", listOf(NavStrings, TestStrings))) {
                NavHost(tabs = tabs, screens = screens, state = state, session = session)
            }
        }
    }
}

private fun fakeTabs(): List<TabEntry> = listOf(
    FakeTab("learn", "nav.test.tab.learn", EIcons.Learn),
    FakeTab("practice", "nav.test.tab.practice", EIcons.Practice),
    FakeTab("exam", "nav.test.tab.exam", EIcons.Exam),
    FakeTab("class", "nav.test.tab.class", EIcons.Class),
    FakeTab("me", "nav.test.tab.me", EIcons.Me),
)

private class FakeTab(
    override val type: String,
    override val labelKey: String,
    private val icon: ImageVector,
    private val isVisible: (Session?) -> Boolean = { true },
) : TabEntry {
    override fun visible(session: Session?): Boolean = isVisible(session)

    @Composable
    override fun Icon(selected: Boolean) {
        val t = LocalTokens.current
        Image(
            painter = rememberVectorPainter(icon),
            contentDescription = null,
            modifier = Modifier.size(24.dp),
            colorFilter = ColorFilter.tint(if (selected) t.colors.brand else t.colors.muted),
        )
    }

    @Composable
    override fun Root(nav: Navigator) {
        val t = LocalTokens.current
        Box(Modifier.fillMaxSize().background(t.colors.bg), contentAlignment = Alignment.Center) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(t.spacing.md),
            ) {
                Image(
                    painter = rememberVectorPainter(icon),
                    contentDescription = null,
                    modifier = Modifier.size(64.dp),
                    colorFilter = ColorFilter.tint(t.colors.brand),
                )
                EText(str(labelKey), style = TextStyles.PageTitle, color = t.colors.brandInk)
            }
        }
    }
}

private class FakeScreen(
    override val route: KClass<out Route>,
    override val fullScreen: Boolean,
) : ScreenEntry {
    @Composable
    override fun Content(route: Route, nav: Navigator) {
        val t = LocalTokens.current
        Box(Modifier.fillMaxSize().background(t.colors.bg), contentAlignment = Alignment.Center) {
            EText(str("nav.test.screen"), style = TextStyles.H1, color = t.colors.ink)
        }
    }
}
