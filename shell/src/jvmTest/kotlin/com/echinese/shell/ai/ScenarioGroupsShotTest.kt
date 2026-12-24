package com.echinese.shell.ai

import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.runDesktopComposeUiTest
import app.cash.sqldelight.driver.jdbc.sqlite.JdbcSqliteDriver
import com.echinese.core.data.api.ConfigApi
import com.echinese.core.data.db.EchineseDb
import com.echinese.core.data.mock.MockConfigApi
import com.echinese.core.designsystem.i18n.Strings
import com.echinese.core.designsystem.motion.MotionLevel
import com.echinese.core.designsystem.preview.PHONE_HEIGHT_PX
import com.echinese.core.designsystem.preview.PHONE_WIDTH_PX
import com.echinese.core.designsystem.preview.PhoneFrame
import com.echinese.core.model.LangCode
import com.echinese.core.model.Langs
import com.echinese.core.model.account.Session
import com.echinese.core.model.config.AppConfig
import com.echinese.core.model.study.Purpose
import com.echinese.core.platform.fake.fakePlatform
import com.echinese.shell.App
import com.echinese.shell.AppGraph
import com.echinese.shell.DataSourceMode
import com.echinese.shell.GraphScope
import com.echinese.shell.Plugins
import com.echinese.shell.SHOT_WAIT_TIMEOUT_MILLIS
import com.echinese.shell.seedDemoStudyHistory
import com.echinese.shell.waitForStudyHome
import io.github.takahirom.roborazzi.captureRoboImage
import kotlinx.coroutines.runBlocking
import kotlin.test.AfterTest
import kotlin.test.Test

/**
 * C-3 截图 scenario_groups：探索 → 情景对话面板按 6 大类分组（自我介绍 / 餐饮 / 购物 / 出行 / 家庭日常 / 职场沟通）。
 * 用演示包模式（AppGraph Demo）与截图测试自行载入的 3 周学习记录走真实 App，界面语言印尼语。
 */
@OptIn(ExperimentalTestApi::class)
class ScenarioGroupsShotTest {
    private val strings = Strings(Langs.ID, Plugins.strings)
    private val graphs = GraphScope()

    @AfterTest
    fun closeGraphs() = graphs.closeAll()

    @Test
    fun scenarioGroups() = runDesktopComposeUiTest(PHONE_WIDTH_PX, PHONE_HEIGHT_PX) {
        val graph = demoGraph()
        setContent { PhoneFrame { App(graph, motionOverride = MotionLevel.Off) } }
        waitForIdle()
        waitForStudyHome(strings)
        graph.nav.switchTab("explore")
        waitForText(strings["discover.tool.scenario"])
        onNodeWithText(strings["discover.tool.scenario"]).performClick()
        waitForText(strings["discover.scenario.group.self_intro"])
        waitForIdle()
        onRoot().captureRoboImage("build/outputs/roborazzi/scenario_groups.png")
    }

    /** 与 Z-1 截图同款演示环境：登录 + 3 周演示记录 + 完成引导 + 学完目的（考级）。 */
    private fun demoGraph(): AppGraph {
        System.setProperty("skiko.data.path", "build/skiko")
        val driver = JdbcSqliteDriver(JdbcSqliteDriver.IN_MEMORY)
        EchineseDb.Schema.create(driver)
        val platform = fakePlatform()
        runBlocking { seedDemoStudyHistory(driver, platform) }
        val graph = graphs.track(
            AppGraph(
                platform,
                mode = DataSourceMode.Demo,
                driver = driver,
                configApi = object : ConfigApi {
                    private val base = MockConfigApi()
                    override suspend fun appConfig(): AppConfig {
                        val c = base.appConfig()
                        val withExplore = listOf("learn", "explore", "me")
                        return c.copy(tabs = withExplore, tabsByPurpose = mapOf(Purpose.EXAM to withExplore))
                    }
                    override suspend fun uiStrings(lang: LangCode, knownVersion: Int?) = base.uiStrings(lang, knownVersion)
                },
            ),
        )
        runBlocking {
            graph.onboarding.complete()
            graph.repos.account.signIn(Session("u-demo", displayName = "Rina", orgIds = listOf("org-jaya")))
            // 演示夹具的目标不带学习目的：补成考级，避免启动时弹学习目的问卷。
            graph.repos.study.goal().value?.let { goal ->
                graph.repos.study.setGoal(goal.copy(purposes = listOf(Purpose.EXAM)))
            }
        }
        return graph
    }

    private fun ComposeUiTest.waitForText(text: String) {
        waitUntil(timeoutMillis = SHOT_WAIT_TIMEOUT_MILLIS) {
            onAllNodesWithText(text).fetchSemanticsNodes().isNotEmpty()
        }
    }
}
