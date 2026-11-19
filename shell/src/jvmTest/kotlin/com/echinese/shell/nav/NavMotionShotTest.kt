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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.click
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.runDesktopComposeUiTest
import androidx.compose.ui.unit.dp
import com.echinese.core.designsystem.components.overlay.BottomSheet
import com.echinese.core.designsystem.components.text.EText
import com.echinese.core.designsystem.components.text.TextStyles
import com.echinese.core.designsystem.i18n.StringTable
import com.echinese.core.designsystem.i18n.Strings
import com.echinese.core.designsystem.i18n.str
import com.echinese.core.designsystem.icons.EIcons
import com.echinese.core.designsystem.motion.MotionLevel
import com.echinese.core.designsystem.preview.PHONE_HEIGHT_PX
import com.echinese.core.designsystem.preview.PHONE_WIDTH_PX
import com.echinese.core.designsystem.preview.PhoneFrame
import com.echinese.core.designsystem.slot.ScreenEntry
import com.echinese.core.designsystem.slot.TabEntry
import com.echinese.core.designsystem.theme.ETheme
import com.echinese.core.designsystem.tokens.LocalTokens
import com.echinese.core.model.ext.Navigator
import com.echinese.core.model.route.Route
import io.github.takahirom.roborazzi.captureRoboImage
import kotlin.reflect.KClass
import kotlin.test.Test
import kotlin.test.assertEquals

/** 截图自己的假文案；真实注册由各板块的 StringTable 提供。 */
private object MotionTestStrings : StringTable {
    override val prefix = "nav."
    override val id = mapOf(
        "nav.test.tab.learn" to "Belajar",
        "nav.test.tab.practice" to "Latihan",
        "nav.test.tab.exam" to "Ujian",
        "nav.test.tab.me" to "Saya",
        "nav.test.page" to "Halaman",
        "nav.test.sheet" to "Pilih kursus",
    )
    override val en = id
    override val zh = id
}

/**
 * M-21 动效截图：
 * - MotionLevel.Off 下各终态与改动前的静态画面一致；
 * - Full 档位下推入 / Tab / 面板的中途帧，证明过渡真的在播放而不是瞬间替换。
 */
@OptIn(ExperimentalTestApi::class)
class NavMotionShotTest {
    @Test
    fun motionOffTab() = runDesktopComposeUiTest(PHONE_WIDTH_PX, PHONE_HEIGHT_PX) {
        setMotionContent(state = NavState(), motion = MotionLevel.Off)
        waitForIdle()
        onRoot().captureRoboImage("build/outputs/roborazzi/nav_off_tab.png")
    }

    @Test
    fun motionOffPush() = runDesktopComposeUiTest(PHONE_WIDTH_PX, PHONE_HEIGHT_PX) {
        val state = NavState().apply { go(Route.CourseRoute("course-1")) }
        setMotionContent(
            state = state,
            screens = listOf(MotionFakeScreen(Route.CourseRoute::class, fullScreen = false)),
            motion = MotionLevel.Off,
        )
        waitForIdle()
        onRoot().captureRoboImage("build/outputs/roborazzi/nav_off_push.png")
    }

    @Test
    fun motionOffFullScreen() = runDesktopComposeUiTest(PHONE_WIDTH_PX, PHONE_HEIGHT_PX) {
        val state = NavState().apply { go(Route.LessonRoute("course-1", "node-1", "lesson-1")) }
        setMotionContent(
            state = state,
            screens = listOf(MotionFakeScreen(Route.LessonRoute::class, fullScreen = true)),
            motion = MotionLevel.Off,
        )
        waitForIdle()
        onRoot().captureRoboImage("build/outputs/roborazzi/nav_off_fullscreen.png")
    }

    @Test
    fun motionOffSheet() = runDesktopComposeUiTest(PHONE_WIDTH_PX, PHONE_HEIGHT_PX) {
        val state = NavState().apply { go(Route.CoursePickerRoute) }
        setMotionContent(
            state = state,
            screens = listOf(MotionFakeSheet()),
            motion = MotionLevel.Off,
        )
        waitForIdle()
        onRoot().captureRoboImage("build/outputs/roborazzi/nav_off_sheet.png")
    }

    @Test
    fun sheetScrimDismisses() = runDesktopComposeUiTest(PHONE_WIDTH_PX, PHONE_HEIGHT_PX) {
        val state = NavState().apply { go(Route.CoursePickerRoute) }
        setMotionContent(
            state = state,
            screens = listOf(MotionFakeSheet()),
            motion = MotionLevel.Full,
        )
        waitForIdle()
        onRoot().performTouchInput { click(Offset(20f, 20f)) }
        waitForIdle()
        assertEquals(null, state.snapshot.top)
    }

