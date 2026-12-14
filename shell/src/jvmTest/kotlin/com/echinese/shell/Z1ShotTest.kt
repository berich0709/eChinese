package com.echinese.shell

import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.hasScrollAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.runDesktopComposeUiTest
import app.cash.sqldelight.driver.jdbc.sqlite.JdbcSqliteDriver
import com.echinese.core.data.db.EchineseDb
import com.echinese.core.designsystem.i18n.Strings
import com.echinese.core.designsystem.motion.MotionLevel
import com.echinese.core.designsystem.preview.PHONE_HEIGHT_PX
import com.echinese.core.designsystem.preview.PHONE_WIDTH_PX
import com.echinese.core.designsystem.preview.PhoneFrame
import com.echinese.core.model.Langs
import com.echinese.core.model.account.Session
import com.echinese.core.model.ai.AiCorrection
import com.echinese.core.model.ai.AiMessage
import com.echinese.core.model.ai.AiRole
import com.echinese.core.model.route.Route
import com.echinese.core.model.study.Purpose
import com.echinese.core.platform.fake.fakePlatform
import io.github.takahirom.roborazzi.captureRoboImage
import kotlinx.coroutines.runBlocking
import kotlin.test.AfterTest
import kotlin.test.Test

/**
 * Z-1 验收截图（sop/19 产品设计 v1）：
 * - study_home：学习页课程表（今天这一课 + 单元进度「已学 n / m 课」）；
 * - studyroom_home：书房书桌 + 三层书架；
 * - me_home：我的（学习足迹 + 设置齿轮）；
 * - settings_about：关于与帮助（隐私政策 / 用户协议来自 MockConfig 的示例地址）；
 * - ai_chat_scenario：情景对话的印尼语纠错。
 *
 * 用演示包模式（AppGraph Demo）与截图测试自行载入的 3 周学习记录让三张页面有真实数量；界面语言默认印尼语。
 */
@OptIn(ExperimentalTestApi::class)
class Z1ShotTest {
    private val strings = Strings(Langs.ID, Plugins.strings)
    private val graphs = GraphScope()

    @AfterTest
    fun closeGraphs() = graphs.closeAll()

    @Test
    fun studyroomHome() = screenshot("studyroom_home") { graph ->
        graph.nav.switchTab(TAB_STUDYROOM)
        waitForText(strings["studyroom.title"])
        waitForText(strings["studyroom.shelf.accumulate"])
    }

    @Test
    fun studyHome() = screenshot("study_home") { _ ->
        waitForText(strings["learn.study.today.continue"].uppercase())
        waitForText(strings["learn.study.unit.number"].substringBefore(" {0}").trim(), substring = true)
    }

    @Test
    fun meHome() = screenshot("me_home") { graph ->
        graph.nav.switchTab(TAB_ME)
        waitForText(strings["profile.me.footprint.title"])
        waitForText(strings["profile.me.row.settings"])
    }

    @Test
    fun settingsAbout() = runDesktopComposeUiTest(PHONE_WIDTH_PX, PHONE_HEIGHT_PX) {
        val graph = demoGraph()
        setContent { PhoneFrame { App(graph, motionOverride = MotionLevel.Off) } }
        waitForIdle()
        waitForText(strings["learn.study.today.continue"].uppercase())
        // 配置先读缓存再拉远端：等 MockConfigApi 带回隐私 / 协议地址再进设置页。
        waitUntil(timeoutMillis = SHOT_WAIT_TIMEOUT_MILLIS) { graph.repos.config.config.value.support.privacyUrl != null }
        graph.nav.go(Route.SettingsRoute)
        waitForText(strings["profile.settings.title"])
        onNode(hasScrollAction()).performScrollToNode(hasText(strings["profile.settings.about.privacy"]))
        waitForText(strings["profile.settings.about.privacy"])
        waitForText(strings["profile.settings.about.terms"])
        onRoot().captureRoboImage("build/outputs/roborazzi/settings_about.png")
    }

    @Test
    fun aiChatScenario() = runDesktopComposeUiTest(PHONE_WIDTH_PX, PHONE_HEIGHT_PX) {
        val graph = demoGraph()
        val error = "我要茶"
        val corrected = "我要一杯茶。"
        val note = "Tambahkan kata penggolong sebelum kata benda (mis. 杯, 碗)."
        runBlocking {
            graph.ai.append(
                SCENARIO_THREAD,
                AiMessage("u-1", AiRole.User, error, 1_000),
            )
            graph.ai.append(
                SCENARIO_THREAD,
                AiMessage(
                    id = "a-1",
                    role = AiRole.Assistant,
                    text = "好的，一份面条。Hǎo de, yí fèn miàntiáo. 您想喝点什么？Nín xiǎng hē diǎn shénme?",
                    atMs = 2_000,
                    correction = AiCorrection(original = error, corrected = corrected, note = note),
                ),
            )
        }
        setContent { PhoneFrame { App(graph, motionOverride = MotionLevel.Off) } }
        waitForIdle()
        waitForText(strings["learn.study.today.continue"].uppercase())
        graph.nav.go(Route.AiChatRoute(thread = SCENARIO_THREAD, scenarioId = SCENARIO_ID))
        waitForText(strings["discover.chat.goals"])
        waitForText(note)
        waitForText(strings.format("discover.chat.correction", corrected))
        onRoot().captureRoboImage("build/outputs/roborazzi/ai_chat_scenario.png")
    }

    /** 统一搭建：演示账号 + 3 周演示学习记录 + 完成引导，进入 App 后等首页渲染。 */
    private fun screenshot(name: String, after: ComposeUiTest.(AppGraph) -> Unit) =
        runDesktopComposeUiTest(PHONE_WIDTH_PX, PHONE_HEIGHT_PX) {
            val graph = demoGraph()
            setContent { PhoneFrame { App(graph, motionOverride = MotionLevel.Off) } }
            waitForIdle()
            waitForText(strings["learn.study.today.continue"].uppercase())
            after(graph)
            waitForIdle()
            onRoot().captureRoboImage("build/outputs/roborazzi/$name.png")
        }

    private fun demoGraph(): AppGraph {
        System.setProperty("skiko.data.path", "build/skiko")
        val driver = JdbcSqliteDriver(JdbcSqliteDriver.IN_MEMORY)
        EchineseDb.Schema.create(driver)
        val platform = fakePlatform()
        runBlocking { seedDemoStudyHistory(driver, platform) }
        val graph = graphs.track(AppGraph(platform, mode = DataSourceMode.Demo, driver = driver))
        runBlocking {
            graph.onboarding.complete()
            graph.repos.account.signIn(Session("u-demo", displayName = "Rina", orgIds = listOf("org-jaya")))
            // 演示夹具的目标不带学习目的（产品设计 v1 之前的演示数据）：补成考级，避免启动时弹学习目的问卷。
            graph.repos.study.goal().value?.let { goal ->
                graph.repos.study.setGoal(goal.copy(purposes = listOf(Purpose.EXAM)))
            }
        }
        return graph
    }

    private fun ComposeUiTest.waitForText(text: String, substring: Boolean = false) {
        waitUntil(timeoutMillis = SHOT_WAIT_TIMEOUT_MILLIS) {
            onAllNodesWithText(text, substring = substring).fetchSemanticsNodes().isNotEmpty()
        }
    }

    private companion object {
        const val TAB_STUDYROOM = "studyroom"
        const val TAB_ME = "me"
        const val SCENARIO_ID = "u2"
        const val SCENARIO_THREAD = "scenario/$SCENARIO_ID"
    }
}
