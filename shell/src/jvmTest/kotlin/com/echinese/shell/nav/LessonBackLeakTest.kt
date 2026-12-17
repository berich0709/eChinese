package com.echinese.shell.nav

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.runDesktopComposeUiTest
import com.echinese.core.data.content.PerfLog
import com.echinese.core.designsystem.i18n.Strings
import com.echinese.core.designsystem.motion.MotionLevel
import com.echinese.core.designsystem.preview.PHONE_HEIGHT_PX
import com.echinese.core.designsystem.preview.PHONE_WIDTH_PX
import com.echinese.core.designsystem.preview.PhoneFrame
import com.echinese.core.designsystem.slot.ScreenEntry
import com.echinese.core.designsystem.theme.ETheme
import com.echinese.core.model.Langs
import com.echinese.core.model.account.Session
import com.echinese.core.model.course.PlayIds
import com.echinese.core.model.ext.Navigator
import com.echinese.core.model.route.Route
import com.echinese.core.model.study.Goal
import com.echinese.core.model.study.Purpose
import com.echinese.core.platform.fake.fakePlatform
import com.echinese.shell.AppGraph
import com.echinese.shell.GraphScope
import com.echinese.shell.Plugins
import kotlin.reflect.KClass
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlinx.coroutines.runBlocking

/**
 * XLG-FX-9：课时页离开后返回拦截器登记是否释放（组合是否泄漏）。
 *
 * 用 ① 的调试日志（`back registrations=N pages=[tab/route…]`）观察登记表，用 DisposableEffect 探针
 * 观察真实 [LessonEntry] 的组合是否离开；走真实 NavHost（Full 动效的退出过渡）+ Demo 数据。
 * 三个场景：保存并退出、学完走完成页后继续、错题订正中途退出；每次都在离开后推进 3 秒时钟，
 * 远大于退出过渡（Full 约 280ms），登记 0 且探针已 dispose 才算释放。
 */
@OptIn(ExperimentalTestApi::class)
class LessonBackLeakTest {
    private val graphs = GraphScope()

    @AfterTest
    fun closeGraphs() = graphs.closeAll()

    /** 场景 1（原复现）：课时页 → ✕ → 保存并退出 → 推进 3 秒 → 登记注销、组合离开。 */
    @Test
    fun `保存并退出后课时页登记注销且组合离开`() {
        val logs = RecordingPerfLog()
        val graph = newGraph(logs)
        val probe = LessonCompositionProbe()
        runDesktopComposeUiTest(PHONE_WIDTH_PX, PHONE_HEIGHT_PX) {
            val strings = Strings(Langs.ID, Plugins.strings)
            showLessonNav(graph, probe)
            openDemoLesson(graph, probe)
            assertTrue(
                logs.messages.any { it.contains("event=register") && it.contains("LessonRoute") },
                "进入课时页时应登记返回拦截器：${logs.messages}",
            )

            onAllNodesWithContentDescription(strings["lesson.close"])[0].performClick()
            waitForIdle()
            onAllNodesWithText(strings["lesson.exit_save"])[0].performClick()
            waitUntil(timeoutMillis = WAIT_TIMEOUT_MILLIS) { graph.nav.top is Route.CourseLessonRoute }

            // 推进 3 秒：若课时页组合泄漏，此刻仍会留在组合 / 登记表里。
            mainClock.advanceTimeBy(THREE_SECONDS)
            waitForIdle()

            assertEquals(1, probe.disposed, "课时页组合应在退出过渡结束后离开")
            assertReleased(logs)
            assertTrue(graph.nav.backOrExit(), "系统返回应被处理")
            assertNull(graph.nav.top, "系统返回回到学习页，而不是被已离开的课时页吞掉")
        }
    }

