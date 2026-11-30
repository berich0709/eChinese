package com.echinese.shell

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.hasScrollAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isSelectable
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performMouseInput
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.runDesktopComposeUiTest
import com.echinese.core.data.api.ConfigApi
import com.echinese.core.data.mock.MOCK_THAI_LANG
import com.echinese.core.data.mock.MockConfigApi
import com.echinese.core.designsystem.i18n.Strings
import com.echinese.core.designsystem.motion.MotionLevel
import com.echinese.core.designsystem.preview.PHONE_HEIGHT_PX
import com.echinese.core.designsystem.preview.PHONE_WIDTH_PX
import com.echinese.core.designsystem.preview.PhoneFrame
import com.echinese.core.model.LangCode
import com.echinese.core.model.config.AppConfig
import com.echinese.core.model.study.Goal
import com.echinese.core.platform.fake.fakePlatform
import io.github.takahirom.roborazzi.captureRoboImage
import kotlinx.coroutines.runBlocking
import kotlin.test.Test

/**
 * Y-01 截图：服务端 AppConfig.uiLangs 带上内置没有的泰语时，
 *
 * - 设置页的语言选项出现「ไทย」（settings_lang_th）；
 * - 选中后首页底部 Tab 与首页主文案立刻变成泰语（home_tab_th），不需要发版。
 *
 * 泰语文案来自 MockConfigApi 的覆盖表，叠加在 Plugins.strings 的内置三语之上；没有覆盖的键回退印尼语。
 */
@OptIn(ExperimentalTestApi::class)
class SettingsLanguageShotTest {

    private val thaiBundle = assertNotNullBundle()
    private val thai = Strings(MOCK_THAI_LANG, Plugins.strings, thaiBundle.entries)
    private val thaiTabs = listOf(
        thai["learn.tab"],
        // 书房没有泰语覆盖，按回退链显示内置印尼语。
        thai["studyroom.tab"],
        thai["exam.prep.tab"],
        thai["explore.tab"],
        thai["speak.tab"],
        thai["profile.me.tab"],
    )

    @Test
    fun settingsLanguageThai() = runDesktopComposeUiTest(PHONE_WIDTH_PX, PHONE_HEIGHT_PX) {
        val graph = AppGraph(fakePlatform(), configApi = ThaiConfigApi())
        runBlocking { graph.repos.study.setGoal(Goal(level = DEMO_LEVEL, dailyMinutes = 10)) }
        graph.nav.switchTab(TAB_ME)
        setContent { PhoneFrame { App(graph, motionOverride = MotionLevel.Off) } }
        waitForIdle()

        // 配置先缓存后远端；等远端 AppConfig 带回 th 再操作设置页。
        waitUntil(timeoutMillis = 5_000) {
            graph.repos.config.config.value.uiLangs.contains(MOCK_THAI_LANG)
        }
        waitForText(ME_GOAL_TITLE)
        onNode(hasScrollAction()).performScrollToNode(hasText(LANGUAGE_ROW))
        waitForText(LANGUAGE_ROW)
        onAllNodesWithText(LANGUAGE_ROW)[0].performClick()
        waitForText(APP_LANGUAGE_ROW)
        onAllNodesWithText(APP_LANGUAGE_ROW)[0].performClick()
        waitForText(THAI_NAME)

        // 桌面测试里指针停在选项上会留下 hover 底色，截图前先移开。
        onRoot().performMouseInput { moveTo(Offset(4f, 4f)) }
        waitForIdle()
        onRoot().captureRoboImage("build/outputs/roborazzi/settings_lang_th.png")

        // 选中泰语：面板文案与底部 Tab 立即切换（LocalStrings 由 App 根重新提供）。
        onAllNodesWithText(THAI_NAME)[0].performClick()
        waitForText(thai["profile.lang.title"])

        // 点遮罩关闭面板，再切回学习首页截「Tab 为泰语」的图。
        onRoot().performMouseInput {
            moveTo(Offset(4f, 4f))
            press()
            release()
        }
        waitUntil(timeoutMillis = 5_000) { tabLabels() == thaiTabs }
        onAllNodes(isSelectable())[0].performClick()
        waitForIdle()
        waitForText(thai["learn.study.today.continue"].uppercase())
        onRoot().captureRoboImage("build/outputs/roborazzi/home_tab_th.png")
    }

    private fun assertNotNullBundle() = runBlocking {
        requireNotNull(MockConfigApi().uiStrings(MOCK_THAI_LANG)) { "Mock 没有泰语表" }
    }

    private fun ComposeUiTest.waitForText(text: String) {
        waitUntil(timeoutMillis = 5_000) { onAllNodesWithText(text).fetchSemanticsNodes().isNotEmpty() }
    }

    /** 底部 Tab 栏的标签，从左到右；Tab 项是当前无面板时唯一的 selectable 节点。 */
    private fun ComposeUiTest.tabLabels(): List<String> =
        onAllNodes(isSelectable()).fetchSemanticsNodes()
            .sortedBy { it.boundsInRoot.left }
            .map { node -> node.config.getOrNull(SemanticsProperties.Text)?.joinToString("") { it.text }.orEmpty() }

    private companion object {
        const val DEMO_LEVEL = 3
        const val TAB_ME = "me"

        /** ProfileStrings（印尼语）里的设置行文案。 */
        const val ME_GOAL_TITLE = "Target saya"
        const val LANGUAGE_ROW = "Bahasa"
        const val APP_LANGUAGE_ROW = "Bahasa aplikasi"
        const val THAI_NAME = "ไทย"
    }
}

/** Mock 配置 + 服务端新增的泰语：uiLangs / explainLangs / langNames 都带上 th，文案表沿用 MockConfigApi。 */
private class ThaiConfigApi : ConfigApi {
    private val base = MockConfigApi()

    override suspend fun appConfig(): AppConfig {
        val config = base.appConfig()
        return config.copy(
            uiLangs = config.uiLangs + MOCK_THAI_LANG,
            explainLangs = config.explainLangs + MOCK_THAI_LANG,
            langNames = config.langNames + (MOCK_THAI_LANG to "ไทย"),
        )
    }

    override suspend fun uiStrings(lang: LangCode, knownVersion: Int?) = base.uiStrings(lang, knownVersion)
}