    @Test
    fun fullPushMidTransition() = runDesktopComposeUiTest(PHONE_WIDTH_PX, PHONE_HEIGHT_PX) {
        val state = NavState()
        setMotionContent(
            state = state,
            screens = listOf(MotionFakeScreen(Route.CourseRoute::class, fullScreen = false)),
            motion = MotionLevel.Full,
        )
        waitForIdle()
        mainClock.autoAdvance = false
        state.go(Route.CourseRoute("course-1"))
        mainClock.advanceTimeBy(120)
        onRoot().captureRoboImage("build/outputs/roborazzi/nav_push_mid.png")
    }

    @Test
    fun fullFullScreenMidTransition() = runDesktopComposeUiTest(PHONE_WIDTH_PX, PHONE_HEIGHT_PX) {
        val state = NavState()
        setMotionContent(
            state = state,
            screens = listOf(MotionFakeScreen(Route.LessonRoute::class, fullScreen = true)),
            motion = MotionLevel.Full,
        )
        waitForIdle()
        mainClock.autoAdvance = false
        state.go(Route.LessonRoute("course-1", "node-1", "lesson-1"))
        mainClock.advanceTimeBy(120)
        onRoot().captureRoboImage("build/outputs/roborazzi/nav_fullscreen_mid.png")
    }

    @Test
    fun fullTabMidTransition() = runDesktopComposeUiTest(PHONE_WIDTH_PX, PHONE_HEIGHT_PX) {
        val state = NavState()
        setMotionContent(state = state, motion = MotionLevel.Full)
        waitForIdle()
        mainClock.autoAdvance = false
        state.switchTab("practice")
        mainClock.advanceTimeBy(60)
        onRoot().captureRoboImage("build/outputs/roborazzi/nav_tab_mid.png")
    }

    @Test
    fun fullSheetMidTransition() = runDesktopComposeUiTest(PHONE_WIDTH_PX, PHONE_HEIGHT_PX) {
        val state = NavState()
        setMotionContent(
            state = state,
            screens = listOf(MotionFakeSheet()),
            motion = MotionLevel.Full,
        )
        waitForIdle()
        mainClock.autoAdvance = false
        state.go(Route.CoursePickerRoute)
        mainClock.advanceTimeBy(120)
        onRoot().captureRoboImage("build/outputs/roborazzi/nav_sheet_mid.png")
    }
}

@OptIn(ExperimentalTestApi::class)
private fun ComposeUiTest.setMotionContent(
    state: NavState,
    screens: List<ScreenEntry> = emptyList(),
    motion: MotionLevel,
) {
    setContent {
        PhoneFrame {
            ETheme(strings = Strings("id", listOf(NavStrings, MotionTestStrings)), motion = motion) {
                NavHost(tabs = motionTabs(), screens = screens, state = state)
            }
        }
    }
}

private fun motionTabs(): List<TabEntry> = listOf(
    MotionFakeTab("learn", "nav.test.tab.learn", EIcons.Learn),
    MotionFakeTab("practice", "nav.test.tab.practice", EIcons.Practice),
    MotionFakeTab("exam", "nav.test.tab.exam", EIcons.Exam),
    MotionFakeTab("me", "nav.test.tab.me", EIcons.Me),
)

private class MotionFakeTab(
    override val type: String,
    override val labelKey: String,
    private val icon: ImageVector,
) : TabEntry {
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

private class MotionFakeScreen(
    override val route: KClass<out Route>,
    override val fullScreen: Boolean,
) : ScreenEntry {
    @Composable
    override fun Content(route: Route, nav: Navigator) {
        val t = LocalTokens.current
        Box(Modifier.fillMaxSize().background(t.colors.bg), contentAlignment = Alignment.Center) {
            EText(str("nav.test.page"), style = TextStyles.H1, color = t.colors.ink)
        }
    }
}

private class MotionFakeSheet : ScreenEntry {
    override val route: KClass<out Route> = Route.CoursePickerRoute::class
    override val sheet: Boolean = true

    @Composable
    override fun Content(route: Route, nav: Navigator) {
        val t = LocalTokens.current
        BottomSheet(onDismiss = { nav.back() }) {
            EText(str("nav.test.sheet"), style = TextStyles.H2, color = t.colors.ink)
        }
    }
}