    /** 场景 2：学完一节 → 完成页 → 继续（回到来源页）→ 推进 3 秒 → 登记注销、组合离开。 */
    @Test
    fun `完成页继续后课时页登记注销且组合离开`() {
        val logs = RecordingPerfLog()
        val graph = newGraph(logs)
        seedResumeAtLastStep(graph)
        val probe = LessonCompositionProbe()
        runDesktopComposeUiTest(PHONE_WIDTH_PX, PHONE_HEIGHT_PX) {
            val strings = Strings(Langs.ID, Plugins.strings)
            showLessonNav(graph, probe)
            openDemoLesson(graph, probe)

            // 演示课最后一题是 fill_blank「我叫___」：选「名字」→ PERIKSA → LANJUT 走完。
            clickText("名字")
            clickText(strings["ds.check"].uppercase())
            clickText(strings["ds.continue"].uppercase())
            // 演示课有下一课：「今天先到这里」是次按钮（GhostButton，不大写）。
            val doneContinue = strings["lesson.done.today_here"]
            waitUntil(timeoutMillis = WAIT_TIMEOUT_MILLIS) {
                onAllNodesWithText(doneContinue).fetchSemanticsNodes().isNotEmpty()
            }
            waitForIdle()
            onAllNodesWithText(doneContinue)[0].performClick()
            waitUntil(timeoutMillis = WAIT_TIMEOUT_MILLIS) { graph.nav.top is Route.CourseLessonRoute }

            mainClock.advanceTimeBy(THREE_SECONDS)
            waitForIdle()

            assertEquals(1, probe.disposed, "完成页继续后课时页组合应离开")
            assertReleased(logs)
        }
    }

    /** 退出过渡还没播完就立刻再按系统返回（打断过渡）：课时页组合照样要在之后离开。 */
    @Test
    fun `保存并退出后立刻系统返回打断过渡也不留下课时页`() {
        val logs = RecordingPerfLog()
        val graph = newGraph(logs)
        val probe = LessonCompositionProbe()
        runDesktopComposeUiTest(PHONE_WIDTH_PX, PHONE_HEIGHT_PX) {
            val strings = Strings(Langs.ID, Plugins.strings)
            showLessonNav(graph, probe)
            openDemoLesson(graph, probe)

            onAllNodesWithContentDescription(strings["lesson.close"])[0].performClick()
            waitForIdle()
            onAllNodesWithText(strings["lesson.exit_save"])[0].performClick()
            waitUntil(timeoutMillis = WAIT_TIMEOUT_MILLIS) { graph.nav.top is Route.CourseLessonRoute }

            // 不 waitForIdle：旧页还在退出过渡里就再按一次系统返回（详情页也出栈，打断上一条过渡）。
            assertTrue(graph.nav.backOrExit(), "系统返回应被处理")
            assertNull(graph.nav.top, "详情页返回回到学习页")

            mainClock.advanceTimeBy(THREE_SECONDS)
            waitForIdle()

            assertEquals(1, probe.disposed, "被打断的退出过渡结束后课时页组合仍应离开")
            assertReleased(logs)
        }
    }

    /** 场景 3：答错 → 订正过渡屏 → 进入错题重做 → 中途 ✕ → 保存并退出 → 推进 3 秒。 */
    @Test
    fun `错题订正中途退出后课时页登记注销且组合离开`() {
        val logs = RecordingPerfLog()
        val graph = newGraph(logs)
        seedResumeAtLastStep(graph)
        val probe = LessonCompositionProbe()
        runDesktopComposeUiTest(PHONE_WIDTH_PX, PHONE_HEIGHT_PX) {
            val strings = Strings(Langs.ID, Plugins.strings)
            showLessonNav(graph, probe)
            openDemoLesson(graph, probe)

            // 故意选错（「老师」不是「我叫___」的答案）→ PERIKSA → MENGERTI → 订正过渡屏。
            clickText("老师")
            clickText(strings["ds.check"].uppercase())
            clickText(strings["ds.got_it"].uppercase())
            waitUntil(timeoutMillis = WAIT_TIMEOUT_MILLIS) {
                onAllNodesWithText(strings["lesson.retry_intro.title"]).fetchSemanticsNodes().isNotEmpty()
            }
            waitForIdle()
            // 过渡屏「继续」：进入错题重做（页面显示「之前的错题」标签）。
            onAllNodesWithText(strings["ds.continue"].uppercase())[0].performClick()
            waitUntil(timeoutMillis = WAIT_TIMEOUT_MILLIS) {
                onAllNodesWithText(strings["lesson.tag.retry"]).fetchSemanticsNodes().isNotEmpty()
            }

            onAllNodesWithContentDescription(strings["lesson.close"])[0].performClick()
            waitForIdle()
            onAllNodesWithText(strings["lesson.exit_save"])[0].performClick()
            waitUntil(timeoutMillis = WAIT_TIMEOUT_MILLIS) { graph.nav.top is Route.CourseLessonRoute }

            mainClock.advanceTimeBy(THREE_SECONDS)
            waitForIdle()

            assertEquals(1, probe.disposed, "错题订正中途退出后课时页组合应离开")
            assertReleased(logs)
        }
    }

    // ── 夹具 ──

    private fun newGraph(logs: RecordingPerfLog): AppGraph {
        val graph = graphs.track(AppGraph(fakePlatform(), perfLog = logs))
        runBlocking {
            graph.onboarding.complete()
            graph.repos.account.signIn(Session("u-back-leak", displayName = "Leak"))
            graph.repos.study.setGoal(
                Goal(level = DEMO_LEVEL, purposes = listOf(Purpose.EXAM), dailyMinutes = 10),
            )
        }
        return graph
    }

    /** 断点放到最后一题：直接进最后一题，便于在测试里走完 / 答错订正。 */
    private fun seedResumeAtLastStep(graph: AppGraph) {
        runBlocking {
            val playId = PlayIds.lesson(DEMO_LESSON)
            val lesson = requireNotNull(graph.repos.play.lesson(playId)) { "演示课时取不到：$playId" }
            graph.resume.save(playId, lesson.steps.lastIndex, "")
        }
    }

    private fun ComposeUiTest.showLessonNav(graph: AppGraph, probe: LessonCompositionProbe) {
        val strings = Strings(Langs.ID, Plugins.strings)
        val screens = Plugins.screens(graph).map { entry ->
            if (entry.route == Route.LessonRoute::class) LessonProbeEntry(entry, probe) else entry
        }
        setContent {
            PhoneFrame {
                ETheme(strings = strings, motion = MotionLevel.Full) {
                    NavHost(emptyList(), screens, graph.nav)
                }
            }
        }
        waitForIdle()
    }

    private fun ComposeUiTest.openDemoLesson(graph: AppGraph, probe: LessonCompositionProbe) {
        val strings = Strings(Langs.ID, Plugins.strings)
        graph.nav.go(Route.CourseLessonRoute(DEMO_COURSE, DEMO_LESSON))
        waitForIdle()
        graph.nav.go(Route.LessonRoute(DEMO_COURSE, PlayIds.NODE, PlayIds.lesson(DEMO_LESSON)))
        waitUntil(timeoutMillis = WAIT_TIMEOUT_MILLIS) {
            onAllNodesWithContentDescription(strings["lesson.close"]).fetchSemanticsNodes().isNotEmpty()
        }
        assertEquals(1, probe.entered, "真实 LessonEntry 已进入组合")
    }

    private fun ComposeUiTest.clickText(text: String) {
        waitUntil(timeoutMillis = WAIT_TIMEOUT_MILLIS) {
            onAllNodesWithText(text).fetchSemanticsNodes().isNotEmpty()
        }
        onAllNodesWithText(text)[0].performClick()
        waitForIdle()
    }

    /** 登记表必须清空：最后一次返回拦截器日志 registrations=0 且 pages=[]。 */
    private fun assertReleased(logs: RecordingPerfLog) {
        val last = logs.messages.lastOrNull { it.startsWith("back ") }
            ?: error("应有返回拦截器日志：${logs.messages}")
        assertTrue(last.contains("registrations=0"), "课时页离开后登记数应回到 0：$last")
        assertTrue(last.contains("pages=[]"), "返回拦截器登记表应为空：$last")
    }

    private companion object {
        const val DEMO_COURSE = "hsk3"
        const val DEMO_LESSON = "L-3-01"
        const val DEMO_LEVEL = 3
        const val WAIT_TIMEOUT_MILLIS = 30_000L
        const val THREE_SECONDS = 3_000L
    }
}

/** 测试用日志出口：替代 AndroidPerfLog（tag EchinesePerf）收集 NavState 的调试日志。 */
private class RecordingPerfLog : PerfLog {
    val messages = mutableListOf<String>()

    override fun log(message: String) {
        messages += message
    }
}

/** 课时页组合探针：进入 / 离开组合的计数（真实 LessonEntry 外包一层 DisposableEffect）。 */
private class LessonCompositionProbe {
    var entered: Int = 0
    var disposed: Int = 0
}

/** 把真实 [ScreenEntry] 包一层 DisposableEffect 探针，内容仍然交给真实实现。 */
private class LessonProbeEntry(
    private val delegate: ScreenEntry,
    private val probe: LessonCompositionProbe,
) : ScreenEntry {
    override val route: KClass<out Route> get() = delegate.route
    override val fullScreen: Boolean get() = delegate.fullScreen
    override val sheet: Boolean get() = delegate.sheet

    @Composable
    override fun Content(route: Route, nav: Navigator) {
        DisposableEffect(delegate) {
            probe.entered += 1
            onDispose { probe.disposed += 1 }
        }
        delegate.Content(route, nav)
    }
}
